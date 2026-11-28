package com.mypetlog.ai;

import java.util.List;

/**
 * 설명 생성 입력. 규칙 엔진이 확정한 근거만 담는다(이름·연락처 등 개인 정보는 넣지 않는다).
 *
 * @param subject   설명 대상(예: 추천된 보장 항목 또는 상품 이름)
 * @param evidences 규칙 엔진이 적용한 근거 문장 목록
 */
public record ExplanationRequest(String subject, List<String> evidences) {

    public ExplanationRequest {
        evidences = evidences == null ? List.of() : List.copyOf(evidences);
    }
}
