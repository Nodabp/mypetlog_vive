package com.mypetlog.entity.user;

import com.mypetlog.entity.base.BaseEntity;
import lombok.*;
import jakarta.persistence.*;

@Entity

@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@Getter
@Table(name = "terms_agreements",
        uniqueConstraints = @UniqueConstraint(
                name = "uq_terms_user_code",
                columnNames = {"user_id", "termCode", "version"})
)
public class TermsAgreement extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    private Users users;

    @Column(length = 50, nullable = false)
    private String termCode; // "SERVICE","PRIVACY"

    @Column(length = 20, nullable = false)
    private String version;  // "v1.2"

    @Column(nullable = false)
    private Boolean agreed;
}