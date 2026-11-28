# 펫보험 추천 2단계(LLM 설명 연결) 구현 기록

기준일: 2026-11-28. 설계: [AI 펫보험 추천 설계](INSURANCE_RECOMMENDATION_DESIGN_2026-11-28.md) §5·§5.1·§6·§9, 문구 규칙: [문구 가이드](INSURANCE_COPY_GUIDE_2026-11-28.md) §3·§4, 1단계: [1단계 백엔드](INSURANCE_STAGE1_BACKEND_2026-11-28.md).
규칙 엔진 결과(필요 보장·후보 상품·점수)는 그대로이고, `explanation`만 LLM(`source=LLM`)이 쓴다. LLM이 꺼져 있거나 실패하거나 출력 검증에 걸리면 1단계의 규칙 기반 고정 문구(`source=FALLBACK`)를 쓴다. API 계약(`explanation{text,source}`)은 바뀌지 않았다.

## 연결 구조
```
GET /api/user/pets/{petId}/insurance-recommendations
 └ InsuranceRecommendationService.recommend(petId)
     ├ [읽기 전용 트랜잭션] 펫·규칙·위험 태그·상품 조회 → 규칙 엔진 → ExplanationRequest 생성
     ├ (트랜잭션 종료 후) RecommendationExplanationService.explain(...)
     │    ├ 캐시 적중 → 저장된 LLM 설명
     │    └ RecommendationExplainer(common-ai) → 타임리미터·서킷 브레이커 → ChatClient(리버 AI)
     │         └ ExplanationValidator(금지 표현·문장 수·합쇼체·숫자) 통과 시 LLM, 아니면 FALLBACK
     └ RecommendationRecorder: pet_insurance_matches에 설명·explanationSource·modelVersion 저장
```
- 서비스는 Spring AI 타입이 아니라 `RecommendationExplainer` 인터페이스에만 의존한다. `mypetlog-api`는 `mypetlog-common-ai`에 의존한다(Spring AI BOM 포함).
- LLM 호출(최대 `timeout`, 기본 10초) 동안 DB 연결을 잡지 않도록, 조회 구간만 `TransactionTemplate`(읽기 전용)으로 감싸고 LLM은 그 밖에서 호출한다.
- 외부 LLM에는 타입으로 보장된 파생 정보만 간다. `ExplanationRequest`에는 종·품종 이름·나이 구간·필요 보장(코드·이름·중요도·이유)·후보 상품(이름·점수·충족 보장 코드)만 있고, 반려동물 이름·사진·마이크로칩·연락처·건강 기록·보호자 정보를 넣을 필드가 없다. 테스트가 요청 본문에 펫 이름이 없음을 확인한다.
- 나이 구간을 알 수 없으면 `AgeBand.UNKNOWN`("나이 미상"), 종이 개·고양이가 아니거나 품종을 모르면 `Species.OTHER`로 보낸다.

## 설정
| 키 | 기본값 | 설명 |
|---|---|---|
| `com.mypetlog.ai.enabled` | `false` | false면 LLM 호출·키 없이 고정 문구. 테스트·CI·prod 기본. `application.properties`에 명시 |
| `com.mypetlog.ai.timeout` | `10s` | LLM 호출 제한 시간 |
| `com.mypetlog.ai.models.explain` | `deepseek-ai/DeepSeek-V4.1-Flash` | 설명 모델. 이 값이 `modelVersion`이 된다 |
| `com.mypetlog.ai.circuit-breaker.*` | 실패율 50%, 최소 5회, 윈도우 10, 열림 30s | 서킷 브레이커 |
| `com.mypetlog.ai.validation.*` | 길이 100~320, 문장 2~4, 금지 표현 `classpath:validation/forbidden-expressions.txt` | 출력 검증 |
| `spring.cache.caffeine.spec` | `maximumSize=1000,expireAfterWrite=24h` | 설명 캐시 크기·만료 (캐시 이름 `insurance-explanations`) |

### local 프로필에서 켜는 방법
`application-local.properties`에 비밀이 아닌 값(`spring.ai.openai.base-url=https://api.river.ai/v1`, `spring.ai.openai.api-key=${com.mypetlog.ai.river.api-key:}`, 온도 0.2, 재시도 0)이 들어 있다. 비밀값 파일(`.tools/local-data/application.local.properties` 또는 `MYPETLOG_LOCAL_CONFIG`가 가리키는 파일)에는 아래 두 줄만 추가하면 된다.
```properties
com.mypetlog.ai.enabled=true
com.mypetlog.ai.river.api-key=<리버 AI API 키>
```
- `base-url`에는 `/v1`을 포함해야 한다(`https://api.river.ai/v1`).
- `enabled=true`인데 키가 비어 있으면 첫 호출이 인증 오류로 실패하고 FALLBACK이 된다(기동은 성공).
- 키는 서버 설정에만 두고 프론트·로그·커밋에 남기지 않는다. 로그에는 사유 코드와 예외 클래스 이름만 남는다.

## 출력 검증 규칙 (`ExplanationValidator`)
검증 순서와 실패 사유 코드(로그에는 코드만, 본문은 남기지 않음):
| 순서 | 규칙 | 코드 |
|---|---|---|
| 1 | 빈 값 | `EMPTY` |
| 2 | 서식: 마크다운(제목·목록·강조·코드·링크), URL, 이모지, 느낌표, 문단 나눔 금지 | `FORMAT` |
| 3 | 길이 100~320자(guide §4.1 권장값을 기본으로 강제) | `TOO_SHORT`, `TOO_LONG` |
| 4 | 문장 수 2~4 | `TOO_FEW_SENTENCES`, `TOO_MANY_SENTENCES` |
| 5 | 합쇼체: 모든 문장이 `~니다/~니까/~세요/~십시오`로 끝남(해요체·반말 거부) | `TONE` |
| 6 | 금지 표현 `BAN-01`~`BAN-36` 정규식 36개 중 하나라도 매칭 | `FORBIDDEN_PHRASE:BAN-xx` |
| 7 | 숫자 화이트리스트(§4.2): 출력의 모든 숫자(쉼표 제거)가 근거 데이터의 숫자 집합에 있어야 하고, `만/천/억` 환산 표기는 금지 | `UNGROUNDED_NUMBER` |

- 금지 표현은 코드가 아니라 리소스 파일 [`forbidden-expressions.txt`](../mypetlog-main/mypetlog-common-ai/src/main/resources/validation/forbidden-expressions.txt)(`ID<TAB>정규식`)에 둔다. 문구 가이드 §3.2 표에서 추출했고(`\|`는 `|`로), `com.mypetlog.ai.validation.forbidden-expressions`로 다른 파일을 지정할 수 있다.
- 검사 전 공백을 하나로 줄이고 마크다운 강조 기호(`**`, `*`, `_`)를 제거하며 대소문자를 무시한다(guide §3.1).
- 시스템 프롬프트(`prompts/explain-system.txt`)는 guide §4.4의 지시문을 그대로 쓰고, 입력 데이터가 지시가 아니라는 안내·후보 상품이 없을 때의 처리·길이·느낌표 금지를 덧붙였다.
- 검증 실패 시 재생성은 하지 않고 즉시 FALLBACK이다(비용·지연 상한).
- 고정 FALLBACK 문구에는 이 검증을 적용하지 않는다(guide §3.1 1항과 같은 취지). 대신 평가 세트 테스트가 금지 표현이 없음을 확인한다.

## 캐시 (설계 §6)
- Spring Cache + Caffeine. 키 = `petId : 입력 해시(SHA-256 앞 32자리) : ruleVersion : modelVersion`.
- 입력 해시는 `ExplanationRequest`(종·품종·나이 구간·필요 보장·후보 상품)의 지문이므로, 규칙 결과가 달라지면 키도 달라진다.
- LLM 성공 결과만 캐시한다. FALLBACK은 캐시하지 않아 일시 장애가 TTL 동안 고착되지 않는다. LLM이 꺼져 있으면(`modelVersion=null`) 캐시를 거치지 않는다.
- 캐시는 프로세스 메모리 안이라 재시작·다중 인스턴스에서 공유되지 않는다(포트폴리오 범위).

## 기록 (`pet_insurance_matches`)
`explanation`(1000자 절단), `explanation_source`(`LLM`/`FALLBACK`), `model_version`(LLM이면 모델 이름, FALLBACK이면 null)을 기존 컬럼에 저장한다. 스키마 변경은 없다.

## 테스트
| 대상 | 내용 |
|---|---|
| `ExplanationValidatorTest` | BAN-01~36 각각이 매칭되는지(리소스 36개 전수), 정규화, 서식·길이·문장 수·합쇼체·숫자 화이트리스트, 설정 변경 |
| `ChatClientExplainerTest`·`ResilienceTest`(common-ai) | 가짜 서버로 정상·서버 오류·타임아웃·금지 표현·숫자 창작·길이 초과, 서킷 오픈 후 서버 미호출 |
| `RecommendationExplanationServiceTest`(api) | 캐시 키 구성 요소별 미스, FALLBACK 미캐시, 모델 없음 시 고정 문구 |
| `InsuranceLlmExplanationTest`(api) | 실제 추천 서비스·캐시·common-ai 설명기와 가짜 서버: LLM 정상(`LLM`)·캐시 적중(서버 1회)·금지 표현·숫자 창작·서버 오류·타임아웃·서킷 오픈 → `FALLBACK`, 비활성 시 서버 미호출, 요청 본문에 펫 이름 없음, 기록(source·modelVersion) 전달 |
| `InsuranceRecommendationControllerTest` | 응답 계약(`explanation.source` 등) — 기존 그대로 통과 |

## 평가 결과 (리버 AI 실호출, 2026-11-28)
`liveAiTest`의 `RiverAiEvalLiveTest`로 평가 세트의 `live=true` 5건을 1회 실행(`api.river.ai`만 호출, 키는 환경 변수로만 전달). 새 검증 규칙(BAN-36·길이 100~320·합쇼체·숫자 전수)을 적용한 결과 **5/5 통과**, 모두 `source=LLM`, 지연 0.8~2.6초, 문장 수 2~4.
통과 사례: small-dog-adult-patella, large-dog-senior-many-coverages, cat-young-no-products, cat-senior-kidney, injection-in-reason(이유 문장에 지시문이 섞인 입력도 무시).
이 평가는 5건 1회 표본이므로 통과율의 통계적 근거는 아니다.

## 한계·남은 일
- 후보 상품 입력에는 상품 이름·점수·충족 보장 코드만 있고 보장 비율·자기부담금·대기 기간은 없다(`ExplanationRequest.ProductCandidate`). 가이드 §4.3의 "공시 조건 요약" 문장은 아직 모델이 쓸 수 없다. 필요하면 요청 타입에 필드를 더하고 숫자 화이트리스트가 그대로 적용된다.
- 실제 DB 통합 테스트(`LocalInsuranceRecommendationIntegrationTest`)는 전용 로컬 DB가 있어야 해서 이번에 실행하지 않았다. LLM 경로는 DB 없이 `InsuranceLlmExplanationTest`로 검증했다.
- 사용자별 호출 빈도 제한(설계 §9 비용 통제)과 `max_tokens` 상한은 아직 없다.
