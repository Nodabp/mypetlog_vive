package com.mypetlog.entity.support;


import com.mypetlog.entity.base.BaseEntity;
import lombok.*;
import jakarta.persistence.*;

@Entity
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@Table(name = "vendor_files")
public class VendorFile extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "vendor_id", nullable = false)
    private Vendor vendor;

    @Column(length = 255, nullable = false)
    private String fileUrl; // FTP 공개 URL

    @Column(length = 100)
    private String contentType;

    @Column(length = 100)
    private String label; // "사업자등록증","내부전경"
}
