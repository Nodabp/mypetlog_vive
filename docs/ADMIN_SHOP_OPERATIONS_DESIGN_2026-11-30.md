# 관리자 쇼핑 운영 상세 설계 (2026-11-30)

선행 문서: [미구현 큰 기능 기획](FEATURE_ROADMAP_PLAN_2026-11-30.md) §3.1.
이 문서는 설계만 담는다. 아래 '승인 필요' 항목은 사용자 확인 뒤 구현한다.

## 1. 조사 결과 (main 83fcbb1 기준)

| 항목 | 현재 상태 | 근거 |
|---|---|---|
| 관리자 앱 쇼핑 기능 | 없음. `shop/dto/*`는 사용처 없는 잔재이고 `ShopService`는 빈 클래스(4줄) | `mypetlog-admin/.../shop` |
| 관리자 앱 구조 | Thymeleaf, 폼 로그인 세션, `ROLE_ADMIN`, CSRF 사용. 도메인별로 자체 리포지토리를 둔다(보험 관리 패턴) | `AdminSecurityConfig`, `insurance/*` |
| 관리자 앱 JWT | 의도적으로 없음. 테스트가 JWT 빈이 없음을 확인한다 | `AdminSettingsConfigurationTest` |
| 배송 상태 전이 | **코드 없음.** `PACKING`, `SHIPPED`, `DELIVERED`를 설정하는 곳이 없다 | `ShopOrder.Status` 사용처 검색 |
| 재고 | 상품 단위 `stock`만 주문에 쓰인다. 옵션 `stock`은 주문 흐름에서 쓰이지 않는다 | `OrderInventory` |
| 재고 기록 | `shop_stock_history`의 reason을 결제 흐름이 사용한다(`HOLD_{주문}`, `ORDER_`, `RELEASE_`, `REFUND`). HOLD 기록은 결제 확정 검증에 쓰인다 | `OrderInventory.hold/finishHold` |
| 결제 미확정 | 이미 영속 기록이 있다. 결제 로그 상태는 `APPROVAL_PENDING`, `APPROVAL_REVIEW`, `APPROVAL_RECONCILING`, `APPROVAL_DECLINED`, `PAID`. 고객이 '결제 상태 확인'을 누르면 PG 조회 후 반영된다 | `PaymentApprovalLedger`, `TossConfirmService.reconcile` |
| 취소·환불 | 고객 취소는 CREATED·PAID만 가능하다. PAID이면 Toss 취소 호출 → 재고·쿠폰·포인트 복원 → REFUNDED | `ShopOrderItemService.cancelOrder` |
| 관리자 작업 기록 | `admin_action_logs` 엔티티는 있으나 사용처가 없다 | `AdminActionLog` |

### 기존 결함과 위험 (이번 설계에서 새로 발견)
1. **취소 중 외부 호출:** `cancelOrder`는 주문·쿠폰·상품 행을 잠근 채 DB 트랜잭션 안에서 Toss 취소를 호출한다.
   - PG 취소가 성공한 뒤 DB 커밋이 실패하면, PG는 환불됐는데 로컬은 PAID로 남는다.
   - 이를 대사할 기록이 없다. 승인 쪽에는 원장(ledger)이 있지만 취소 쪽에는 없다.
2. **취소 URL 확인 필요:** 승인·조회는 `https://api.tosspayments.com/v1/...`, 취소는 `.../v2/payments/{key}/cancel`을 쓴다.
   - 제공사 문서로 맞는 경로인지 아직 확인하지 않았다.
3. **배송 단계 없음:** 배송 단계가 없어서 결제 완료 주문이 PAID에 계속 머문다. 그래서 고객이 배송 중인 주문도 취소할 수 있는 상태다.

## 2. 구조 결정: 관리자 앱이 쇼핑 로직을 어떻게 쓸 것인가

| 안 | 내용 | 장점 | 단점 |
|---|---|---|---|
| A. 공통 모듈 추출 | 결제·재고·포인트·취소 서비스와 리포지토리를 `mypetlog-common-shop`으로 옮기고 두 앱이 함께 쓴다 | 로직이 한 곳에 있다 | 검증된 결제 코드를 대량으로 옮긴다. 관리자 앱에도 PG 비밀키가 필요하다 |
| B. API 내부 호출 | API에 `/api/admin/shop/**`를 만들고 관리자 앱이 HTTP로 호출한다 | 결제 코드를 옮기지 않는다 | 관리자 앱에 JWT나 서비스 인증이라는 **새 인증 경로**가 필요하다. 의도적으로 JWT를 뺀 설계와 충돌한다 |
| C. 단계 분리 (권장) | 1단계: 돈이 움직이지 않는 작업만 관리자 앱이 자체 리포지토리로 처리한다(보험 관리와 같은 패턴). 2단계: 결제 대사·관리자 환불은 결제 핵심을 A 방식으로 추출한 뒤 쓴다 | 1단계는 결제 코드를 건드리지 않아 위험이 작다. 2단계는 취소 결함 수정과 함께 한 번만 옮긴다 | 재고 잠금 규칙을 두 앱이 같게 지켜야 한다(§3.4에서 규칙으로 고정) |

**권장: C.**
- B는 인증 경로를 새로 만들어야 해서 위험이 더 크다.
- A를 지금 하면, 취소 결함을 고치기 전의 코드를 그대로 옮기게 된다.

## 3. 1단계 상세: 상품·재고·주문 조회·배송 상태·작업 기록

### 3.1 화면과 경로 (`mypetlog-admin`, 모두 `ROLE_ADMIN`, POST는 CSRF)

| 경로 | 기능 |
|---|---|
| `GET /admin/shop/products` | 목록. 이름 검색, 카테고리·판매 여부 필터, 재고 부족 정렬 |
| `GET/POST /admin/shop/products/new`, `/{id}/edit` | 등록·수정. 이름, 설명, 가격, 카테고리, 썸네일·이미지(기존 `FtpFileUploader`), 옵션(이름·추가금·활성) |
| `POST /admin/shop/products/{id}/active` | 판매 중지·재개. 삭제는 제공하지 않는다(주문이 상품을 참조한다) |
| `POST /admin/shop/products/{id}/stock` | 재고 조정. 증감 수량과 사유(입고·실사 보정·파손) |
| `GET /admin/shop/orders` | 목록. 상태·기간·주문번호·수령인 필터, 결제 확인 필요 표시 |
| `GET /admin/shop/orders/{id}` | 상세. 품목·옵션 스냅샷·할인·쿠폰·포인트·결제 로그(상태만, `rawPayload` 원문은 표시하지 않음)·재고 기록 |
| `POST /admin/shop/orders/{id}/status` | 배송 상태 한 단계 진행 |
| `GET /admin/shop/action-logs` | 관리자 작업 기록 조회 |

### 3.2 배송 상태 전이 규칙
- 허용하는 전이: `PAID → PACKING → SHIPPED → DELIVERED`. 한 번에 한 단계씩, 앞으로만 진행한다. 되돌리기는 1단계에서 제공하지 않는다.
- 주문 행을 `PESSIMISTIC_WRITE`로 잠근 뒤 상태를 다시 확인한다. 고객 취소와 같은 행 잠금을 쓰므로 동시 요청은 직렬화된다.
- `PAID → PACKING`은 최신 결제 로그가 `PAID`일 때만 허용한다. REVIEW 상태 주문은 막는다.
- 요청에 '기대하는 현재 상태'를 함께 보낸다. 실제 상태와 다르면 409로 응답해 화면 갱신을 요구한다. 두 관리자가 동시에 처리하는 경우를 막기 위해서다.
- **결과적인 정책:** PACKING부터는 고객이 직접 취소할 수 없다. 기존 취소 로직이 CREATED·PAID만 허용하기 때문이다. 이후 취소는 2단계의 관리자 환불로 처리한다.
  - 고객 화면에는 '배송 준비 중에는 고객센터 문의' 문구가 필요하다. 프론트 변경은 작다.

### 3.3 송장 정보: 스키마 변경 필요 (승인 필요)
- SHIPPED에 택배사·송장번호가 없으면 고객에게 쓸모가 없다. 다음 V9 마이그레이션을 제안한다. 모두 NULL을 허용하고 기존 행은 영향받지 않는다.
  - `shop_orders.courier VARCHAR(40) NULL`
  - `shop_orders.tracking_number VARCHAR(60) NULL`
  - `shop_orders.shipped_at DATETIME(6) NULL`
  - `shop_orders.delivered_at DATETIME(6) NULL`
- SHIPPED로 바꿀 때는 courier와 tracking_number를 필수로 받는다.
- 고객 주문 상세 응답에도 이 4개 필드를 추가한다. 기존 필드는 바꾸지 않고 추가만 한다.
- **대안:** 스키마를 바꾸지 않고 송장 없이 상태만 바꿀 수도 있다. 그 경우 고객 화면에는 상태만 보인다.

### 3.4 재고 조정 규칙 (결제 흐름과 충돌 방지)
- 상품 행 하나만 `findForStockUpdate` + `PESSIMISTIC_WRITE`로 잠근다. 결제 흐름의 잠금 순서(주문 → 포인트 → 상품 id 오름차순)와 교착이 생기지 않는다. 관리자 조정은 상품 하나만 잠그기 때문이다.
- 결과 재고가 0 미만이 되면 거부한다. 증감 수량은 1 ~ 100000으로 제한한다.
- 기록 방식:
  - `shop_stock_history`에 reason `ADMIN_{RESTOCK|AUDIT|DAMAGE}`, changedBy=관리자로 남긴다.
  - **`HOLD_`, `ORDER_`, `RELEASE_`, `REFUND` reason은 쓰지도 고치지도 않는다.** 결제 확정 검증이 HOLD 기록을 사용하기 때문이다.
- 판매 중지는 진행 중인 결제에 영향을 주지 않는다. 결제 확정은 활성 여부를 다시 보지 않는다(`lock(payment=false)`). 새 결제 시작만 막힌다.
- 옵션 재고는 주문 흐름이 쓰지 않으므로 화면에 표시하지 않는다. 옵션별 재고가 필요하면 별도 과제로 다룬다.
- 상품 가격 변경은 기존 주문에 영향이 없다. 주문 품목이 단가 스냅샷을 갖고, 결제 원장이 금액을 고정한다.

### 3.5 관리자 작업 기록
- 모든 변경 POST(상품 등록·수정·활성 변경, 재고 조정, 주문 상태 변경)는 같은 트랜잭션에서 `admin_action_logs`에 남긴다.
  - performedBy, actionType(CREATE/UPDATE), targetTable, targetId, description(변경 전→후 요약)
  - description에 개인정보(수령인 연락처 등)는 넣지 않는다.
- 작업 기록 저장이 실패하면 변경 전체를 롤백한다.

### 3.6 테스트와 검증
- **관리자 통합 테스트** (일회용 DB, 기존 `MYPETLOG_RUN_AUTH_TESTS` 방식):
  - 권한: 비로그인·일반 회원이면 거부
  - CSRF가 없으면 거부
  - 전이 규칙: 단계 건너뛰기, 되돌리기, 기대 상태 불일치는 409. REVIEW 결제 주문은 PACKING 거부
  - 동시성: 고객 취소와 관리자 PACKING이 동시에 오면 둘 중 하나만 성공
  - 재고: 음수 거부. 결제 HOLD 중 조정해도 결제 확정이 깨지지 않음
  - 기록: 작업 기록 저장 확인
- **API 회귀 테스트:** 쇼핑 승인·취소·포인트·쿠폰 기존 통합 테스트를 다시 실행한다. V9를 넣으면 앱 기동 검증도 함께한다.
- **브라우저 확인:** 관리자 화면에서 상품 등록 → 고객 주문·결제(테스트 모드) → 관리자 배송 처리 → 고객 주문 상세에서 송장 확인.

## 4. 2단계 개요: 결제 대사·관리자 환불 (별도 설계·승인)
- **결제 확인 필요 목록:** 다음 주문을 보여 준다.
  - CREATED 상태이면서 최신 결제 로그가 `APPROVAL_REVIEW`인 주문
  - 임대 시간이 지난 `APPROVAL_PENDING`, `APPROVAL_RECONCILING` 주문
  - 1단계에서는 조회 화면만 제공할 수 있다. 읽기 전용이라 위험이 작다.
- **PG 조회 후 반영:** 고객용 `TossConfirmService.reconcile`과 같은 경로를 쓴다. 자동 처리 없이 관리자가 버튼을 누를 때만 실행한다.
- **관리자 환불:** PAID·PACKING 주문(SHIPPED 이후는 반품 절차로 별도)을 환불한다. 다음을 먼저 해야 한다.
  1. 취소에도 승인과 같은 원장을 둔다. PG 호출 전에 `CANCEL_PENDING` 기록을 커밋하고, 잠금 밖에서 PG를 호출한 뒤, 결과를 반영한다. 실패하거나 응답이 유실되면 REVIEW로 남겨 대사한다.
  2. 취소 URL(v1/v2)을 제공사 문서로 확인한다.
  3. 결제 핵심을 `mypetlog-common-shop`으로 추출한다(§2 안 A).
- 결제 로직 변경이므로 2단계는 설계 문서를 따로 쓰고 승인을 받는다. 등급 4.

## 5. 승인 필요 항목

| # | 항목 | 권장 |
|---|---|---|
| 1 | 구조: 1단계는 관리자 앱 자체 구현, 결제 작업은 2단계에서 공통 모듈 추출(안 C) | 승인 |
| 2 | V9 송장 컬럼 4개 추가(스키마 변경)와 고객 주문 응답 필드 추가 | 승인 |
| 3 | PACKING부터 고객 직접 취소 불가(기존 로직의 결과)와 안내 문구 추가 | 승인 |
| 4 | 1단계에 '결제 확인 필요' 읽기 전용 목록 포함 | 포함 |
| 5 | 2단계(취소 원장·관리자 환불·모듈 추출)는 1단계 완료 후 별도 설계 | 승인 |

## 6. 확인하지 않은 항목
- `ShopProduct.vendor`가 NULL을 허용하는지(관리자 직접 등록 상품의 업체 처리 방식)
- 상품 이미지 저장 경로와 고객 화면 노출 방식이 관리자 `FtpFileUploader`와 API 업로드에서 같은지
- Toss 취소 API 경로(v1/v2)와 부분 취소 필요 여부
- 관리자 계정이 여러 명일 때의 세부 권한(현재는 ADMIN 하나뿐)

## 7. 작업 규모와 등급
- 1단계: 관리자 화면 약 8개, 서비스 3개, 리포지토리 4~5개, V9 마이그레이션 1개, 통합 테스트 1개 묶음. 등급 3.
  - 고객 프론트 변경(송장 표시·안내 문구)은 작아서 함께 처리할 수 있다.
- 2단계: 등급 4.
