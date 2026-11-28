package com.mypetlog.mypetlogadmin.insurance.service;

import java.util.List;

/** 입력·승인 검증 실패. 각 항목은 폼 필드 경로와 메시지를 가진다. */
public class InsuranceValidationException extends RuntimeException {
    public record Issue(String field, String message) {
    }

    private final List<Issue> issues;

    public InsuranceValidationException(List<Issue> issues) {
        super(issues.isEmpty() ? "검증 실패" : issues.get(0).message());
        this.issues = List.copyOf(issues);
    }

    public List<Issue> issues() {
        return issues;
    }
}
