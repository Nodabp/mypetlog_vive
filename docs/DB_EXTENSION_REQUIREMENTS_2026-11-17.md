# 추가 기능(통계·보험 추천·챗봇) DB 요구사항 정리

기준일: 2026-11-17. 기준 코드: 브랜치 `codex/verification-pipeline`, 커밋 `5d80af4`.
이 문서는 **기획용**이다. 코드·엔티티·스키마를 변경하지 않으며, 아래 제안은 구현 완료를 뜻하지 않는다.

## 1. 전제와 원칙

| 항목 | 상태 | 근거 |
|---|---|---|
| DB 구조의 실체는 `common-entity`의 JPA 엔티티 | 확인 | `DB/DB_SAMPLE.sql`은 0바이트로 기준 문서가 아님 |
| 운영 프로파일은 `ddl-auto=validate` | 확인 | api·admin `application-prod.properties` |
| Flyway·Liquibase 등 마이그레이션 도구 | **없음** | api·admin `build.gradle`에 의존성 없음. 운영 DB 변경 절차는 미확인 |
| 검증용 스키마는 엔티티에서 오프라인 생성 | 확인 | `scripts/verification/GenerateSchema.java` (새 검증 DB 전용) |
| Spring Batch·Spring AI 의존성 | **없음** | 두 모듈 `build.gradle`에 없음 |
| WebSocket | api에만 존재 | `spring-boot-starter-websocket` |
| 공통 컬럼 | 확인 | `BaseEntity`: id(IDENTITY), createdAt, updatedAt, deletedAt(소프트 삭제) |
| 금액 타입 | 확인 | `Money`: `DECIMAL(19,4)` + 통화 3자 |

**개편 기간 원칙**
- 기존 DTO·API 경로·응답 형식·기존 컬럼을 바꾸지 않는다. 변경은 **새 테이블 또는 NULL 허용·기본값이 있는 새 컬럼 추가**로 한정한다.
- `validate` 환경이므로 엔티티를 추가하면 DB에도 같은 테이블이 있어야 기동된다. 반영 절차(수동 DDL 또는 마이그레이션 도구 도입)는 §6의 결정 항목이다.
- 미사용 엔티티(약 30개)는 삭제하지 않는다. 사용하게 될 테이블로 취급한다.

## 2. 통계 (Spring Batch 계획)

### 현재 구조
`statistics`: metric, granularity, periodStart, dimensionKey, dimensionValue, value(Double). `dashboard_widgets`: owner(관리자), widgetType, configJson(400자), sortOrder.

### 부족한 점과 제안

| 구분 | 문제 | 제안(추가만) |
|---|---|---|
| 중복 방지 | (metric, granularity, periodStart, dimension) 유니크 제약 없음. 배치 재실행 시 중복 행 가능 | 유니크 제약 추가로 upsert 가능하게 함. dimension이 NULL인 행의 유니크 처리 방식은 결정 필요(MySQL은 NULL을 중복으로 보지 않음 → 빈 문자열 정규화 등) |
| 값 타입 | `Double`은 매출 등 금액 지표에 부적합 | `DECIMAL` 값 컬럼 추가. 기존 `value`는 유지 |
| 기간 | 종료일 없음 | `periodEnd` 추가(NULL 허용) |
| 이력 | 집계 실행 이력·기준 시각 없음 | 집계 실행 이력 테이블 또는 `computedAt`, `jobRunId` 컬럼 |
| 조회 성능 | 인덱스 없음 | (metric, granularity, periodStart) 조회 인덱스 |
| 지표 정의 | 주석 예시가 예약·업체 중심. 지금 구현 도메인(쇼핑·커뮤니티·마켓·회원)의 지표 목록 미정 | **지표 카탈로그를 먼저 정의**(§2.1) |
| 배치 인프라 | Spring Batch 메타 테이블(`BATCH_*`)이 필요 | 별도 스키마 또는 같은 DB 결정 필요. 운영 `validate`와 반영 절차 연동 |
| 위젯 | `configJson` 400자 한계 | 길이 확대 또는 TEXT 전환 검토 |

### 2.1 지표 카탈로그 초안 (결정 필요, 기존 데이터로 계산 가능 여부 미검증)
- 쇼핑: 일/주/월 주문 수, 결제 완료 금액, 상품·카테고리별 판매량, 쿠폰 사용 건수 — 원천: `ShopOrder`, `ShopOrderItem`, `ShopOrderDiscount`, `ShopPaymentLog`
- 커뮤니티: 게시글·댓글·좋아요 수 — 원천: `Board*`
- 마켓: 등록·거래 완료 건수 — 원천: `Market*`
- 회원: 가입 수 — 원천: `Users`
- 예약·업체 지표는 해당 기능이 구현된 뒤 추가

각 지표는 원천 테이블의 `createdAt`·`deletedAt`·상태 값으로 일관되게 계산 가능한지 확인해야 한다. 이 확인은 아직 수행하지 않았다.

## 3. 보험 추천 (Spring AI 판단 포함)

### 현재 구조
`insurance_products`(이름·보장 상세 4000자·면책 4000자·보험사·플랜 코드·활성), `insurance_reviews`, `pet_insurance_matches`(pet, product, matchedDate, reason 400자), `recommended_supports`(pet, tag, reason, targetServiceHint, modelVersion).

### 부족한 점과 제안

| 구분 | 문제 | 제안(추가만) |
|---|---|---|
| 상품 구조화 | 보장 내용이 자유 텍스트라 규칙 필터링 불가 | 대상 종·품종 범위, 가입 가능 최소·최대 연령, 갱신 한도 연령, 보험료(`Money`)와 기준, 보장 비율, 자기부담금, 면책·대기 기간, 정보 출처 URL·확인일 컬럼 또는 별도 상세 테이블 |
| 반려동물 속성 | 종은 breed→type으로 알 수 있으나 체중·중성화 여부 없음. 연령은 `birthDate`로 계산 | 체중·중성화 컬럼 추가는 **선택**. 추천 입력으로 실제 필요한지 먼저 결정 |
| 건강 기록 | 진단·치료·처방이 자유 텍스트 | 추천 입력으로 쓰려면 구조화된 질환 분류가 필요. 민감 정보이므로 추천 입력에서 제외할지 결정 |
| 매칭 결과 | 점수·모델 버전·입력 스냅샷·사용자 반응 없음. (pet, product, matchedDate) 유니크 없음 | score, ruleVersion/modelVersion, 입력 요약(JSON), 상태(노출·클릭·숨김), 유니크 제약 |
| 동의 | 건강 정보의 외부 LLM 전송 동의 기록 필요 | `TermsAgreement`는 (user, termCode, version, agreed)를 저장하므로 약관 코드를 추가하는 방식으로 재사용 가능한지 검토. 법적 문구는 별도 |
| 벡터 검색 | 약관 문서 RAG를 쓸 경우 벡터 저장소 필요 | MySQL 8.4의 벡터 타입 지원 여부는 **미확인**. RAG가 실제로 필요한지부터 판단 |

### 3.1 Spring AI 판단 (결정 필요, 호환성 미검증)
- Spring AI가 구 기술이라는 근거는 확인하지 못했다. 다만 현재 기반(Spring Boot 4.1.2, JDK 25, Jackson 3)과 호환되는 Spring AI 버전이 있는지는 확인하지 않았다. 도입 전 호환 버전과 의존성 충돌을 별도 검증해야 한다.
- 권장 구성 가설: **구조화된 조건 필터(연령·품종·면책·보험료)가 후보를 정하고, LLM은 결과 설명과 약관 요약에만 사용**한다. LLM이 상품 선택을 직접 하지 않는 구성이면 매칭 결과의 재현성과 검증이 쉽다.
- 보험은 금융 상품 추천이므로 안내 문구, 책임 범위, 특정 상품 권유 표현 정책을 별도로 정해야 한다.
- 대안 비교(Spring AI, 공급사 SDK 직접 사용, 외부 추천 서비스)는 §6 결정 항목으로 남긴다.

## 4. 채팅과 챗봇 상담

### 현재 구조
`chat_rooms`(roomCode 유니크, purpose: SUPPORT/RESERVATION/DIRECT), `chat_participants`((room, user) 유니크, role: USER/ADMIN/VENDOR), `chat_messages`(room, sender 널 허용=SYSTEM, type: TEXT/IMAGE/SYSTEM, content 4000자, attachmentUrl, externalMessageId, readAt). `help_tickets`(requester, subject, content, status), `help_replies`.

### 부족한 점과 제안

| 구분 | 문제 | 제안(추가만) |
|---|---|---|
| 발신자 구분 | sender 널 = SYSTEM 하나뿐. 봇 발화를 구분할 수 없음 | `senderType`(USER/AGENT/BOT/SYSTEM) 컬럼 추가. 기존 행은 sender 유무로 채움 |
| 참여자 | 봇은 `Users` 행이 아님 | 봇을 가상 사용자로 둘지, 참여자 role에 BOT을 두고 user를 NULL 허용할지 결정. 기존 `user_id NOT NULL` 제약 변경은 호환 영향 검토 필요 |
| 방 상태 | 상태·담당자·마지막 메시지 시각 없음 | status(BOT/WAITING_AGENT/AGENT/CLOSED), assignedAgent, lastMessageAt |
| 핸드오프 | 봇→상담원 전환과 `HelpTicket` 연결 불가 | room↔ticket 연결, 전환 사유·시각 |
| 티켓 | 분류·우선순위·담당자·관련 주문 없음 | category, priority, assignee, relatedOrderId(NULL 허용) |
| 봇 메타 | 모델 버전·토큰·지연·평가 없음 | 봇 응답 메타 테이블 또는 메시지 컬럼. 사용자 평가(도움됨/아님) |
| 읽음 | 메시지당 `readAt` 하나 | 1:1 상담이면 유지 가능. 다자 채팅이면 참여자별 `lastReadMessageId` 방식 검토 |
| 지식 | FAQ·정책 문서 저장소 없음 | 지식 문서 테이블(제목·본문·분류·버전·활성). 벡터 검색 여부는 §3과 같이 결정 |
| 권한 | 봇이 주문 등 사용자 데이터를 조회할 경우 본인 데이터 경계 필요 | 봇 도구 호출은 로그인 사용자 권한으로만 실행. 설계 문서에서 별도 정의 |
| 대화 보관 | 대화 내용 보관·삭제 정책 없음 | 보관 기간과 개인정보 마스킹 정책 결정 |

실시간 전송은 api의 WebSocket을 사용할 수 있다. 메시지 순서와 재전송 처리는 `externalMessageId`로 부분 대응 가능하나 설계는 미정이다.

## 5. 공통 항목

- 알림(`notifications`): 템플릿·수신 설정·중복 방지가 없다. 추천·챗봇 알림 연동 전에 범위를 정한다.
- 예약·업체·지원(`Reservation`, `Vendor*`, `Support*`)도 미구현이다. 통계의 예약 지표가 이를 참조하므로 구현 범위와 순서를 함께 정한다.
- 로그·오류 보고(`SystemLog`, `ErrorReport`): 챗봇·배치 실패 기록에 활용할 수 있으나 현재 쓰는 코드는 없다.
- 모든 신규 테이블은 `BaseEntity` 규약(createdAt·updatedAt·deletedAt)을 따를지 결정한다. 통계 집계 테이블은 소프트 삭제가 맞지 않을 수 있다.

## 6. 결정이 필요한 항목

| # | 결정 | 영향 |
|---|---|---|
| 1 | 스키마 변경 절차: 수동 DDL 유지 vs 마이그레이션 도구 도입 | 모든 추가 변경의 전제. `validate` 운영과 직결 |
| 2 | 통계 지표 카탈로그와 1차 범위 | 통계 테이블 변경과 배치 설계 |
| 3 | Spring Batch 메타 테이블을 같은 DB에 둘지 | 운영 반영 방식 |
| 4 | 보험 추천 방식: 규칙 필터 + LLM 설명 vs LLM 중심 | 상품 컬럼 구조화 범위 |
| 5 | AI 기술 선택(Spring AI·직접 SDK·외부 서비스)과 Boot 4.1·JDK 25 호환 | 의존성과 구조. 별도 검증 필요 |
| 6 | 건강 정보를 추천 입력과 외부 LLM에 사용할지, 동의 방식 | 동의 기록과 개인정보 처리 |
| 7 | 챗봇 구조: 봇 방/상담원 방 분리 vs 한 방 안의 전환 | 채팅 방·참여자·메시지 변경 범위 |
| 8 | 봇의 사용자 데이터 조회 권한 경계 | 보안 설계 |
| 9 | 구현 순서(통계 / 보험 / 챗봇) | 프론트 개편 이후 일정 |

## 7. 확인하지 않은 항목

- 운영 DB의 실제 스키마와 현재 엔티티의 일치 여부, 운영 변경 절차
- 지표 계산에 필요한 원천 데이터의 상태·삭제 규칙
- Spring AI·Spring Batch의 Boot 4.1.2·JDK 25 호환 버전
- MySQL 8.4의 벡터 지원 여부
- 건강 정보 처리에 필요한 법적 동의 요건
- 인덱스 현황(엔티티 16개에만 인덱스·유니크 정의가 확인됨), 재고 차감 락과 결제 중복 방어(이 문서의 범위 밖, 별도 점검 대상)
