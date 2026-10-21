package com.mypetlog.entity.system;


import com.mypetlog.entity.base.BaseEntity;
import lombok.*;
import jakarta.persistence.*;

@Entity
@Table(name = "file_uploads")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class FileUpload extends BaseEntity {

    @Column(length = 100, nullable = false)
    private String storageProvider; // "FTP","S3"

    @Column(length = 255, nullable = false)
    private String storagePath;     // FTP 경로

    @Column(length = 255)
    private String publicUrl;                         // 외부 접근 URL(옵션)

    @Column(length = 150)
    private String originalFilename;

    @Column(length = 100)
    private String contentType;

    @Column(nullable = false)
    private Long sizeBytes;

    @Column(length = 64)
    private String checksum; // SHA-256 등

    // 다형 참조
    @Column(length = 40)
    private String targetType; // "VENDOR","BOARD","SHOP_PRODUCT"

    @Column
    private Long targetId;
}
