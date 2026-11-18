package com.mypetlog.mypetlogapi.repository.systemRepository;

import com.mypetlog.entity.system.FileUpload;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface FileUploadRepository extends JpaRepository<FileUpload, Long> {
    List<FileUpload> findByTargetTypeAndTargetId(String targetType, Long targetId);

    List<FileUpload> findByTargetTypeIgnoreCaseAndTargetIdAndDeletedAtIsNull(String targetType, Long targetId);

    Optional<FileUpload> findByStoragePath(String storagePath);
}
