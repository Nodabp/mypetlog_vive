package com.mypetlog.mypetlogapi.file;
import com.mypetlog.common.core.api.ApiResponse;
import com.mypetlog.common.core.error.*;
import com.mypetlog.common.core.other.*;
import com.mypetlog.mypetlogapi.board.security.CommunityOwnership;
import com.mypetlog.mypetlogapi.repository.systemRepository.FileUploadRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.*;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import java.util.List;
@RestController @RequiredArgsConstructor @RequestMapping("/api/files")
public class FileApiController {
 private final FileUploader fileUploader;
 private final CommunityOwnership ownership;
 private final FileUploadRepository files;
 private void requireBoard(Authentication auth,String type,Long id) {
  ownership.actor(auth);
  if(!"BOARD".equalsIgnoreCase(type)) throw new CustomException(ErrorCode.INVALID_INPUT);
  ownership.board(auth,id);
 }
 private void requireFile(MultipartFile file) {
  if(file==null || file.isEmpty()) throw new CustomException(ErrorCode.INVALID_INPUT);
 }
 @PostMapping(value="/upload",consumes=MediaType.MULTIPART_FORM_DATA_VALUE)
 public ResponseEntity<ApiResponse<UploadResult>> uploadFile(@ModelAttribute FileUploadDTO dto,Authentication auth) {
  requireBoard(auth,dto.getTargetType(),dto.getTargetId());requireFile(dto.getFile());
  return ResponseEntity.ok(ApiResponse.success(fileUploader.upload(dto.getFile(),"BOARD",dto.getTargetId())));
 }
 @PostMapping(value="/upload/multiple",consumes=MediaType.MULTIPART_FORM_DATA_VALUE)
 public ResponseEntity<ApiResponse<List<UploadResult>>> uploadFiles(@ModelAttribute FileUploadMultipleDTO dto,Authentication auth) {
  requireBoard(auth,dto.getTargetType(),dto.getTargetId());
  if(dto.getFiles()==null || dto.getFiles().isEmpty() || dto.getFiles().size()>5) throw new CustomException(ErrorCode.INVALID_INPUT);
  dto.getFiles().forEach(this::requireFile);
  return ResponseEntity.ok(ApiResponse.success(fileUploader.uploadFiles(dto.getFiles(),"BOARD",dto.getTargetId())));
 }
 @DeleteMapping("/delete")
 public ResponseEntity<ApiResponse<Void>> deleteFile(@RequestParam String storagePath,Authentication auth) {
  ownership.actor(auth);
  if(storagePath.isBlank() || storagePath.length()>255) throw new CustomException(ErrorCode.INVALID_INPUT);
  var file=files.findByStoragePath(storagePath).orElseThrow(()->new CustomException(ErrorCode.FILE_NOT_FOUND));
  requireBoard(auth,file.getTargetType(),file.getTargetId());
  if(file.getDeletedAt()!=null) throw new CustomException(ErrorCode.FILE_NOT_FOUND);
  fileUploader.deleteFile(file.getStoragePath());
  return ResponseEntity.ok(ApiResponse.success(null,"삭제 성공"));
 }
}
