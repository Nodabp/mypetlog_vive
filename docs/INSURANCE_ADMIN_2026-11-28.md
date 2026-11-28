# 펫보험 상품 어드민 등록·검수 (2026-11-28)

공시 자료를 보고 어드민이 펫보험 상품을 등록·수정·승인하는 기능이다(`mypetlog-admin`). 1단계 규칙 엔진은 `PUBLISHED`이고 `active`인 상품만 추천 후보로 쓰므로, 이 화면이 SQL 시드 외의 입력 경로가 된다. 나중에 3단계 AI 약관 추출 결과도 `DRAFT`로 같은 검수 흐름에 들어온다.

## 화면·엔드포인트
모두 `/admin/**` 아래이며 기존 `AdminSecurityConfig`의 ADMIN 권한 규칙을 그대로 쓴다(새 역할·인증 로직 없음). 변경 요청(POST)은 기존 설정대로 CSRF 토큰이 필요하다.

| 메서드·경로 | 설명 |
|---|---|
| GET `/admin/insurance/list?status=&page=` | 목록(상품명·보험사·상태·활성·확인일), 상태 필터, 180일 경과 시 "갱신 필요" 표시, 노출 조건 안내 |
| GET `/admin/insurance/{id}` | 상세. 현재 고객 노출 여부, 승인·보관 버튼 |
| GET·POST `/admin/insurance/create` | 등록(DRAFT로 저장) |
| GET·POST `/admin/insurance/{id}/edit` | 수정(DRAFT·PUBLISHED만) |
| POST `/admin/insurance/{id}/approve` | DRAFT → PUBLISHED |
| POST `/admin/insurance/{id}/archive` | PUBLISHED → ARCHIVED |

구성: `insurance/{controller,dto,service}`, `repository/insuranceRepository`, 템플릿 `templates/insurance/*`, 메뉴·홈 카드는 `index.html`. 바인딩은 허용 필드만 받는다(상태·id·타임스탬프는 받지 않는다).

## 저장 구조
- `insurance_products`: name, provider_name, plan_code, active
- `insurance_product_terms`(상품당 1행): 대상 종, 가입 연령(개월) 최소·최대, 갱신 한도(세), 대표 월 보험료 + 산정 기준, 보장 비율, 자기부담금, 대기 기간, `source_url`, `source_checked_at`, `review_status`. 금액은 KRW로 저장한다.
- `insurance_product_coverages`: `coverage_items` 중 선택한 항목과 한도·비고. 수정 시 선택 해제된 연결 행은 삭제한다((상품, 항목) 유니크 제약 때문에 소프트 삭제를 쓰지 않음).
- 엔티티·마이그레이션은 바꾸지 않았다. 상품 `coverage_detail`·`exclusions` 컬럼은 화면에서 다루지 않는다.

## 검증 규칙 (서버, `InsuranceProductAdminService.validate`)
- 필수: 상품명(150자), 보험사(200자), 대상 종, 출처 URL, 확인일.
- 출처 URL: 500자 이내, 호스트가 있는 `http`/`https`만 허용(`javascript:`·`ftp:` 거부). 확인일은 오늘 이후 불가.
- 가입 연령 0~600개월, 최소 ≤ 최대. 갱신 한도 0~50, 보장 비율 0~100, 대기 기간 0~3650.
- 금액(대표 보험료·자기부담금·보장 한도)은 0 이상, 1조 이하, 소수 4자리 이내. 대표 보험료를 넣으면 산정 기준도 필수(문구 가이드 §2.2).
- 보장 항목: 카탈로그에 없는 항목·중복 거부, 비고 300자.
- DRAFT는 보장 연결 0개로도 저장 가능. PUBLISHED 수정과 승인에는 보장 1개 이상이 필요하다.
- 금지 표현 경고: 상품명·산정 기준·비고에서 문구 가이드 §3의 대표 14개 패턴(BAN-01·02·07·08·09·12·13·14·15·18·19·29·33·35)을 검사해 **경고만** 표시하고 저장은 막지 않는다.

## 상태 전이
```
등록 → DRAFT ──승인──▶ PUBLISHED ──보관──▶ ARCHIVED
```
- 승인: DRAFT만 가능. 저장된 값을 같은 검증으로 다시 확인하고 보장 연결 1개 이상을 요구한다.
- 보관: PUBLISHED만 가능. ARCHIVED는 수정·재승인 불가(되돌리려면 새로 등록).
- 그 외 전이는 오류 메시지와 함께 거부한다. 존재하지 않거나 삭제된 상품은 404 화면.
- 이미 PUBLISHED인 상품을 수정하면 재승인 없이 바로 반영된다(화면에 경고 표시). 확인일 갱신을 위해 허용했다.
- 고객 추천에는 PUBLISHED이고 `active`인 상품만 보인다는 안내를 목록·상세·등록 화면에 표시한다. 확인일이 180일을 넘으면(`STALE_DAYS`, api의 `SOURCE.STALE_DAYS`와 같은 값) 고객 화면에 갱신 필요로 표시된다.

## 권한·감사
- 기존 체계 사용: `/admin/**`는 ADMIN 롤만. 일반 사용자는 403, 비로그인은 로그인 화면으로 이동.
- 감사 정보: 기존 엔티티에는 `created_at`·`updated_at`만 있고 작성자·승인자 컬럼이 없다. 새로 만들지 않았다(엔티티 변경 금지 범위). 승인자 기록이 필요하면 엔티티·마이그레이션 변경이 필요하다.

## 테스트
- `InsuranceProductAdminServiceTest`(18건, 목 저장소): 등록 시 DRAFT·KRW 저장, 필수값·URL·범위·금액·확인일·보장 검증, 금지 표현 경고, 수정 규칙, 승인·보관 전이와 거부, 180일 경과·고객 노출 판정.
- `InsuranceAdminControllerTest`(11건, `@WebMvcTest`+실제 보안 설정): 비로그인·일반 사용자 차단, CSRF 필수, 목록 이스케이프, 승인 폼의 CSRF 토큰, 검증 실패 400, 타입 오류, 상태·id 바인딩 차단, 승인·보관 결과 메시지.
- 전체 `gradlew build` 통과(2026-11-28). DB 통합 테스트는 작성·실행하지 않았다(아래 남은 일).

## 남은 일
- 승인자·승인 시각 기록(엔티티 변경 필요).
- DB가 필요한 통합 테스트(`@EnabledIfEnvironmentVariable` 방식, 전용 로컬 DB): 등록→승인→api 추천 노출 확인.
- 브라우저에서 실제 화면 확인(이번에는 템플릿 렌더링을 MockMvc로만 확인).
- 품종 위험 태그·추천 규칙 편집 화면은 이번 범위 밖.
- 3단계에서 AI 추출 결과(`extraction_model_version`)를 DRAFT로 넣을 때 원문 대조 화면.
