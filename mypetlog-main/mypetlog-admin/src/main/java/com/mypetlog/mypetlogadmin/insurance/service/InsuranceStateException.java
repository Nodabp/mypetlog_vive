package com.mypetlog.mypetlogadmin.insurance.service;

/** 허용되지 않는 상태 전이·수정. */
public class InsuranceStateException extends RuntimeException {
    public InsuranceStateException(String message) {
        super(message);
    }
}
