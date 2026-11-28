# AI 펫보험 추천 설계 (정보 제공형)

기준일: 2026-11-28. 기준 코드: 브랜치 `main`, 커밋 `2c865af`.
이 문서는 **설계 문서**다. 코드·엔티티·스키마를 변경하지 않으며, 아래 제안은 구현 완료를 뜻하지 않는다.
선행 문서: [추가 기능 DB 요구사항](DB_EXTENSION_REQUIREMENTS_2026-11-17.md) §3(보험 추천)·§6(결정 항목 4~6).

## 1. 목적과 범위

| 항목 | 결정 |
|---|---|
| 서비스 성격 | **정보 제공형**. 반려동물에게 필요한 *보장 항목*을 추천하고, 공시 자료 기반 상품 정보를 출처와 함께 보여 준다 |
| 수익 | 없음. 수수료·제휴 광고·가입 대행을 하지 않는다 (포트폴리오 프로젝트, 소스 공개 예정) |
| 완성도 기준 | 실서비스가 가능한 수준을 전제로 설계한다 (책임 문구·재현성·장애 대체·개인정보 경계 포함) |
| 제외 | 보험 가입·견적·청구 처리, 보험사 실시간 API 연동, 웹 크롤링 |

### 1.1 하지 않는 것과 이유
- **특정 상품 가입 권유·대가 수취**: 보험 모집·중개로 해석될 여지가 있어 하지 않는다. 화면에는 "정보 제공이며 가입 권유가 아님" 안내를 고정 노출한다.
- **크롤링**: 공개 저장소에 남기기에 이용약관·저작권 위험이 크다. 상품 정보는 공개 공시 자료를 어드민이 직접 등록한다.
- **보험사 API 연동**: 업계 공통 API는 계약된 플랫폼 전용이라 사용할 수 없다. 대신 어댑터 구조와 가짜 구현으로 확장 지점만 보여 준다.

## 2. 핵심 결정 요약

| # | 결정 | 근거 |
|---|---|---|
| D1 | **규칙 엔진이 후보를 정하고, LLM은 설명·약관 추출만** 맡는다 | 결과 재현성·검증 용이성. LLM 장애 시에도 추천 유지 |
| D2 | 상품 데이터는 **어드민 등록 + AI 구조화 추출 + 어드민 검수** | 공개 API 없음 (§4) |
| D3 | 데이터 출처는 `InsuranceCatalogSource` **어댑터**로 분리 | 향후 제휴 API가 생겨도 구현체만 교체 |
| D4 | AI 연동은 **Spring AI 2.0** (OpenAI 호환 모듈) | Boot 4.0/4.1·Jackson 3 공식 지원. 공급자 교체가 설정만으로 가능 |
| D5 | 기본 LLM은 **리버 AI 게이트웨이의 DeepSeek V4.1 Flash**, 대체는 **Ollama** | 실호출 테스트 통과(§7). 공개 저장소 열람자는 키 없이 Ollama로 실행 |
| D6 | 외부 LLM에는 **파생 정보만** 보낸다. 건강 기록은 1차 입력에서 제외 | 개인·민감 정보 국외 이전 회피 (§9) |

## 3. 전체 구조

```
[어드민]                                         [고객]
 공시 PDF 업로드 ─▶ 약관 추출(LLM) ─▶ 검수·승인      반려동물 프로필 (종·품종·나이)
        │                                  │                 │
        ▼                                  ▼                 ▼
 InsuranceCatalogSource ───────────▶ 상품 카탈로그 ─▶ 규칙 엔진 ◀─ 품종 위험 태그 시드
   ├ AdminCuratedSource (사용)                         │
   └ PartnerApiSource (가짜 구현·계약 테스트)            ▼
                                       필요 보장 항목 + 후보 상품 + 점수
                                                       │
                                                       ▼
                                          LLM 설명 (실패 시 규칙 문구로 대체)
                                                       │
                                                       ▼
                                  추천 화면 ─▶ 보험사 공식 페이지 링크만
```

### 3.1 모듈 배치 (제안)

| 위치 | 담당 |
|---|---|
| `mypetlog-common-entity` | 보험 엔티티 확장 (§8) |
| **신규 `mypetlog-common-ai`** | Spring AI 의존성, `ChatClient` 설정, LLM 포트 인터페이스(`RecommendationExplainer`, `PolicyExtractor`), 프롬프트 템플릿, 장애 대체 |
| `mypetlog-api` | 고객 추천 API, 규칙 엔진, 캐시 |
| `mypetlog-admin` | 상품 등록·PDF 업로드·추출 검수 화면과 API |
| `mypetlog_customer-main` | 추천 화면 (React 19 + TanStack Query) |

- Spring AI 의존성을 `common-core`에 넣지 않고 별도 모듈로 둔다. AI를 쓰지 않는 모듈의 의존성·기동 설정에 영향을 주지 않기 위해서다.
- 서비스 코드는 Spring AI 타입이 아니라 위 포트 인터페이스에만 의존한다.

## 4. 데이터 연결 방식

### 4.1 상품 데이터
1. 어드민이 보험사 공시 **상품요약서·약관 PDF**와 출처 URL·확인일을 등록한다.
2. `PolicyExtractor`가 PDF를 읽어(Spring AI PDF reader) **구조화 필드**(§8.1)를 JSON으로 추출한다.
3. 추출 결과는 `DRAFT` 상태로 저장되고, 어드민이 원문과 나란히 비교·수정 후 `PUBLISHED`로 승인한다.
4. 고객 추천에는 `PUBLISHED` 상품만 쓴다. 확인일이 일정 기간(예: 180일)을 넘으면 "정보 갱신 필요" 표시.

### 4.2 품종 위험 데이터
- 공개 API가 없으므로 **시드 테이블**로 관리한다: 품종 → 위험 태그(예: 슬개골, 피부, 심장, 치과, 노령) + 근거 출처.
- 시드는 어드민에서 수정 가능하게 하고, 변경 시 규칙 버전을 올린다.

### 4.3 확장 어댑터
- `InsuranceCatalogSource` 인터페이스: `fetchProducts()`, `sourceCode()`.
- `PartnerApiSource`는 WireMock 가짜 서버를 대상으로 한 구현과 계약 테스트까지만 둔다. 운영 설정에서는 비활성.

## 5. 추천 흐름

1. **입력 구성**: 반려동물의 종·품종·나이(`birthDate`로 계산)·성별. 사용자가 선택 입력하는 관심 보장(예: "치과 보장 필요")은 선택 사항.
2. **필요 보장 항목 도출**: 품종 위험 태그 + 나이 구간 규칙 → 보장 항목 목록과 중요도.
3. **상품 필터**: 대상 종, 가입 가능 연령, 활성·`PUBLISHED`, 확인일 유효.
4. **점수 계산**: 필요 보장 충족도, 자기부담·보장 비율, 면책·대기 기간을 가중 합산. 가중치는 규칙 테이블에 두고 `ruleVersion`으로 관리.
5. **설명 생성**: 상위 후보와 근거(어떤 규칙이 적용됐는지)를 LLM에 넘겨 2~4문장 설명 생성. 상품 권유 표현 금지를 시스템 프롬프트에 명시.
6. **장애 대체**: LLM 타임아웃·오류 시 규칙 근거로 만든 고정 문구를 반환한다. 추천 결과 자체는 항상 규칙 엔진 결과다.
7. **저장**: `PetInsuranceMatch`에 점수·규칙/모델 버전·입력 요약 스냅샷을 남긴다. 같은 입력·같은 규칙 버전이면 캐시 결과를 재사용한다.

### 5.1 LLM 출력 원칙
- 설명은 **규칙 엔진이 넘긴 근거 안에서만** 작성하게 한다. 근거에 없는 보장·금액을 만들어 내면 안 된다.
- 약관 추출 결과는 사람이 검수하기 전에는 고객에게 노출하지 않는다.
- 약관 PDF 본문은 신뢰할 수 없는 입력으로 다룬다(문서 안의 지시문 무시, 추출 스키마 외 출력 거부).

## 6. 기술 스택

| 영역 | 선택 | 비고 |
|---|---|---|
| AI 프레임워크 | Spring AI 2.0.x | Boot 4.0/4.1, Jackson 3 공식 지원. **현재 조합(Boot 4.1.2·JDK 25)에서 빌드 검증 필요** |
| LLM 호출 | `ChatClient` + Advisor (OpenAI 호환 모듈) | 공급자 교체는 설정으로 |
| 구조화 출력 | Spring AI structured output → Java record | 리버 AI에서 `json_object` 동작 확인 |
| PDF 읽기 | `spring-ai-pdf-document-reader` | PDFBox 기반 |
| 장애 대응 | Resilience4j (타임아웃·서킷 브레이커) | 실패 시 규칙 문구 대체 |
| 캐시 | Spring Cache + Caffeine | 키: petId + 입력 해시 + ruleVersion + modelVersion |
| 비동기 | `@Async` | PDF 추출 작업. Spring Batch는 통계 기능과 함께 검토 |
| 관측 | Micrometer | Spring AI 기본 관측(토큰·지연) 활용 |
| 규칙 엔진 | 순수 Java + DB 규칙 테이블 | Drools 등은 규모 대비 과함 |
| 테스트 | JUnit, WireMock, Testcontainers(MySQL) | LLM·제휴 API는 가짜 서버로 대체 |
| RAG (4단계) | 1순위 pgvector(Docker), 소규모는 `SimpleVectorStore` | MySQL 8.4는 벡터 검색 미지원. 임베딩은 Ollama 로컬 |
| 프론트 | React 19 + TanStack Query | 설명 스트리밍(SSE)은 선택 |

### 6.1 설정 (초안)

`config/local.properties` (Git 제외)에 키가 있다: `com.mypetlog.ai.river.api-key`.

```properties
# 공급자 공통 (리버 AI, OpenAI 호환)
spring.ai.openai.base-url=https://api.river.ai/v1
spring.ai.openai.api-key=${com.mypetlog.ai.river.api-key}
spring.ai.openai.chat.options.model=deepseek-ai/DeepSeek-V4.1-Flash
spring.ai.openai.chat.options.temperature=0.2
```

- `base-url`에는 **`/v1`을 포함해야 한다**. Spring AI 2.0.3은 `openai-java` 클라이언트를 써서 `{base-url}/chat/completions`로 요청한다. 0단계에서 가짜 서버로 경로를 확인했고, 리버 AI 실호출은 `/v1` 포함 시 성공·미포함 시 실패했다.
- 스타터는 채팅 외 모델(임베딩·이미지·음성·모더레이션) 빈도 만들어 키가 없으면 기동에 실패한다. `mypetlog-common-ai`의 `AiDefaultsEnvironmentPostProcessor`가 이들을 기본 `none`으로 두고, `com.mypetlog.ai.enabled=true`일 때만 채팅을 켠다.
- 프로필 분리: `ai-river`(기본), `ai-ollama`(키 없이 실행), `ai-off`(LLM 비활성, 규칙 문구만). 예제 파일에는 키 이름만 빈 값으로 둔다.
- 작업별 모델은 `com.mypetlog.ai.models.explain` / `com.mypetlog.ai.models.extract`처럼 따로 지정할 수 있게 한다.

## 7. LLM 공급자 테스트 결과 (2026-11-28)

대상: `https://api.river.ai/v1`, OpenAI 호환, `Authorization: Bearer`. 테스트 모델 `deepseek-ai/DeepSeek-V4.1-Flash`.

| 기능 | 결과 | 응답 시간 | 토큰(입력/출력) |
|---|---|---|---|
| 모델 목록 | 9개 (DeepSeek, Kimi, GLM, Qwen, NVIDIA Nemotron) | 약 1초 | - |
| 대화(한국어) | 정상 | 1.8초 | 27/92 |
| JSON 강제(`json_object`) | 유효 JSON | 2.2초 | 40/154 |
| 도구 호출 | `tool_calls` 정상 | 1.2초 | 280/42 |
| 임베딩 | 불가 (임베딩 모델 없음) | - | - |
| 스트리밍·`json_schema`·다른 모델 | 미확인 | - | - |

- 테스트는 curl로 직접 호출했다. Spring AI를 통한 호출은 아직 검증하지 않았다.
- 약관 추출 모델은 3단계에서 DeepSeek·Kimi·GLM을 같은 약관 3~5건으로 비교해 정한다.

## 8. 데이터 모델 변경안

**모두 추가만 한다** (선행 문서 §1 개편 기간 원칙). 스키마 반영 절차(수동 DDL vs 마이그레이션 도구)는 선행 문서 §6 결정 1에 따른다. **구현 전 사용자 확인 필요.**

### 8.1 `insurance_products` 구조화 (컬럼 추가 또는 `insurance_product_terms` 상세 테이블)

| 필드 | 설명 |
|---|---|
| `targetSpecies` | DOG / CAT / BOTH |
| `minJoinAgeMonths`, `maxJoinAgeMonths`, `renewalLimitAgeYears` | 가입·갱신 연령 |
| `monthlyPremiumFrom` (`Money`), `premiumBasis` | 대표 보험료와 산정 기준 문구 |
| `coverageRatePercent`, `deductible` (`Money`) | 보장 비율·자기부담금 |
| `waitingPeriodDays` | 대기 기간 |
| `sourceUrl`, `sourceCheckedAt` | 출처와 확인일 (필수) |
| `reviewStatus` | DRAFT / PUBLISHED / ARCHIVED |
| `extractionModelVersion` | 추출에 쓴 모델 |

### 8.2 신규 테이블

| 테이블 | 내용 |
|---|---|
| `coverage_items` | 보장 항목 카탈로그 (코드·이름·설명) |
| `insurance_product_coverages` | 상품 ↔ 보장 항목 (한도, 비고) |
| `breed_risk_tags` | 품종 ↔ 위험 태그 ↔ 보장 항목, 근거 출처 |
| `recommendation_rules` | 나이 구간·가중치 등 규칙 값, `ruleVersion` |
| `insurance_source_documents` | 업로드 PDF 메타(파일 경로·해시·출처 URL), 추출 상태 |

### 8.3 `pet_insurance_matches` 보강
`score`, `ruleVersion`, `modelVersion`, `inputSnapshot`(JSON, 파생 정보만), `explanation`, `explanationSource`(LLM / FALLBACK), `status`(SHOWN / CLICKED / HIDDEN). 유니크 제약 `(pet, product, ruleVersion, matchedDate)` 검토.

### 8.4 기존 엔티티 처리
- `RecommendedSupport`: 보장 항목 추천 결과 저장에 재사용 가능한지 구현 시 판단. 맞지 않으면 그대로 둔다(삭제하지 않음).
- `InsuranceReview`: 1차 범위 제외. 도입 시 검수·신고 흐름이 필요하다.

## 9. 개인정보·보안

| 항목 | 원칙 |
|---|---|
| 외부 LLM 전송 범위 | 종·품종·나이 구간·위험 태그 같은 **파생 정보만**. 이름·사진·마이크로칩·연락처·건강 기록 원문은 보내지 않는다 |
| 전송 경로 | 리버 AI 게이트웨이 → 모델 제공사(국외 가능성). 그래서 위 최소화 원칙을 강제한다 |
| 동의 | 1차는 민감 정보를 보내지 않으므로 별도 동의 없이 안내 문구만. 건강 기록을 입력으로 쓰는 단계에서 `TermsAgreement` 약관 코드 추가 |
| 키 관리 | 서버 설정 파일에만 둔다. 프론트 `VITE_` 변수 금지. 로그에 요청 헤더를 남기지 않는다 |
| 권한 | 추천 API는 본인 반려동물만 (`PetOwnership` 재사용). 추출·검수 API는 어드민 권한 |
| 프롬프트 주입 | 약관 PDF·사용자 입력은 데이터로만 프롬프트에 넣고, 출력은 스키마 검증 후 저장 |
| 비용 통제 | 캐시, 요청당 `max_tokens` 상한, 사용자별 호출 빈도 제한 |

## 10. 단계별 구현 계획

| 단계 | 내용 | 완료 조건 |
|---|---|---|
| 0 | Spring AI 2.0 호환 검증 | `mypetlog-common-ai` 모듈에서 Boot 4.1.2·JDK 25로 빌드, 리버 AI 대화 1회 성공 (`ai-off` 프로필로 기존 테스트 통과) |
| 1 | 스키마 구조화, 어드민 수동 등록, 규칙 추천 (AI 없음) | 시드 데이터로 반려동물별 보장 항목·후보 상품·점수가 재현 가능하게 나옴. 단위·통합 테스트 |
| 2 | LLM 설명 + 장애 대체 + 캐시 | WireMock으로 정상·타임아웃·오류 시나리오 테스트, 실제 리버 AI로 수동 확인 |
| 3 | 약관 PDF 추출 + 어드민 검수 | 약관 3~5건 추출 정확도 비교표(모델별), DRAFT→PUBLISHED 흐름 |
| 4 | 약관 질의응답 RAG | Ollama 임베딩 + 벡터 저장소, 근거 문단 표시 |
| 5 | 제휴 API 어댑터 가짜 구현 | WireMock 계약 테스트 |
| - | 고객 추천 화면 | 1단계 결과부터 화면 연결, 안내 문구 고정 노출 |

## 11. 미확인·결정 필요

| # | 항목 | 상태 |
|---|---|---|
| 1 | Spring AI 2.0과 현재 의존성(Jackson 3, springdoc 3.2.0 등) 충돌 | 0단계 확인: 2.0.3에서 Jackson 3.1.7·Framework 7.0.10으로 api/admin과 일치, 충돌 없음. 2.1.0 GA 사용 여부는 미결 |
| 2 | Spring AI `base-url` 실제 동작 | 0단계 확인: `/v1` 포함 필요 (§6.1) |
| 3 | 리버 AI 스트리밍·`json_schema`·호출 한도·이용약관 | 미확인 |
| 4 | 스키마 반영 절차 (수동 DDL vs Flyway 등) | **결정: Flyway** ([설정](CONFIGURATION.md), [1단계 기록](INSURANCE_STAGE1_BACKEND_2026-11-28.md)) |
| 5 | 상품 구조화 방식: 컬럼 추가 vs 상세 테이블 | **결정: 상세 테이블** `insurance_product_terms` |
| 6 | 신규 모듈 `mypetlog-common-ai` 도입 여부 | 제안 |
| 7 | 품종 위험 태그의 근거 출처 선정 | 1단계에서 정리 |
| 8 | 책임·안내 문구 최종안 | 화면 작업 전 |
