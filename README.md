# MyPetLog

반려동물 보호자를 위한 커뮤니티·쇼핑·중고거래·보험 보장 가이드 서비스입니다.
교육 과정의 미완성 팀 프로젝트를 기반으로 고객 화면, API, 관리자 운영과 실패 복구를 보완한 **개인 리메이크 프로젝트**입니다.

![MyPetLog 고객 홈](docs/portfolio/assets/home.png)

## 프로젝트 개요와 기여

- **리메이크 투입:** 실작업 약 2주, 하루 약 3시간. 단순 환산 약 42시간으로, 로그로 측정한 수치는 아닙니다. 작업의 대부분을 검증에 사용했습니다.
- **작업 범위:** 고객 화면·API 연동, 인증·소유권 경계, 주문·환불 상태와 복구, 마켓 채팅, 보험 추천 설명, 관리자 운영, 로컬 실행 재현.
- **기반:** 원본 백엔드·관리자 `Nodabp/mypetlog`, 고객 프론트 `Nodabp/mypetlog_customer`. 두 원본 저장소는 현재 비공개입니다.
- **기여 구분:** 기존 팀의 코드와 자산을 활용했습니다. 전체 기능의 최초 구현을 개인 성과로 주장하지 않으며, 원본 README에 없는 개인별 역할 분담은 추정하지 않았습니다.
- **마감:** 2026-12-03 회원 관리와 MyBatis 통계를 끝으로 개발 범위를 확정했습니다.

[포트폴리오 PDF](docs/portfolio/MyPetLog-Portfolio.pdf) · [HTML 원본](docs/portfolio/MyPetLog-Portfolio.html) · [마감 범위](docs/FEATURE_ROADMAP_PLAN_2026-11-30.md)

## 주요 기능

| 영역 | 구현 범위 |
|---|---|
| 회원·반려동물 | 가입·로그인, 내 정보·배송지, 반려동물 관리 |
| 커뮤니티 | 게시글·댓글·좋아요·사진 |
| 쇼핑 | 상품·장바구니·주문·결제, 쿠폰·포인트·리뷰 |
| 중고거래 | 상품·찜·댓글·거래, 참여자 간 1:1 채팅 |
| 보험 가이드 | 규칙 기반 후보·점수, LLM 설명과 대체 문구, 후기·가입 내역 |
| 관리자 | 게시판·보험, 상품·재고·주문·배송·환불·결제 확인, 회원 상태·기간별 통계 |

## 구조와 기술

```text
React 고객 화면 ── REST / STOMP ── Spring Boot API
                                      │
Thymeleaf 관리자 ── DB 명령 대기열 ────┤
                                      ├─ MySQL / 파일 저장소
                                      ├─ 외부 PG
                                      └─ 설명 생성 인터페이스 / Spring AI
```

| 구성 | 역할·기술 |
|---|---|
| 고객 프론트 | React 19, Vite, React Router, Zustand, TanStack Query, Tailwind CSS |
| API·관리자 | Java 25, Spring Boot 4, Spring Security, Thymeleaf |
| 데이터 | MySQL 8.4, JPA, QueryDSL, MyBatis, Flyway |
| 실시간·AI | WebSocket/STOMP, Spring AI, Resilience4j, Caffeine |
| 공통 모듈 | `common-entity`, `common-core`, `common-ai` |

정확한 버전은 [도구 설정](config/toolchain.json), [백엔드 버전](mypetlog-main/gradle.properties), [프론트 의존성](mypetlog_customer-main/package.json)에서 관리합니다.

## 핵심 문제 해결

### 외부 결제와 DB 반영 사이의 실패 복구

외부 PG 처리와 로컬 DB 커밋은 하나의 트랜잭션으로 묶이지 않습니다. 취소를 준비·외부 호출·최종 반영으로 나누고, 취소 원장에 진행 상태를 기록했습니다. 성공 여부가 불명확하면 조회 대사로 확인하며, 관리자 요청은 DB 명령 대기열을 통해 API가 처리합니다.

요청 키·행 잠금·claim/lease로 중복과 동시 처리를 통제하고, 일시 오류와 업무 오류를 나눠 재시도합니다. 전체 시스템의 exactly-once를 보장하는 구조로 표현하지 않습니다.

[설계·검증 기록](docs/ADMIN_SHOP_OPERATIONS_DESIGN_2026-11-30.md) · [명령 처리기](mypetlog-main/mypetlog-api/src/main/java/com/mypetlog/mypetlogapi/shop/service/AdminCommandProcessor.java)

### 채팅 저장과 실시간 알림 분리

메시지 저장·조회·읽음은 REST가 담당하고, STOMP는 DB 커밋 이후 변경을 알립니다. 재전송은 같은 `clientMessageId`를 사용하고, 재연결 후 구독을 복원한 다음 REST로 누락 메시지를 보충합니다. 채팅방 참여자만 구독할 수 있도록 검사합니다.

인메모리 브로커와 단일 서버 전제이며, 연결 중단 구간의 이벤트 자체는 재전송되지 않습니다.

[실시간 계약](docs/MARKET_CHAT_REALTIME_2026-11-30.md) · [REST·폴링 단계 브라우저 검증](docs/MARKET_CHAT_UI_VERIFICATION_2026-11-30.md)

### 규칙 기반 추천과 LLM 설명의 역할 분리

보험 후보와 점수는 규칙 엔진이 결정하고 LLM은 결과 설명만 작성합니다. 외부 호출 전에 조회 트랜잭션을 끝내고, 출력 형식·금지 표현·근거 밖 숫자를 검사합니다. 모델 실패·시간 초과·검증 실패에는 고정 문구를 제공합니다. 성공 결과만 입력·규칙·모델 버전 기준으로 캐시합니다.

기록된 실호출 평가는 5개 사례 1회 실행에서 5개 통과입니다. 일반적인 정확도나 응답시간 SLA를 의미하지 않습니다.

[구현·평가·한계](docs/INSURANCE_STAGE2_LLM_2026-11-28.md)

## 화면

| 펫샵 | 동네마켓 |
|---|---|
| ![펫샵](docs/portfolio/assets/shop.png) | ![동네마켓](docs/portfolio/assets/market.png) |

촬영일은 2026-12-03이며 가상 시드 데이터입니다. 촬영 실행본 `20261128-213613-204`는 마감 소스보다 이전 버전입니다. 화면은 고객 기본 기능의 예시이며 최신 채팅·관리자 기능 전체의 정상 동작 증거는 아닙니다.

## 검증과 알려진 한계

- 순수 로직, HTTP 계약, 전용 DB 통합, 브라우저 시나리오를 구분해 검증 기록을 남겼습니다.
- 쇼핑의 PG 장애·취소·대사는 가짜 Toss 서버 기반 기록입니다. 실제 결제·환불 완료 실적으로 소개하지 않습니다.
- 채팅 UI의 기존 브라우저 기록은 REST·폴링 단계이고 STOMP 서버 계약과 구분합니다.
- 공개 자료 정리 중 애플리케이션 전체 회귀 테스트는 재실행하지 않았습니다. 개별 문서의 날짜와 범위를 확인하세요.
- 운영 배포·실사용자 실적·다중 서버 채팅·클라우드 저장소 공급자 검증은 완료 범위에 포함하지 않습니다.
- 관리자 마켓 운영, 상담·예약·알림, Batch/Quartz 통계 배치, Actuator/Micrometer는 마감 범위에서 제외했습니다. 통계는 MyBatis 원천 조회 방식입니다.

[검증 도구와 명령](scripts/verification/README.md) · [통합 검증 기록](docs/INTEGRATION_VERIFICATION.md) · [저장소 설계](docs/STORAGE_ARCHITECTURE.md)

## 로컬 실행 안내

Windows PowerShell 7을 기준으로 합니다. 로컬 설정과 전용 DB 준비가 필요하며 공개 저장소만으로 외부 OAuth·PG·LLM 인증정보가 제공되지는 않습니다. 상세 절차는 아래와 연결 문서를 참고하세요.

## 로컬 설정

실행기와 개발 작업의 충돌 방지는 [고정 실행본 운영](docs/LOCAL_RUNTIME_ISOLATION.md)을 따릅니다. 새 코드 반영과 평소 실행을 분리합니다.

공급자 선택을 보류한 로컬·클라우드 저장소 경계와 구현 순서는 [개발 및 운영 저장소 설계](docs/STORAGE_ARCHITECTURE.md)를 따릅니다. NAS는 신규 구조의 필수 구성에서 제외합니다.

외부 DB/NAS 없이 개발하려면 바탕화면 **MyPetLog 실행기 → 전체 시작**을 사용합니다.
전용 MySQL·로컬 파일 저장·이미지 HTTP와 API·어드민·고객 화면을 함께 실행합니다.
최초 준비, 영구 데이터 위치, 백업/복원과 서버 이전 조건은 [로컬 실행 안내](docs/LOCAL_DEVELOPMENT.md)를 참고하세요.
실행기와 직접 `bootRun`은 동일한 로컬 전용 설정을 기본으로 사용합니다.

프로젝트 도구 버전은 `config/toolchain.json`에 고정돼 있습니다. Windows x64에서는
`./scripts/verification/InstallToolchain.ps1`로 SHA256 검증된 Node 26.13.1·npm 12.2.2·
Microsoft JDK 25.0.5.0.2를 Git 제외 `.tools`에 준비할 수 있습니다.
Gradle Wrapper는 9.9.1입니다. 설정·의존성·DB 검증 실행은 [검증 도구 안내](scripts/verification/README.md)를 참고하세요.
백엔드는 Spring Boot 4.1.2·Jackson 3 조합이며 주요 버전은 `mypetlog-main/gradle.properties`에서 관리합니다.
QueryDSL은 `io.github.openfeign.querydsl` 7.7 배포판을 사용합니다.
최신 기반 전환과 검증 결과는 [의존성 업데이트 기록](docs/DEPENDENCY_UPDATE_RESULTS_2026-11-14.md)에 있습니다.
이전 5.6.1 보안 전환의 배경은 [QueryDSL 보안 검토](docs/QUERYDSL_SECURITY_REVIEW_2026-10-27.md)에 있습니다.
개인 설정 없이 새 MySQL 8.4 DB부터 전체 검증·백업 복구를 실행하려면
`./scripts/verification/InvokeVerificationPipeline.ps1`을 사용합니다. [실행 조건과 범위](scripts/verification/README.md)를 확인하세요.

- 백엔드의 기본 개발 설정: `.tools/local-data/application.local.properties` (Git 제외, JAR 미포함).
- 백엔드 예제: `config/local.properties.example`.
- 프론트의 실제 설정: `mypetlog_customer-main/.env` 또는 `.env.local` (Git 제외).
- 프론트 예제: `mypetlog_customer-main/.env.example`.

최초 개발 설정은 `./scripts/local/PrepareLocal.ps1 -Offline`으로 준비합니다. 기존 `config/local.properties`는 보존하며 자동으로 읽지 않습니다.
프론트 `VITE_` 변수는 공개되므로 서버 비밀키를 넣지 마세요.

## 백엔드·어드민 실행

보안 패치된 Java 25이 필요합니다. 아래 명령은 프로젝트 루트에서 실행하며 현재 터미널에만 JAVA_HOME을 지정합니다.

```powershell
$projectTools = Get-Content -Raw .tools/toolchain.local.json | ConvertFrom-Json
$env:JAVA_HOME = $projectTools.java
./mypetlog-main/gradlew.bat -p mypetlog-main :mypetlog-api:bootRun
# 별도 터미널
./mypetlog-main/gradlew.bat -p mypetlog-main :mypetlog-admin:bootRun
```

`bootRun`은 작업 디렉터리를 프로젝트 루트로 맞추고, `SPRING_PROFILES_ACTIVE`를 지정하지 않으면
`local`을 사용합니다. `local`에서만 `.tools/local-data/application.local.properties`를 기본으로 읽으며 해당 파일이 필요합니다.
IDE/JAR 실행 시에는 `SPRING_PROFILES_ACTIVE=local`을 명시하고, 다른 디렉터리에서 실행한다면
`MYPETLOG_LOCAL_CONFIG`에 파일의 절대 경로를 지정하세요.
Windows 경로는 `C:/.../config/local.properties`처럼 지정할 수 있습니다.

운영은 `SPRING_PROFILES_ACTIVE=prod`와 표준 프로퍼티 대응 환경변수를 사용합니다.
`prod`와 `test`는 개인 로컬 파일을 자동으로 읽지 않습니다.
`DB_URL`, `JWT_SECRET`, `TOSS_SECRET_KEY` 같은 이전 별칭 대신 표준 환경변수 이름을 사용하세요.
예를 들어 `SPRING_DATASOURCE_URL`, `COM_MYPETLOG_JWT_SECRET`,
`COM_MYPETLOG_PAYMENT_TOSS_SECRETKEY`입니다. 표준 환경변수는 로컬 파일보다 우선합니다.
설정 키·환경변수 전체 대응과 검증 명령은 [설정 안내](docs/CONFIGURATION.md)를 참고하세요.

API는 DB·프론트 URL·FTP·JWT·Google/Kakao OAuth·결제 설정이 모두 필요합니다.
어드민은 DB·프론트 URL·FTP·이미지 설정만 사용하며 API의 JWT·OAuth·결제 설정을 요구하지 않습니다.
모든 프로필의 기본 스키마 정책은 `validate`입니다. DB 초기화·이전은 별도 절차로 수행합니다.

## Git 추적 기준

소스, 테스트, 빌드 설정, 잠금 파일, Gradle Wrapper JAR, 문서와 값이 비어 있는 설정 예제는 추적합니다.
실제 개인 설정, 빌드 결과, 캐시, 로그, 개인 IDE 설정과 인증서 개인키는 제외합니다.
기존 `config/users.properties` 방식은 외부 `config/local.properties` 방식으로 대체되었습니다.

상세 실행 진단: `docs/PROJECT_DIAGNOSIS.md`.
