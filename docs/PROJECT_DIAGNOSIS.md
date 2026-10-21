# MyPetLog 실행 진단 및 완성 계획

기준일: 2026-10-21. 소스 존재와 실제 시나리오 검증 완료를 구분한다.
이 문서의 최초 진단 당시 상태와 현재 상태는 다를 수 있다. 최신 설정은 CONFIGURATION.md를 참고한다.

## 구성

| 위치 | 역할 |
|---|---|
| mypetlog_customer-main | React 19 / Vite 7 / Axios / Zustand 고객 웹 |
| mypetlog-main/mypetlog-api | Java 17 / Spring Boot 3.5.4 고객 API, 8081 |
| mypetlog-main/mypetlog-admin | Spring Boot + Thymeleaf 관리자 서버 및 화면, 8082 |
| mypetlog-main/mypetlog-common-entity | JPA 엔티티 및 QueryDSL |
| mypetlog-main/mypetlog-common-core | 인증, 응답, 파일 처리, CORS |

## 화면–API 대응표

라우터, 프론트 API 모듈과 서버 컨트롤러를 정적으로 대조했다.
요청/응답 데이터의 전체 일치와 실제 DB를 사용하는 시나리오는 아직 검증하지 않았다.

| 화면 / 기능 | 프론트 API 모듈 | 서버 경로 | 현황 및 검증 항목 |
|---|---|---|---|
| 회원가입 /signup | registerApi/signUpApi.js | POST /api/signup | 양쪽 코드 존재. 중복 이메일, 필수값, 약관 저장 확인 |
| 로그인 /login, 로그아웃 /logout | authApi/LoginApi.jsx | /api/auth/login, /me, /refresh, /logout | 양쪽 코드 존재. 쿠키, 만료, 새로고침, 로그아웃 확인 |
| 소셜 로그인 /oauth/callback | authApi/OAuthApi.jsx | /api/oauth/kakao, /google | 공급자 키 및 redirect URI 설정 필요 |
| 마이페이지 및 정보 수정 | myPageApi/MyPageApi.js, MyContentApi.jsx | /api/users, /api/boards/my, /api/boards/comments/my | 사용자 소유권과 응답 구조 확인 |
| 반려동물 등록·수정 | petApi/* | /api/user/pets, /api/pet-types, /api/pets/profile/files | 품종, CRUD, 이미지 확인 |
| 배송지 | myPageApi/UserAddressApi.js | /api/user/addresses, /{addressId}/default | CORS PATCH 허용 누락 수정. preflight 검증 필요 |
| 게시판 /community 및 상세·작성·수정 | communityApi/* | /api/boards, /api/boards/comments, /api/boards/{boardId}/likes | 검색, 페이징, 이미지, 수정 권한 확인 |
| 쇼핑 /shop 및 상품 상세 | shopApi/shopProductApi.js | /api/shop/products | 카테고리, 옵션, 가격, 재고 확인 |
| 장바구니 /shop/cart | shopApi/shopCartItemApi.js | /api/shop/cart | 수량 변경, 삭제, 품절 확인 |
| 주문 /shop/order | shopApi/shopOrderApi.js, shopOrderItemApi.js | /api/shop/orders, /api/order/items/create, /{orderId}/cancel | 미사용 payOrder의 /{orderId}/pay는 서버에 없음 |
| 결제 /toss/* | paymentApi/tossApi.jsx | /api/payment/confirm, /{orderId}/amount | 테스트 결제, 중복 승인, 실패, 취소 확인 |
| 리뷰 | shopApi/shopReviewApi.js | /api/shop/reviews, /api/review-files | 작성 자격, 이미지, 삭제 확인 |
| 쿠폰·포인트 | shopApi/shopCouponApi.js, shopPointApi.js | /api/user/coupons, /api/points | 적용 조건과 금액 확인 |
| 상품 이미지 API | shopApi/shopFileApi.js | /api/product-files/{productId} | 프론트 경로 및 삭제 imageUrl 인자 수정. 현재 화면 호출처 없음 |
| 중고거래 | 고객 라우터/API 모듈 미확인 | /api/market/products, /comments, /favorites, /transactions, /files | 서버 코드 존재. 고객 화면 구현 필요 |
| 보험·예약·통계 | 대응 고객 화면 미확인 | 이번 확인 범위에서 대응 컨트롤러 미확인 | 엔티티 존재만으로 완료 처리하지 않음. 출시 범위 결정 필요 |

## 어드민 상태

- /admin/member/list: 템플릿 존재. MemberController는 조회 데이터를 모델에 주입하지 않음.
- /admin/member/add: 반환하는 member/member-add 템플릿 없음.
- /admin/board/list: 서비스 조회 결과를 모델에 주입. 상세 board/board-view 및 작성 board/board-form 템플릿 없음.
- LayOutController의 여러 메뉴가 존재하지 않는 템플릿을 반환함.
- ShopService는 빈 클래스. 상품·주문 관리 구현 필요.
- /admin/**만 명시적으로 ADMIN 역할을 요구하고 다른 경로는 authenticated 규칙 적용.
  실제 관리 화면 매핑별 권한 점검 필요.

## 진단 및 실행 제약

- npm ci 완료. 최초 프론트 빌드 성공. JS 번들 약 680 kB로 크기 경고 발생.
- 최초 린트: 오류 0, 경고 36. 미사용 변수 및 React Hook 의존성 경고 포함.
- 백엔드: Java 17로 전체 모듈 compileJava / compileTestJava 성공.
  UTF-8 설정 후 재검증에서 한글 인코딩 오류가 사라짐. Gradle 사용 중단 예정 기능 경고는 남음.
  테스트 소스 컴파일 성공이며 테스트 실행 통과를 의미하지는 않음.
- 최초 진단 당시 config/users.properties가 없고 application.properties가 해당 파일을 필수 import했음.
  이후 Git/설정 분리 단계에서 저장소 루트 config/local.properties 외부 import로 대체함.
- 공통 DB 설정은 외부 호스트이며 API의 ddl-auto는 update임.
  개발 DB를 분리하기 전 서버 실행과 DB 의존 테스트를 진행하지 않음.
- 기존 테스트 일부는 고정 사용자/게시글 ID와 실제 DB에 의존하고 로그 출력만 수행함.
- .env 및 공통 서버 설정의 외부 서비스 설정값은 진단 문서에 복사하지 않음.

## 이번 수정

1. VITE_API_SERVER_HOST 환경변수 지원. localhost 기본값 유지.
2. .env.example 및 고객 프론트 실행 README 작성.
3. 상품 이미지 API를 서버의 /api/product-files와 일치시키고 삭제 imageUrl 쿼리 인자 추가.
4. 공통 CORS 허용 메서드에 PATCH 추가.
5. 작업용 Gradle 캐시 .gradle-user-home을 Git 제외 목록에 추가.
6. Windows 기본 문자셋에 따른 한글 소스 인코딩 진단을 해결하도록 전체 JavaCompile을 UTF-8로 고정.

## 검증 명령

프론트 폴더에서 `npm.cmd ci`, `npm.cmd run build`, `npm.cmd run lint`를 실행했다.
수정 후 재검증도 빌드 성공 및 린트 오류 0 / 경고 36으로 동일했다.

백엔드 폴더의 PowerShell에서 아래 환경으로 컴파일을 진단했다.
현재 컴퓨터의 Java 기본 실행 경로가 응답하지 않아 설치된 JDK를 직접 지정했다.
의존성 다운로드와 Gradle 데몬 연결에는 실행 환경의 네트워크 접근 권한이 필요했다.

```powershell
$env:JAVA_HOME = 'C:\Program Files\Java\jdk-17'
$env:GRADLE_USER_HOME = Join-Path $PWD '.gradle-user-home'
.\gradlew.bat compileJava compileTestJava --console=plain
```

DB 연동 준비 후에는 저장소 루트 config/local.properties.example을 local.properties로 복사하고 개발 계정을 입력한다.
기존 로컬 파일이 있으면 덮어쓰지 않는다. 공통 설정보다 외부 local.properties가 나중에 로딩된다.
개발 DB URL, ddl-auto 정책, front URL 및 외부 서비스 개발용 설정을 확인한 뒤 아래 명령으로 실행한다.
키의 실제 값은 문서나 커밋에 기록하지 않는다.
실제 실행 명령과 MYPETLOG_LOCAL_CONFIG 지정 방법은 저장소 루트 README.md를 참고한다.

```powershell
.\gradlew.bat :mypetlog-api:bootRun
# 다른 터미널에서 같은 JAVA_HOME 및 GRADLE_USER_HOME을 설정한 후:
.\gradlew.bat :mypetlog-admin:bootRun
```

## 다음 작업 및 완료 조건

### 1. 실행 환경 및 인증

- 로컬 MySQL, 개발 계정, 샘플 데이터와 설정 프로필 준비 후 API/어드민 기동.
- apiConfig.jsx는 현재 import하는 곳이 없고, 인스턴스 요청 인터셉터와 전역 응답 인터셉터가 혼재.
  인증 구현 단계에서 공통 클라이언트로 통합하고 갱신 재시도 반복 방지 및 동시 401 처리를 구현.
- 완료 조건: 가입 → 로그인 → 내 정보 → 새로고침 유지 → 만료 갱신 → 로그아웃 통과.
  잘못된 비밀번호, 갱신 실패, 다른 사용자 데이터 접근도 검증.

### 2. 반려동물·게시판·어드민

- 반려동물/게시판 CRUD, 이미지, 댓글, 좋아요 검증. 회원 조회 연결 및 누락 어드민 템플릿 구현.
- 완료 조건: 고객 저장 데이터가 재조회되고 어드민에서 조회·처리 가능.

### 3. 쇼핑 및 결제

- 관리자 상품/옵션/재고 → 고객 상품 → 장바구니 → 주문 → 테스트 결제 연결.
- 완료 조건: 정상·실패·중복 승인·취소 후 주문/재고/할인/포인트 상태 일치.

### 4. 확장 및 출시

- 중고거래·보험·예약의 1차 출시 포함 여부 결정.
- API GET /api/** 전체 공개 규칙을 개인정보 API별로 점검.
- 관리자 권한, 파일 업로드, 모바일 화면, 배포 설정 검증.
- 린트 경고는 기능별 원인 수정. 번들 분할은 핵심 기능 안정화 후 진행.
