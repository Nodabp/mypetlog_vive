# 펫보험 추천 1단계 백엔드 구현 기록

기준일: 2026-11-28. 설계: [AI 펫보험 추천 설계](INSURANCE_RECOMMENDATION_DESIGN_2026-11-28.md) §5·§8·§10 1단계.
AI 호출 없음. 규칙 엔진이 보장 항목·후보 상품·점수를 정하고, 설명은 규칙 근거로 만든 고정 문구(`FALLBACK`)다.

## 확정한 결정
| 항목 | 결정 |
|---|---|
| 스키마 변경 절차 | Flyway ([설정 문서](CONFIGURATION.md) 참고) |
| 상품 구조화 | 상세 테이블 `insurance_product_terms` (기존 `insurance_products` 컬럼 변경 없음) |

## 마이그레이션
| 버전 | 내용 |
|---|---|
| V1 | 기준선: 엔티티에서 생성한 66개 테이블 |
| V2 | 추가만: `coverage_items`, `insurance_product_terms`, `insurance_product_coverages`, `breed_risk_tags`, `recommendation_rules`, `pet_insurance_matches`에 NULL 허용 컬럼 7개(score, rule_version, model_version, input_snapshot, explanation, explanation_source, status)와 유니크 `(pet_id, product_id, rule_version, matched_date)` |
| V3 | 모든 환경에 필요한 기준 데이터: 보장 항목 12개, 규칙 `v1` 20개 |
| V4 | 품종 위험 기준 데이터(아래 V4 절) |
| R(로컬 전용) | `db/local-seed/R__insurance_dev_seed.sql`: 가상 상품 3개(실제 보험사·상품 아님, 예시 도메인 URL). 상품 하나는 확인일을 일부러 오래 둬 `staleSource=true`를 보여 준다 |

## V4: 품종 위험 실데이터 (2026-11-28)
근거: [품종 위험 시드 근거 문서](INSURANCE_BREED_RISK_SOURCES_2026-11-28.md). `V4__breed_risk_reference_data.sql`, 추가만, `not exists`로 재실행 안전, 모든 환경 공통.
- 내용: 보장 항목 `SPINE`(척추·디스크) 1개, 품종 22종(개 15·고양이 7), 위험 태그 65개(중요도·`source_note`·`source_url`). `pet_types`에 DOG/CAT이 없으면 함께 추가한다(이름 강아지·고양이). 품종은 같은 종 안에서 이름이 같으면 추가하지 않는다.
- 태그→보장 항목: PATELLA·SKIN·HEART·DENTAL·EYE·URINARY는 같은 코드, HIP→JOINT, BRACHY→RESPIRATORY, KIDNEY→URINARY, SPINE→SPINE. `SENIOR`는 품종 태그로 넣지 않는다(나이 규칙이 처리).
- `risk_tag` 값은 원 태그를 한글 라벨(슬개골·고관절·피부·심장·치과·안과·신장·비뇨기·단두종 호흡기·척추·디스크)로 둔다. 화면에 "품종 위험 태그: 라벨"로 보이기 때문이다. 같은 보장 항목에 태그가 둘이면(페르시안 신장 HIGH·비뇨기 MEDIUM) 엔진이 더 높은 중요도 하나만 쓴다.
- 품종 이름: 문서의 "푸들(토이·미니어처)"는 `푸들`, "웰시 코기(펨브로크)"는 `웰시 코기`, "코리안 숏헤어(국내 단모 혼종묘)"는 `코리안 숏헤어`로 둔다(기존 로컬 시드 이름과 일치). 체급(`size_group`)은 근거 문서에 없어 일반 분류로 넣었다.
- 제외: 근거 미확인 8행(말티즈 EYE, 포메라니안 SKIN, 비숑 프리제 PATELLA, 시바 이누 PATELLA, 러시안 블루 HEART·KIDNEY, 스코티시 폴드 HEART, 샴 EYE)과 문서 §2.4 추가 제안 태그(OSTEOCHONDRO·ENDOCRINE·CRUCIATE·ONCOLOGY).
- 로컬 시드 정리: 예시 품종·위험 태그 삽입을 제거했고, 예전 예시 태그(`source_note`가 "개발용 예시 데이터…")는 시드 실행 시 삭제한다. 가상 상품 3개는 유지. 반복 마이그레이션이라 체크섬이 바뀌어 로컬 DB에서 한 번 다시 실행되며 멱등이다.
- 엔진 변경 없음. 규칙 `v1` 그대로.
- 검증: 새 MySQL 8.4.13에서 V1~V4 적용, V4 재실행·시드 2회 실행 시 건수 불변(품종 22, 태그 65). `RecommendationEngineTest` 11건, `LocalInsuranceRecommendationIntegrationTest` 5건(닥스훈트 SPINE HIGH, 프렌치 불독 RESPIRATORY HIGH, 페르시안 URINARY HIGH 등 실데이터), 컨트롤러·`MypetlogApiApplicationTests`·`LocalPetIntegrationTest`를 `validate`로 통과.

## 테이블 요약
- `insurance_product_terms`: 상품 1:1(`product_id` 유니크). 대상 종(DOG/CAT/BOTH), 가입 연령(개월), 갱신 한도(년), 대표 보험료(`monthly_premium_from_*`, `Money`), 산정 기준, 보장 비율, 자기부담금(`deductible_*`), 대기 기간(일), `source_url`·`source_checked_at`(필수), `review_status`(DRAFT/PUBLISHED/ARCHIVED), `extraction_model_version`.
- `insurance_product_coverages`: 상품↔보장 항목(한도 `limit_*`, 비고).
- `breed_risk_tags`: 품종↔위험 태그↔보장 항목, 중요도(HIGH/MEDIUM/LOW), 근거(`source_note`, `source_url`).
- `recommendation_rules`: `(rule_version, rule_key, rule_value, active)`. 활성(`active=1`) 버전 중 가장 최근 행의 버전을 사용한다. 값을 바꾸려면 새 `rule_version` 세트를 추가하고 활성 전환한다.

## 규칙 v1 (설계 §5)
1. 입력: 종(품종의 `pet_types.code`), 나이(생일 기준 개월), 품종 위험 태그.
2. 필요 보장: 품종 태그 → 나이 구간(12개월 이하 / 노령: 강아지 7세·고양이 10세 이상) → 기본(ACCIDENT, SURGERY, HOSPITALIZATION). 같은 보장은 가장 높은 중요도, 동률이면 구체적인 근거(품종>나이>기본)를 이유로 쓴다. 정렬: 중요도 → 코드.
3. 상품 필터: `PUBLISHED`·활성 상품, 종(품종을 모르면 BOTH 상품만, 강아지·고양이 외 종은 없음), 가입 연령(경계 포함, 나이를 모르면 연령 필터 생략). 확인일이 180일을 넘으면 제외하지 않고 `staleSource=true`.
4. 점수(0~100): 필요 보장 충족도 60 + 보장 비율 20 + 자기부담금 10(10만 원 이상이면 0) + 대기 기간 10(90일 이상이면 0). 값이 없으면 해당 항목 0점. 중요도 배점 HIGH 3 / MEDIUM 2 / LOW 1. 정렬: 점수 ↓, 충족 개수 ↓, productId ↑. 최대 5개.
5. 결정성: 엔진은 입출력만 있는 순수 함수이고 정렬이 입력 순서에 의존하지 않는다. 같은 입력·같은 `ruleVersion`이면 같은 결과이며(`generatedAt` 제외) 단위 테스트로 확인한다.
6. 저장(설계 §5.7): 노출한 상품마다 `pet_insurance_matches`에 점수·`ruleVersion`·입력 스냅샷(종, 나이 구간, 위험 태그, 필요 보장 코드; 이름·연락처·사진 없음)·설명을 남긴다. 같은 날 같은 입력의 재요청은 같은 행을 갱신한다. 저장 실패는 응답을 막지 않는다.

## API (프론트와 고정한 계약)
`GET /api/user/pets/{petId}/insurance-recommendations` → `ApiResponse<InsuranceRecommendationDTO>`.
본인 반려동물만(`PetOwnership`): 비로그인 401, 타인 펫 403, 없는 펫 404, 잘못된 ID 400. 응답은 `Cache-Control: no-store`.
필드: `petId, ruleVersion, generatedAt(초 단위 ISO), disclaimer, coverageNeeds[{code,name,importance,reason}], products[{productId,name,providerName,score,matchedCoverageCodes,monthlyPremiumFrom{amount,currency}|null,coverageRatePercent,sourceUrl,sourceCheckedAt,staleSource}], explanation{text,source}`.
`monthlyPremiumFrom.amount`는 `32000`처럼 불필요한 소수 자리를 제거한다. 계약은 지시받은 형태에서 바꾸지 않았다.

## 어드민 등록 화면에 필요한 정보
- 상품 등록은 두 테이블: `insurance_products`(name, provider_name, plan_code, active) + `insurance_product_terms`(위 필드). 보장 항목은 `insurance_product_coverages`에 `coverage_items.code`로 연결한다.
- 고객에게는 `review_status=PUBLISHED`이고 상품 `active=1`·삭제 안 됨인 것만 보인다. `source_url`·`source_checked_at`은 필수.
- 확인일을 180일 넘게 갱신하지 않으면 고객 화면에 갱신 필요로 표시된다(`SOURCE.STALE_DAYS`).
- 품종 위험 태그(`breed_risk_tags`)와 규칙 값 편집 화면은 설계 §4.2의 어드민 수정 항목이다. 이번에는 SQL·시드로만 넣을 수 있다.
- 열거 값: `target_species` DOG/CAT/BOTH, `review_status` DRAFT/PUBLISHED/ARCHIVED, `importance` HIGH/MEDIUM/LOW.

## 검증 (2026-11-28, 로컬 새 MySQL 8.4.13 인스턴스)
| 항목 | 결과 |
|---|---|
| 빈 DB에 V1~V3 Flyway 적용 | 통과 (3개 적용, 이력 기록) |
| V1까지 있는 기존 DB 기준선 처리 후 V2·V3 | 통과 (Spring 자동 구성으로 BASELINE+SQL 2건, `validate` 기동 통과) |
| 로컬 시드(`db/local-seed`) 적용 | 통과 (태그 19, 상품 3, 상품 보장 19, 품종 7) |
| 엔티티↔마이그레이션 일치 | `LocalPetIntegrationTest` 14건, `MypetlogApiApplicationTests`, 신규 통합 테스트를 `validate`로 실행해 통과 |
| `RecommendationEngineTest` | 9건 통과 |
| `InsuranceRecommendationControllerTest` | 6건 통과 |
| `LocalInsuranceRecommendationIntegrationTest` | 4건 통과 (JWT 로그인, 소유권 401/403/404, DML 전용 계정, 이력 저장, 개인정보 미포함, 직렬화 형식) |
| Core 검증 목록과 같은 테스트(common-core·api·admin) + API·어드민 bootJar | 통과 (스크립트를 거치지 않고 같은 Gradle 대상을 직접 실행) |
| 전체 `gradlew build`, `InvokeVerificationPipeline.ps1`·`PrepareVerificationDb.ps1` 실제 실행 | 미수행. PowerShell 7이 이 환경에 없어 변경한 스크립트 3개는 구문 검사(오류 0)만 했고, 같은 절차(새 인스턴스 → root로 Flyway → 앱 계정으로 `validate` 테스트)를 수동으로 재현했다 |
