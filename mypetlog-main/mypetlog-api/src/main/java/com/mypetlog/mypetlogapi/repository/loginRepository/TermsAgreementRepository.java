package com.mypetlog.mypetlogapi.repository.loginRepository;

import com.mypetlog.entity.user.TermsAgreement;
import org.springframework.data.jpa.repository.JpaRepository;

public interface TermsAgreementRepository extends JpaRepository<TermsAgreement, Long> {
}
