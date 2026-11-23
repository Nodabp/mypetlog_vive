package com.mypetlog.mypetlogadmin.global.file;

import com.mypetlog.common.core.error.*;
import com.mypetlog.common.core.file.*;
import com.mypetlog.common.core.util.*;
import com.mypetlog.entity.system.FileUpload;
import com.mypetlog.mypetlogadmin.repository.systemRepository.FileUploadRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.log4j.Log4j2;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.*;
import org.springframework.web.multipart.MultipartFile;
import java.io.*;
import java.time.LocalDateTime;
import java.util.*;

@Log4j2 @Service @RequiredArgsConstructor
public class FtpFileUploader implements FileUploader {
    private final FtpConfig ftpConfig;
    private final ThumbnailConfig thumbnailConfig;
    private final FileUploadRepository fileUploadRepository;
    private final FtpRecoveryQueue recoveryQueue;
    private record Prepared(MultipartFile file,String path,byte[] thumbnail,String checksum) {}

    @Override @Transactional
    public UploadResult upload(MultipartFile file,String targetType,Long targetId) {
        return transfer(List.of(prepare(file,targetType,targetId)),targetType,targetId).get(0);
    }
    @Override @Transactional
    public List<UploadResult> uploadFiles(List<MultipartFile> files,String targetType,Long targetId) {
        if(files==null || files.isEmpty()) throw new CustomException(ErrorCode.INVALID_REQUEST);
        List<Prepared> prepared=new ArrayList<>();
        for(var file:files) prepared.add(prepare(file,targetType,targetId));
        return transfer(prepared,targetType,targetId);
    }
    private Prepared prepare(MultipartFile file,String targetType,Long targetId) {
        if(file==null || file.isEmpty() || targetId==null || targetId<1 || targetType==null || !targetType.matches("[A-Za-z][A-Za-z0-9_-]{0,39}"))
            throw new CustomException(ErrorCode.INVALID_INPUT);
        String name=file.getOriginalFilename();
        if(name==null || name.isBlank() || name.length()>150) throw new CustomException(ErrorCode.INVALID_INPUT);
        if(!thumbnailConfig.isExtensionAllowed(name)) throw new CustomException(ErrorCode.INVALID_FILE_TYPE);
        if(file.getSize()>thumbnailConfig.getMaxSizeBytes()) throw new CustomException(ErrorCode.FILE_TOO_LARGE);
        String extension=name.substring(name.lastIndexOf('.')+1).toLowerCase(Locale.ROOT);
        // Configuration must never enable document, SVG or executable uploads.
        boolean image=Set.of("jpg","jpeg","png","gif","webp","bmp").contains(extension);
        if(!image) throw new CustomException(ErrorCode.INVALID_FILE_TYPE);
        byte[] thumbnail=null;
        if(image) {
            try(InputStream in=file.getInputStream();ByteArrayOutputStream out=new ByteArrayOutputStream()) {
                ThumbnailUtils.writeThumbnail(in,out,thumbnailConfig.getThumbnailWidth(),thumbnailConfig.getThumbnailHeight(),thumbnailConfig.getQuality(),true,true,"jpg");
                thumbnail=out.toByteArray();
            } catch(IOException | IllegalArgumentException failure) {throw new CustomException(ErrorCode.INVALID_FILE_TYPE);}
        }
        try {return new Prepared(file,StoragePathGenerator.generate(targetType,targetId,name),thumbnail,FileUtils.calculateChecksum(file));}
        catch(Exception failure){throw new CustomException(ErrorCode.INTERNAL_ERROR);}
    }
    private List<UploadResult> transfer(List<Prepared> prepared,String type,Long id) {
        List<String> attempted=new ArrayList<>();
        boolean transactional=TransactionSynchronizationManager.isActualTransactionActive() && TransactionSynchronizationManager.isSynchronizationActive();
        if(transactional) TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization(){
            @Override public void afterCompletion(int status) {if(status==STATUS_ROLLED_BACK) cleanup(attempted);}
        });
        try {
            List<UploadResult> results=new ArrayList<>();
            for(var item:prepared) {
                String recoveryId=recoveryQueue.arm(item.path());
                attempted.add(item.path());
                try(InputStream in=item.file().getInputStream()){FtpUtils.uploadFile(ftpConfig,item.path(),in);}
                if(item.thumbnail()!=null) {
                    String thumbnailPath=thumbnailPath(item.path());attempted.add(thumbnailPath);
                    FtpUtils.uploadFile(ftpConfig,thumbnailPath,new ByteArrayInputStream(item.thumbnail()));
                }
                results.add(saveMetadata(item,type,id));
                recoveryQueue.complete(recoveryId);
            }
            return results;
        } catch(Exception failure) {
            if(!transactional) cleanup(attempted);
            log.error("FTP upload failed; uploaded paths require rollback compensation",failure);
            if(failure instanceof CustomException custom) throw custom;
            throw new CustomException(ErrorCode.INTERNAL_ERROR);
        }
    }
    private void cleanup(List<String> paths) {
        for(String path:paths) {
            try {FtpUtils.deleteFile(ftpConfig,path);}
            catch(Exception cleanupFailure) {log.error("FTP compensation failed; reconciliation required for path {}",path,cleanupFailure);}
        }
    }
    private String thumbnailPath(String original) {
        return StoragePathGenerator.withExtension(StoragePathGenerator.generateThumbnailPath(original),"jpg");
    }
    private UploadResult saveMetadata(Prepared item,String type,Long id) {
        var file=item.file();var entity=new FileUpload();
        entity.setChecksum(item.checksum());entity.setContentType(file.getContentType());entity.setOriginalFilename(file.getOriginalFilename());
        entity.setPublicUrl(ftpConfig.buildPublicUrl(item.path()));entity.setSizeBytes(file.getSize());entity.setStoragePath(item.path());
        entity.setStorageProvider("FTP");entity.setTargetId(id);entity.setTargetType(type);
        fileUploadRepository.saveAndFlush(entity);
        return UploadResult.builder().fileName(item.path()).originalFileName(file.getOriginalFilename()).publicUrl(entity.getPublicUrl())
                .sizeBytes(file.getSize()).contentType(file.getContentType()).checksum(item.checksum()).build();
    }
    @Override @Transactional
    public Boolean deleteFile(String storagePath) {
        if(storagePath==null || storagePath.isBlank()) throw new CustomException(ErrorCode.INVALID_INPUT);
        try {
            var metadata=fileUploadRepository.findByStoragePath(storagePath);
            String recoveryId=recoveryQueue.arm(storagePath);
            boolean original=FtpUtils.deleteFile(ftpConfig,storagePath);
            boolean thumbnail=FtpUtils.deleteFile(ftpConfig,thumbnailPath(storagePath));
            metadata.ifPresent(file->{if(file.getDeletedAt()==null){file.setDeletedAt(LocalDateTime.now());fileUploadRepository.saveAndFlush(file);}});
            recoveryQueue.complete(recoveryId);
            return original || thumbnail;
        } catch(CustomException failure){throw failure;}
        catch(Exception failure){log.error("FTP deletion failed; metadata stays active for retry",failure);throw new CustomException(ErrorCode.INTERNAL_ERROR);}
    }
}
