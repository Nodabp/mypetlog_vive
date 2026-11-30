# 관리자 쇼핑 운영 상세 설계 (2026-11-30, 통합본)

선행 문서: [미구현 큰 기능 기획](FEATURE_ROADMAP_PLAN_2026-11-30.md) §3.1, §4.1.
이 문서는 설계만 담는다. §8의 승인 항목을 확인받은 뒤 구현한다.

**개정 이력**
- 초안: 두 단계(1단계 비금전 작업, 2단계 결제 작업)로 나눴다.
- 2026-11-30 사용자 결정에 따라 다음과 같이 바꿨다.
  - 결제 작업까지 한 설계로 정한다.
  - 관리자 → API 전달은 DB 명령 대기열(E안)로 한다.
  - 공통 모듈 추출(A안)은 철회한다.
  - Resilience4j·Actuator를 도입한다.

## 1. 조사 결과 (main 83fcbb1 기준)

| 항목 | 현재 상태 | 근거 |
|---|---|---|
| 관리자 앱 쇼핑 기능 | 없음. `shop/dto/*`는 사용처 없는 잔재이고 `ShopService`는 빈 클래스 | `mypetlog-admin/.../shop` |
| 관리자 앱 구조 | Thymeleaf, 폼 로그인 세션, `ROLE_ADMIN`, CSRF 사용. 도메인별로 자체 리포지토리를 둔다 | `AdminSecurityConfig`, `insurance/*` |
| 비밀값 분리 | JWT 서명키와 Toss 비밀키는 API만 갖는다. 관리자 앱은 DB·FTP 설정만 갖는다 | `docs/CONFIGURATION.md` |
| 배송 상태 전이 | **코드 없음.** `PACKING`, `SHIPPED`, `DELIVERED`를 설정하는 곳이 없다 | `ShopOrder.Status` 사용처 |
| 재고 | 상품 단위 `stock`만 주문에 쓰인다. 옵션 재고는 주문 흐름에서 쓰이지 않는다 | `OrderInventory` |
| 재고 기록 | 결제 흐름이 reason `HOLD_{주문}`, `ORDER_`, `RELEASE_`, `REFUND`를 사용한다. HOLD 기록은 결제 확정 검증에 쓰인다 | `OrderInventory.hold/finishHold` |
| 결제 승인 원장 | 있음. 상태는 `APPROVAL_PENDING`, `APPROVAL_REVIEW`, `APPROVAL_RECONCILING`, `APPROVAL_DECLINED`, `PAID`. 고객이 PG 조회 후 반영(reconcile)을 할 수 있다 | `PaymentApprovalLedger`, `TossConfirmService` |
| 취소·환불 | 고객은 CREATED·PAID만 취소할 수 있다. PAID이면 Toss 취소 후 재고·쿠폰·포인트를 복원하고 REFUNDED로 바꾼다 | `ShopOrderItemService.cancelOrder` |
| 관리자 작업 기록 | `admin_action_logs` 엔티티는 있으나 사용처가 없다 | `AdminActionLog` |

### 기존 결함 (이 설계에서 함께 고친다)
1. **취소 중 외부 호출:** `cancelOrder`는 주문·쿠폰·상품 행을 잠근 채 트랜잭션 안에서 Toss 취소를 호출한다.
   - PG 취소가 성공한 뒤 DB 커밋이 실패하면, PG는 환불됐는데 로컬은 PAID로 남는다.
   - 이를 대사할 기록도 없다.
2. **취소 URL 확인 필요:** 승인·조회는 `/v1/...`, 취소는 `/v2/payments/{key}/cancel`을 쓴다. 제공사 문서로 확인하지 않았다.
3. **배송 단계 없음:** 결제 완료 주문이 PAID에 머물러, 배송 중인 주문도 고객이 취소할 수 있다.

## 2. 구조 결정

| 안 | 내용 | 판단 |
|---|---|---|
| A. 공통 모듈 추출 | 결제 서비스를 두 앱이 함께 쓴다 | ✗ 관리자 앱에 Toss 비밀키가 필요하다 |
| B1. 관리자 앱이 JWT를 직접 발급 | 관리자 앱이 JWT 서명키를 갖는다 | ✗ 관리자 앱이 뚫리면 모든 회원 토큰을 위조할 수 있다 |
| B2. 관리자 계정의 실제 API 토큰 중계 | 관리자 로그인 때 API에도 로그인해 토큰을 받는다 | △ 비밀번호를 한 번 더 전달하고, 토큰 갱신과 관리자용 API가 필요하다 |
| B3. 서버 간 공유 키 | 두 서버가 공유 키로 서로를 인증한다 | ✗ 새 비밀키가 생기고, 관리자 신원을 헤더만 믿게 된다 |
| **E. DB 명령 대기열 (확정)** | 관리자 앱은 DB에 명령만 기록한다. API 처리기가 명령을 가져가 PG를 호출하고 결과를 기록한다 | ✓ 새 인증 경로나 비밀키가 없다. 취소 원장과 같은 장치로 결함 1도 고친다 |

**관리자 앱이 직접 처리하는 것** (돈이 움직이지 않는 작업)
- 상품, 재고, 주문 조회, 배송 상태, 작업 기록

**API 처리기가 처리하는 것** (관리자 앱은 명령만 기록)
- PG 조회 후 반영, 환불, 통계 수동 실행

## 3. 데이터 변경 (Flyway V9, 승인 필요)

모두 새 테이블이거나 NULL을 허용하는 새 컬럼이다. 기존 컬럼은 바꾸지 않는다.

### 3.1 `shop_orders` 송장 컬럼
- `courier VARCHAR(40) NULL`
- `tracking_number VARCHAR(60) NULL`
- `shipped_at DATETIME(6) NULL`
- `delivered_at DATETIME(6) NULL`

### 3.2 `shop_payment_cancellations` (취소 원장)

| 컬럼 | 설명 |
|---|---|
| id, order_id | **order_id 유니크.** 전액 취소만 다루므로 주문당 한 건이다. 이 제약으로 이중 환불을 막는다 |
| requester_type, requested_by | CUSTOMER 또는 ADMIN, 요청한 사용자 |
| reason | 취소 사유 |
| amount | 원장 생성 시점의 결제 금액(고정) |
| status | `REQUESTED → PROCESSING → SUCCEEDED / FAILED / REVIEW` |
| claim_token, lease_until | 처리자 선점. 승인 원장과 같은 방식이다 |
| idempotency_key | PG 취소 요청에 그대로 쓴다 |
| attempts, pg_status, pg_summary | 시도 횟수, PG 응답 요약(원문은 저장하지 않는다) |
| created_at, updated_at | |

FAILED는 PG가 명확히 거절한 경우다. 이때 원장 행을 지우지 않고 새 요청으로 다시 쓸 수 있게 상태를 되돌리는 규칙을 둔다(관리자만 가능).

### 3.3 `admin_commands` (관리자 → API 명령 대기열)

| 컬럼 | 설명 |
|---|---|
| id | |
| type | `ORDER_REFUND`, `PAYMENT_RECONCILE`, `CANCELLATION_RECONCILE`, `STATS_RUN`(통계 단계에서 사용) |
| target_id | 대상(주문 ID 등) |
| payload | JSON, 2000자 이하. 사유, 통계 기간 등 |
| requested_by | 관리자 사용자 |
| request_key | 화면에서 만든 값. **(type, target_id, request_key) 유니크**로 두 번 클릭해도 한 번만 처리한다 |
| status | `QUEUED → RUNNING → DONE / FAILED` |
| claim_token, lease_until, attempts | 처리자 선점과 재시도 |
| result_code, result_message | 처리 결과 |
| created_at, updated_at, finished_at | |
| 인덱스 | (status, created_at) |

## 4. 취소 흐름 재설계 (API, 고객·관리자 공통)

### 4.1 원칙
- **PG 호출은 DB 잠금과 트랜잭션 밖에서 한다.**
- PG 호출 전에 원장을 먼저 커밋한다. 응답이 유실되거나 서버가 죽어도 대사할 근거가 남는다.
- **PG가 성공한 뒤 실패할 수 있는 검증은 모두 호출 전 단계로 옮긴다.**
  - 호출 후 단계는 실패하지 않는 반영만 한다.
  - 그래도 반영이 실패하면 원장이 PROCESSING으로 남는다. 처리기가 임대 만료 뒤 다시 반영하는데, 반영은 멱등이다.

### 4.2 단계

| 단계 | 트랜잭션 | 내용 |
|---|---|---|
| T1 준비 | 짧은 쓰기 트랜잭션 | 1. 주문 잠금 → 쿠폰 잠금 순으로 잠근다(기존 순서 유지).<br>2. 상태를 검사한다. 고객은 CREATED·PAID, 관리자는 CREATED·PAID·PACKING만 허용한다.<br>3. `requireCancellationAllowed`(승인 원장이 정리된 상태인지)를 확인한다.<br>4. 활성 취소 원장이 없는지 확인한다.<br>5. 포인트 회수 가능 여부를 검사한다(현재 `refundOrderPoints`의 검증을 앞당김).<br>6. 원장을 `PROCESSING`, claim, lease로 만들고 커밋한다.<br>CREATED이면 PG 호출 없이 이 트랜잭션에서 바로 로컬 취소를 끝낸다(현재 동작 유지). |
| T2 PG 호출 | 트랜잭션 없음 | Toss 취소에 `Idempotency-Key = idempotency_key`를 보낸다.<br>Resilience4j: 시간 제한과 서킷 브레이커를 쓴다. **취소 POST는 자동 재시도하지 않는다.** |
| T3 반영 | 쓰기 트랜잭션 | **성공:** 주문 → 쿠폰 → 포인트 → 상품(id 오름차순) 순으로 잠근다. claim을 확인한 뒤 재고 복원(`REFUND` 기록), 쿠폰 복원, 포인트 회수, 결제 로그 REFUNDED, 주문 REFUNDED, 원장 SUCCEEDED로 바꾼다.<br>**명확한 거절**(4xx이고 PG 상태가 취소되지 않음): 원장 FAILED, 주문은 그대로 둔다.<br>**시간 초과·5xx·알 수 없음:** 원장 REVIEW로 바꾼다. |
| 대사 | 처리기 또는 관리자 명령 | REVIEW 원장이나 임대가 끝난 PROCESSING 원장을 대상으로 한다. PG 결제 조회(GET)로 취소 여부를 확인한 뒤 T3 성공 또는 FAILED로 반영한다. 조회는 Resilience4j 재시도를 허용한다. |

### 4.3 고객 취소
- 고객 API는 요청 안에서 T1 → T2 → T3를 동기로 실행한다. 응답 형식은 기존 그대로 둔다.
- REVIEW가 되면 '취소 확인 중' 상태로 응답한다.
- **PACKING부터는 고객이 직접 취소할 수 없다.** 고객 화면에 '배송 준비 중에는 고객센터 문의' 안내를 표시한다.

### 4.4 Toss 호출 보호 (Resilience4j)

| 호출 | 시간 제한 | 서킷 브레이커 | 재시도 |
|---|---|---|---|
| 승인 confirm | 기존 연결 시간 제한 유지 | 적용 | 없음 (기존 원장이 처리) |
| 결제 조회 lookup | 적용 | 적용 | 최대 2회, 지수 대기 |
| 취소 cancel | 적용 | 적용 | 없음 |

서킷이 열리면 새 승인·취소를 시작하지 않고 '잠시 후 다시 시도' 오류를 돌려준다. 이미 만든 원장은 대사로 정리한다.

## 5. 관리자 명령 처리기 (API)

- **명령 가져오기:** `@Scheduled`로 2초마다 실행한다.
  - `SELECT ... WHERE status='QUEUED' OR (status='RUNNING' AND lease_until < now) ORDER BY id LIMIT 10 FOR UPDATE SKIP LOCKED`로 가져온다.
  - MySQL 8의 SKIP LOCKED를 써서, API 서버가 여러 대여도 한 명령은 한 서버만 처리한다.
  - claim과 lease를 기록한 뒤 커밋한다.
- **명령 실행:** 실행은 명령마다 별도 트랜잭션으로 한다.
  - `ORDER_REFUND`: §4의 T1~T3, requester_type은 ADMIN
  - `PAYMENT_RECONCILE`: 기존 `TossConfirmService.reconcile`
  - `CANCELLATION_RECONCILE`: §4.2의 대사
  - `STATS_RUN`: 통계 단계에서 Batch Job을 실행
- **실패 처리:**
  - 업무 오류(상태 불일치 등)는 FAILED와 결과 코드로 기록하고 재시도하지 않는다.
  - 일시 오류는 attempts를 늘리고 lease가 끝난 뒤 다시 처리한다. 최대 5회이고, 넘으면 FAILED다.
- **작업 기록:** 관리자 앱이 명령을 만들 때 `admin_action_logs`를 같은 트랜잭션에 남긴다. 처리 결과는 명령 행에 남는다.

## 6. 관리자 화면 (`mypetlog-admin`, `ROLE_ADMIN`, POST는 CSRF)

| 경로 | 기능 | 처리 위치 |
|---|---|---|
| `GET /admin/shop/products` | 목록. 이름 검색, 카테고리·판매 여부 필터, 재고 부족 정렬 | 관리자 앱 |
| `GET/POST /admin/shop/products/new`, `/{id}/edit` | 등록·수정. 이름, 설명, 가격, 카테고리, 이미지(기존 `FtpFileUploader`), 옵션(이름·추가금·활성) | 관리자 앱 |
| `POST /admin/shop/products/{id}/active` | 판매 중지·재개. 삭제는 없다 | 관리자 앱 |
| `POST /admin/shop/products/{id}/stock` | 재고 조정(§6.2) | 관리자 앱 |
| `GET /admin/shop/orders` | 목록. 상태·기간·주문번호·수령인 필터, 결제 확인 필요·취소 진행 표시 | 관리자 앱 |
| `GET /admin/shop/orders/{id}` | 상세. 품목, 옵션 스냅샷, 할인·쿠폰·포인트, 결제 로그(상태만), 취소 원장, 관련 명령, 재고 기록 | 관리자 앱 |
| `POST /admin/shop/orders/{id}/status` | 배송 상태 한 단계 진행(§6.1) | 관리자 앱 |
| `POST /admin/shop/orders/{id}/refund` | 환불 요청 → `ORDER_REFUND` 명령 | API 처리기 |
| `POST /admin/shop/orders/{id}/reconcile` | PG 조회 후 반영 → `PAYMENT_RECONCILE` 또는 `CANCELLATION_RECONCILE` 명령 | API 처리기 |
| `GET /admin/shop/payment-issues` | 결제 확인 필요 목록 (§6.3) | 관리자 앱(읽기) |
| `GET /admin/commands` | 명령 목록과 결과. 화면은 5초마다 상태를 새로 고친다 | 관리자 앱(읽기) |
| `GET /admin/action-logs` | 작업 기록 | 관리자 앱(읽기) |

### 6.1 배송 상태 전이
- 허용하는 전이: `PAID → PACKING → SHIPPED → DELIVERED`. 한 번에 한 단계씩, 앞으로만 진행한다.
- 주문 행을 `PESSIMISTIC_WRITE`로 잠그고 다시 확인한다. 고객 취소 T1과 같은 행 잠금이라 동시 요청은 직렬화된다.
- 요청에 '기대하는 현재 상태'를 함께 받는다. 다르면 409로 응답한다.
- 활성 취소 원장(PROCESSING/REVIEW)이 있으면 진행을 막는다.
- `PAID → PACKING`은 최신 결제 로그가 `PAID`일 때만 허용한다.
- `→ SHIPPED`는 택배사·송장번호가 필수이고 `shipped_at`을 기록한다. `→ DELIVERED`는 `delivered_at`을 기록한다.
- 고객 주문 상세 응답에 송장 4개 필드를 추가한다. 기존 필드는 그대로 두고 추가만 한다.

### 6.2 재고 조정
- 상품 행 하나만 `PESSIMISTIC_WRITE`로 잠근다. 결제 흐름의 잠금 순서와 교착이 생기지 않는다.
- 결과 재고가 0 미만이면 거부한다. 증감 수량은 1~100000으로 제한한다.
- `shop_stock_history`에 reason `ADMIN_{RESTOCK|AUDIT|DAMAGE}`, changedBy=관리자로 기록한다.
- **결제용 reason(`HOLD_`, `ORDER_`, `RELEASE_`, `REFUND`)은 쓰거나 고치지 않는다.**
- 판매 중지는 진행 중인 결제 확정에 영향을 주지 않는다. 새 결제 시작만 막힌다.
- 옵션 재고는 표시하지 않는다(주문 흐름에서 쓰지 않음).

### 6.3 결제 확인 필요 목록
- CREATED 주문 중 최신 승인 원장이 `APPROVAL_REVIEW`이거나, 임대가 끝난 `APPROVAL_PENDING`·`APPROVAL_RECONCILING`인 주문
- 취소 원장이 `REVIEW`이거나, 임대가 끝난 `PROCESSING`인 주문
- 각 행에서 '조회 후 반영' 명령을 만들 수 있다. 자동 처리는 하지 않는다.

### 6.4 관리자 작업 기록
- 관리자 앱의 모든 변경 POST는 같은 트랜잭션에서 `admin_action_logs`에 남긴다.
- 개인정보(수령인 연락처 등)는 description에 넣지 않는다.
- 기록 저장이 실패하면 변경 전체를 롤백한다.

## 7. 운영 지표 (Actuator + Micrometer, API)

- **노출:**
  - `health`만 공개한다.
  - `metrics`, `prometheus`는 별도 관리 포트에서 루프백에만 연다.
  - 나머지 엔드포인트는 끈다.
- **사용자 지표:**
  - `mypetlog.admin.commands`: 상태별 건수, 가장 오래 대기한 명령의 나이
  - `mypetlog.payment.cancellations`: 상태별 건수
  - `mypetlog.toss.calls`: 호출 종류·결과별 횟수와 지연. Resilience4j 지표도 함께 노출한다
  - `mypetlog.chat.stomp.sessions`: STOMP 접속 수
  - Spring Batch 기본 지표(통계 단계)

## 8. 승인 항목 (2026-11-30 권장안대로 모두 승인)

| # | 항목 | 권장 |
|---|---|---|
| 1 | V9 스키마: 송장 컬럼 4개, `shop_payment_cancellations`, `admin_commands` | 승인 |
| 2 | 고객 취소 로직 재설계(§4). 결제 로직 변경이며 응답 형식은 유지 | 승인 |
| 3 | 고객 직접 취소는 CREATED·PAID까지. PACKING부터는 관리자 환불만 가능 | 승인 |
| 4 | 관리자 환불 허용 상태 CREATED·PAID·PACKING. SHIPPED 이후는 반품 절차로 별도 과제 | 승인 |
| 5 | Resilience4j를 쇼핑으로 확대. 취소 POST는 재시도 없음 | 승인 |
| 6 | Actuator 도입과 노출 범위(§7) | 승인 |
| 7 | 고객 주문 응답에 송장 필드 추가, 안내 문구 추가(프론트 소폭) | 승인 |

## 9. 구현 순서 (단계마다 별도 커밋과 검증)

| 단계 | 내용 | 등급 | 검증 |
|---|---|---|---|
| S1 | V9, 취소 원장, 고객 취소 재설계, Resilience4j, 취소 URL 확인 | 4 | 아래 1. 다음으로 기존 쇼핑 승인·취소·포인트·쿠폰 통합 테스트 전체와 앱 기동 |
| S2 | 관리자 상품·재고·주문·배송·작업 기록, 고객 송장 표시와 안내 | 3 | 아래 2. 다음으로 관리자 화면 브라우저 확인 |
| S3 | 명령 처리기, 관리자 환불·대사, 결제 확인 필요 목록 | 3 | 아래 3 |
| S4 | Actuator와 지표 | 2 | 엔드포인트 노출 범위 테스트(공개 health 외 차단) |

1. **S1 테스트**
   - PG 성공 후 T3 실패를 흉내 내면 원장이 PROCESSING으로 남고 재반영된다.
   - 시간 초과 → REVIEW → 조회 대사로 정리된다.
   - 동시 이중 취소 요청이 오면 order_id 유니크로 한 건만 처리된다.
   - 포인트 부족 주문은 PG 호출 전에 거부된다.
   - 서킷이 열리면 새 취소를 시작하지 않는다.
2. **S2 테스트** (관리자 통합 테스트)
   - 권한·CSRF 검사
   - 전이 규칙: 건너뛰기, 되돌리기, 기대 상태 불일치는 409. 활성 취소 중에는 진행 차단
   - 고객 취소와 PACKING이 동시에 오면 한쪽만 성공
   - 재고 음수 거부. 결제 HOLD 중에 조정해도 결제 확정이 깨지지 않음
3. **S3 테스트**
   - 두 처리기가 동시에 실행돼도 한 명령은 한 번만 처리된다(SKIP LOCKED).
   - 같은 request_key의 중복 명령은 한 건만 생긴다.
   - 일시 오류는 재시도하고 5회를 넘으면 FAILED가 된다.
   - 관리자 환불 → PG(테스트 서버) → REFUNDED까지 끝까지 확인한다.
   - 관리자 브라우저 확인

PG 실제 호출 검증은 기존과 같이 로컬 가짜 Toss 서버(`PaymentConfirmationGateway` 테스트 하위 클래스 방식)로 한다. 실제 테스트 키 호출은 사용자 확인 후에만 한다.

## 9.1 S1 구현 기록 (2026-11-30)

- **Toss 문서 확인** (docs.tosspayments.com/reference 결제 취소, 에러 코드):
  - 취소는 `POST /v1/payments/{paymentKey}/cancel`이다. 기존 코드의 `/v2`는 잘못된 경로였고 `/v1`로 고쳤다.
  - `cancelAmount`를 빼면 전액 취소다.
  - 모든 POST가 `Idempotency-Key`를 지원한다. 유효 기간은 15일이고, 같은 키로 다시 보내면 첫 응답을 돌려준다.
  - 이미 취소된 결제는 `400 ALREADY_CANCELED_PAYMENT`를 돌려준다.
- **설계와 달라진 점**
  - 취소 원장에 `payment_key` 컬럼을 추가했다. 대사 때 승인 기록을 다시 해석하지 않기 위해서다.
  - PG가 4xx로 거절하면 조회(GET)로 실제 상태를 확인한다.
    - 조회 결과가 `CANCELED`이면 성공으로 반영한다. 이미 취소된 결제가 여기에 해당한다.
    - 조회 결과가 `DONE`일 때만 FAILED로 둔다.
    - 409와 429는 결과를 알 수 없는 응답으로 보고 REVIEW로 둔다.
  - T3 반영이 실패하면 별도 트랜잭션에서 REVIEW로 표시한다. 표시조차 실패하면 PROCESSING으로 남고, 임대가 끝난 뒤 대사 대상이 된다.
  - 서킷 브레이커 허가를 T1보다 먼저 받는다. 서킷이 열려 있으면 결제 완료 주문은 원장을 만들기 전에 거부하고, 결제 전 주문 취소는 그대로 허용한다.
  - 결제 시각 기준은 승인 원장과 같은 `paymentClock`이다.
- **새 오류 코드:** `REFUND_PROCESSING`, `CANCELLATION_REVIEW_REQUIRED`, `REFUND_FAILED`(모두 409), `PAYMENT_PROVIDER_UNAVAILABLE`(503)
- **FAILED 이후:** 고객이 다시 요청하면 `REFUND_FAILED`를 받는다. 되돌리기는 S3의 관리자 명령에서 만든다.
- **미반영:** `admin_commands` 테이블은 V9에 만들었지만 엔티티와 처리기는 S3에서 만든다.

## 9.2 S2 구현 기록 (2026-11-30)

- **관리자 화면:** `/admin/shop/products`(목록·등록·수정·판매 중지/재개·재고 조정), `/admin/shop/orders`(목록·상세·배송 단계 진행), `/admin/action-logs`
- **고객 응답:** `ShopOrderDTO`에 `courier`, `trackingNumber`, `shippedAt`, `deliveredAt`를 추가했다. 고객 화면 표시와 안내는 별도 작업 브랜치에서 진행한다.
- **설계와 달라진 점·보류**
  - 상품 이미지 등록은 이번 단계에서 하지 않았다. §10의 이미지 경로 확인이 끝난 뒤 후속으로 한다.
  - 상품 등록 시 판매 업체(`vendor_id` NOT NULL)를 승인된 SHOP 업체에서 고른다.
  - 결제 확인 필요 목록(§6.3)과 관리자 환불·대사 버튼은 S3에서 만든다.
  - 상태 진행의 409·400은 공통 오류 화면(`shop/shop-error`)으로 보여 준다.
- **검증:** 관리자 통합 테스트 7건을 추가했다. 검사 항목은 권한·CSRF, 단계 건너뛰기·되돌리기·기대 상태 불일치, 활성 취소·미정산 결제 차단, 동시 진행 1회 반영, 재고 음수 거부, 결제 재고 기록 보존이다.

## 9.3 S3 구현 기록 (2026-11-30)

- **API 처리기:** `AdminCommandProcessor`(`@Scheduled` 2초, `mypetlog.admin-commands.enabled=false`로 끌 수 있음)와 `AdminCommandLedger`(짧은 트랜잭션: claim·완료·실패·재시도). 명령 가져오기는 `FOR UPDATE SKIP LOCKED`, 한 번에 10건이다.
  - 명령 실행은 트랜잭션 밖이다. claim 토큰이 맞을 때만 결과를 기록한다.
  - `ORDER_REFUND` → `ShopOrderCancellationService.cancel(ADMIN)`. 취소 원장이 이미 REVIEW·PROCESSING이면 재시도에서 두 번째 취소를 시작하지 않고 `reconcile`로 조회 대사한다.
  - `PAYMENT_RECONCILE` → `TossConfirmService.reconcile`, `CANCELLATION_RECONCILE` → `ShopOrderCancellationService.reconcile`. `STATS_RUN`은 통계 단계에서 만든다.
- **실패 분류:**
  - 일시 오류: `CANCELLATION_REVIEW_REQUIRED`, `PAYMENT_REVIEW_REQUIRED`, `PAYMENT_PROVIDER_UNAVAILABLE`, `REFUND_PROCESSING`, `PAYMENT_PROCESSING`, 그 밖의 예기치 않은 예외. 시도 횟수 × 10초 뒤에 다시 처리하고 5회째에 실패하면 FAILED(`RETRY_EXHAUSTED`)다.
  - 업무 오류(상태 불일치, `REFUND_FAILED` 등): 즉시 FAILED와 오류 코드를 기록하고 재시도하지 않는다.
- **설계와 달라진 점:** 재시도 대기는 상태를 `RUNNING`으로 두지 않고 `QUEUED` + `lease_until`(다음 시도 가능 시각)로 표현한다. 처리 도중 서버가 죽어 임대가 끝난 `RUNNING` 행은 설계대로 다시 가져가며, 이미 5회를 썼으면 실행하지 않고 FAILED(`ATTEMPTS_EXHAUSTED`)로 닫는다.
- **FAILED 취소 원장 되돌리기(§3.2):** `PaymentCancellationLedger.prepare`가 관리자 요청에 한해 FAILED 행을 재사용한다. 새 `idempotency_key`(Toss가 같은 키에는 첫 응답을 돌려주므로), claim·임대·사유·요청자를 새로 쓰고 `attempts`를 늘린다. 고객 요청은 여전히 `REFUND_FAILED`다.
- **관리자 앱:** `ShopCommandAdminService.request`가 명령과 `admin_action_logs`를 같은 트랜잭션에 저장한다. 요청 번호는 주문 상세를 그릴 때마다 만든 UUID이며, 같은 `(type, order, requestKey)` 재전송은 기존 명령을 돌려준다(동시 제출은 유니크 제약이 막는다). 같은 종류의 대기·진행 명령이 있으면 409다. 환불은 CREATED·PAID·PACKING이고 취소 기록이 없거나 FAILED일 때만 받는다. 조회 후 반영은 승인 확인 필요 주문 또는 REVIEW·PROCESSING 취소 원장에만 만든다.
- **화면:** 주문 상세의 '환불·결제 확인'과 관련 명령 표, `/admin/shop/payment-issues`(§6.3), `/admin/commands`(5초 새로고침), 메뉴 링크. 승인 임대 만료는 결제 로그 `raw_payload`의 `e`(만료 시각)로 판단한다.
- **검증 (새로 만든 전용 MySQL 8.4.13, 포트 13306, Flyway V9 스키마. 개발 DB는 쓰지 않음):**
  - API: `LocalShopApprovalIntegrationTest` 43건(S3 신규 8건 포함), `LocalShopCancellationIntegrationTest` 7건, `ShopApprovalReplayTest` 10건, `ShopCancellationStateTest` 7건, `PaymentGatewayHttpContractTest` 모두 통과.
  - S3 신규 항목: 처리기 두 개 동시 실행 시 1회 처리(SKIP LOCKED), 같은 request_key 중복 1건, 일시 오류 재시도(대기 시간 확인) 후 5회째 FAILED, 일시 오류 후 성공 시 REFUNDED, 업무 오류는 재시도 없이 FAILED, 시도 소진된 만료 RUNNING은 FAILED, 관리자 환불 → 가짜 Toss → REFUNDED, 거절(FAILED) 원장은 관리자 환불로만 재사용(고객은 `REFUND_FAILED`).
  - 관리자: `LocalAdminShopIntegrationTest` 10건(S3 신규 3건: CSRF·요청 번호 중복·사유 검사·409 거절·결제 확인 목록·조회 후 반영 명령) 통과.
  - **하지 않은 검증:** 관리자 화면 브라우저 확인, 원격 CI, 실제 Toss 호출, 개발 DB에 V9 적용, 관리자 앱 전체 테스트 묶음 재실행(위 지정 클래스만 실행).

## 10. 확인하지 않은 항목
- ~~Toss 취소 API 경로와 Idempotency-Key 지원~~: §9.1에서 확인했다.
- `ShopProduct.vendor`의 NULL 허용 여부(관리자 직접 등록 상품의 업체 처리)
- 관리자 `FtpFileUploader`와 API 업로드의 상품 이미지 경로·노출 방식이 같은지
- Resilience4j 2.4.0과 Spring Boot 4.1.2의 쇼핑 모듈 결합 방식. AI 모듈은 core 모듈만 쓴다
- 관리자 계정이 여러 명일 때의 세부 권한(현재는 ADMIN 하나)
