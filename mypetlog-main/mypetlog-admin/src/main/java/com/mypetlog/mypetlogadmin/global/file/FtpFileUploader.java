package com.mypetlog.mypetlogadmin.global.file;

import com.mypetlog.common.core.file.*;
import com.mypetlog.entity.system.FileUpload;
import com.mypetlog.mypetlogadmin.repository.systemRepository.FileUploadRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import java.time.LocalDateTime;
import java.util.Optional;

/** App-specific persistence adapter; class name retained for legacy callers/tests. */
@Service
public class FtpFileUploader extends ManagedFileUploader {
    private final FileUploadRepository repository;
    @Autowired
    public FtpFileUploader(ObjectStorage storage,ThumbnailConfig images,FileUploadRepository repository,FtpRecoveryQueue queue) {
        super(storage,images,queue); this.repository=repository;
    }
    public FtpFileUploader(FtpConfig config,ThumbnailConfig images,FileUploadRepository repository,FtpRecoveryQueue queue) {
        this(new FtpObjectStorage(config),images,repository,queue);
    }
    @Override protected UploadResult saveMetadata(MultipartFile file,String path,String checksum,String type,Long id) {
        var entity=new FileUpload();
        entity.setChecksum(checksum);entity.setContentType(file.getContentType());entity.setOriginalFilename(file.getOriginalFilename());
        entity.setPublicUrl(storage.publicUrl(path));entity.setSizeBytes(file.getSize());entity.setStoragePath(path);
        entity.setStorageProvider(storage.provider());entity.setTargetId(id);entity.setTargetType(type);
        repository.saveAndFlush(entity);
        return UploadResult.builder().fileName(path).originalFileName(file.getOriginalFilename()).publicUrl(entity.getPublicUrl())
                .sizeBytes(file.getSize()).contentType(file.getContentType()).checksum(checksum).build();
    }
    @Override protected Optional<String> storedProvider(String path) {
        return repository.findByStoragePath(path).map(FileUpload::getStorageProvider);
    }
    @Override protected void markDeleted(String path) {
        repository.findByStoragePath(path).ifPresent(file->{if(file.getDeletedAt()==null){file.setDeletedAt(LocalDateTime.now());repository.saveAndFlush(file);}});
    }
}