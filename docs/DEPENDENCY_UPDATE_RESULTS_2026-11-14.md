# 의존성 업데이트 실행 기록

최종 코드 기준 `241ee23`: Node 26.13.1 / npm 12.2.2, Microsoft JDK 25.0.5.0.2 / Gradle 9.9.1, React 19.3.1 / Vite 8.3.8 / ESLint 10.15.0, QueryDSL 7.7 및 계획한 개별 라이브러리 갱신을 완료했다. 커밋 소스만으로 실행한 최종 파이프라인 `20261114-143702-346`은 전체 통과했다. 기존 미커밋·미추적 작업은 별도로 보존했다.

계획: [업데이트 계획](DEPENDENCY_UPDATE_PLAN_2026-11-14.md). 사용자는 단계별 중단 없이 연속 진행을 승인했다. 기존 쿠폰/주문 관련 미커밋·미추적 변경 및 로컬 비밀 설정은 보존한다.

## Node 26 LTS 기반

- Node 26.13.1 공식 Windows ZIP의 SHA256을 공식 SHASUMS와 대조했다. 시스템 설치와 전역 PATH는 변경하지 않았다.
- npm 12.2.2는 초기 잠금 파일의 `npm install --package-lock-only --ignore-scripts`에서 공식 registry.npmjs.org의 Tailwind WASM tarball을 EALLOWREMOTE로 거부했다. 레지스트리를 명시해도 재현돼 초기 전환에는 **Node 배포본에 포함된 npm 11.20.0**을 사용했다. 최종 의존성 갱신 뒤 재평가해 아래와 같이 npm 12로 복귀했다.
- 설치 도구는 프로젝트 전용 Node prefix 안의 npm 버전을 확인·정렬한다. .node-version/.nvmrc, engines/packageManager, 도구 manifest, lockfile, 실행 안내를 정렬했다.
- npm 11.20.0에서 lockfile 갱신과 `npm ci --ignore-scripts` 성공, audit 0건. lockfile에 Tailwind WASM의 기존 bundled 하위 의존성 메타데이터가 추가됐으며 직접 패키지는 이 묶음에서 갱신하지 않았다.
- 새 도구에서 인증 테스트 34개, lint, 개인 .env를 읽지 않는 검증용 build가 통과했다.
- 최초 제한 환경의 기존 도구 Core는 Gradle 로컬 데몬 연결 전에 실패했다. 로컬 통신을 허용한 새 도구 Core 결과는 아래 후속 기록에 남긴다. 이 최초 실행을 기존 코드 전체의 통과 기준으로 주장하지 않는다.

운영 배포·외부 OAuth/결제·운영 FTP/DB 검증과 원격 CI 성공은 로컬 검사와 별개다.

Core 실행 `20261114-134158-508`: 프론트 34개, lint/build, 백엔드 선택 JUnit 172개(실패·오류·건너뜀 0), API/admin bootJar 모두 통과. 원본 실행 로그는 Git 제외 build에 보관한다.

## React 및 일반 프론트 의존성

React/DOM 19.3.1 및 types 19.3.0, React Query 5.107.1, Zustand 5.1.0, Axios 1.21.1, Router 7.18.5, Day.js 1.11.23, Toastify 11.2.0, react-icons 5.7.0, 사용하는 고정 폰트 5.3.1로 갱신했다. Toss/Motion/Lucide 메이저와 빌드 도구는 별도 묶음으로 유지했다.

인증/API 계약 테스트 34개 통과, lint 오류 0(기존 경고 22), 검증용 Vite 7 build 통과, 설치 시 audit 0건. 500kB 초과 번들 경고는 남아 있으며 코드 분할은 이번 업데이트와 별도다. 실제 브라우저 화면 회귀는 빌드 도구 전환 후 함께 수행할 예정이다.

## Vite 8 빌드 기반

Vite 8.3.8 / plugin-react 6.3.0 / Tailwind 및 Vite 플러그인 4.3.5로 정렬했다. Oxc/Babel/React Compiler peer는 optional이며 현재 설정에 불필요한 패키지를 추가하지 않았다. 기존 Vite 설정을 그대로 사용한다.

`npm ci --ignore-scripts`, 검증용 build, 인증 테스트 34개, lint(오류 0), npm ls의 Vite peer 정렬이 통과했다. audit 0건. 검증용 빌드 단일 관찰 시간은 1.16초였으나 성능 벤치마크 결과로 일반화하지 않는다.

비밀 .env를 제외한 루프백 개발 서버에서 CUA 브라우저로 홈 이미지·한글·스타일, 로그인 링크 이동, `/login` 새로고침 후 폼 렌더링을 확인했다. API 서버 미기동으로 홈 인기글/추천상품은 불러오기 실패 안내를 표시했다. 이 화면 검사는 실제 API/DB 성공을 뜻하지 않는다. 500kB 초과 번들 경고는 남는다.

## ESLint 10

ESLint 10.15.0, @eslint/js 10.0.1, Hooks 7.1.1, Refresh 0.5.7, globals 17.14.0으로 갱신했다. Hooks 7의 legacy preset을 flat recommended로 교체했다. 실험적 recommended-latest 대신 안정 recommended를 사용한다.

새 진단 25건 중 게시글 fetch 함수 선언 전 참조 3건은 effect 위치를 선언 뒤로 옮겼고 배송지 memoization 1건은 사용자 ID 스칼라를 캡처하도록 수정했다. 네트워크 로딩·사진 Blob URL 동기화 등 기존 effect의 동기 상태 갱신 진단은 `set-state-in-effect` **한 규칙만 경고로 도입**했다. 다른 Compiler 진단과 Hooks 호출 규칙은 오류를 유지한다. Compiler를 활성화하지 않은 현재 앱의 로딩·취소·권한 동작을 대규모로 바꾸지 않으며 해당 효과 재설계는 기능별 회귀 검증과 함께 진행한다. 경고를 해결 완료로 간주하지 않는다.

lint 오류 0/경고 42, 인증 테스트 34개, 검증용 build, npm ls peer 정렬 통과. 설치 audit 0건. 기존 미커밋 Product/PaymentModal 변경은 이 커밋에 포함하지 않는다.

## Motion / Lucide / 미사용 폰트

Motion 공식 가이드의 13/14 JavaScript 전환 및 Lucide v1 브랜드 아이콘 제거 목록을 확인했다. 현재 import에는 제거된 브랜드 아이콘이 없다. framer-motion 14.14.0과 lucide-react 1.73.0으로 갱신하고 참조가 없는 가변 Noto 폰트를 제거했다. 고정 Noto 폰트는 유지한다.

인증 테스트 34개, lint 오류 0, 검증용 build, npm ls 통과, audit 0건. CUA에서 쇼핑 화면의 별 아이콘·이미지·스타일과 완료 화면 Motion 렌더링·카운트다운·홈 자동 복귀를 확인했다. `/toss/complete` 직접 탐색으로 화면만 검사했으며 실제 결제를 수행하거나 승인 성공을 입증한 것이 아니다. API 미기동 상태의 상품 로딩은 이전과 같은 실패 안내다.

## Toss SDK 패키지 정렬

공식 v2 주문서형 위젯 문서와 현재 loadTossPayments/widgets/setAmount/renderPaymentMethods/renderAgreement/requestPayment 호출 형태를 확인했다. v2 SDK를 2.10.0으로 갱신하고 전체 소스/설정 검색에서 참조 없는 deprecated v1 `@tosspayments/sdk`를 제거했다. 결제 기능 코드는 이 묶음에서 변경하지 않았다.

계약 테스트 34개(승인 중복·애매한 네트워크 실패·복구 조회 포함), lint 오류 0, 검증용 build, SDK npm ls 및 audit 0건을 확인했다. 외부 위젯 초기화·실패/취소·실제 테스트 결제는 미수행이며 운영 적용 전 별도 완료 조건이다. SDK npm 패키지가 v2 외부 스크립트를 로드하므로 npm 버전 고정만으로 외부 스크립트까지 고정된다고 보지 않는다.

코드 검토에서 기존 Checkout의 금액 조회와 위젯 초기화가 독립 effect이며 render effect가 amount를 구독하지 않는 것을 발견했다. SDK 갱신으로 새로 생긴 변경은 아니지만 응답 순서에 따른 금액 동기화는 별도 결제 기능 회귀·보완 대상으로 남긴다. 외부 위젯 성공을 검증했다고 주장하지 않는다.

## Java 25 / Gradle 9

Microsoft JDK 25.0.5.0.2와 Gradle 9.9.1의 공식 ZIP SHA256을 확인하고 프로젝트 전용 도구·5개 Wrapper 배포 URL/해시/JAR를 정렬했다. Wrapper JAR은 검증된 공식 Gradle 배포본에서 생성했다. 기존 launcher 스크립트(사용자 변경이 있던 root gradlew.bat 포함)는 보존했다.

모든 Java 모듈의 toolchain을 25로 맞추고 entity의 생성 소스 경로를 generatedSourceOutputDirectory API로 옮겼다. common-core/entity 클래스 파일 major 69(Java 25)도 확인했다. .kt 소스 없는 Kotlin 플러그인을 제거했고, 제거 후 드러난 API 두 Java 파일의 JetBrains annotations 의존성을 compileOnly 26.1.0으로 직접 선언했다. NotNull을 런타임 validation annotation으로 교체하지 않았다.

첫 Core `20261114-135453-247`은 누락된 JetBrains annotation 컴파일 실패였다. 수정 후 Core `20261114-135742-202`은 프론트 34개·lint/build, 백엔드 JUnit 172개·API/admin bootJar 통과다. 새 DB 파이프라인의 첫 시도 `20261114-135951-452`는 실행 중이던 이 작업의 Vite 개발 서버가 Windows native module을 잠가 npm ci 단계에서 실패했다. 해당 검증 서버만 종료하고 새 실행으로 재검증한다.

파이프라인 `20261114-140021-125` 전체 통과: 새 MySQL 8.4.13에 엔티티 기반 66 테이블 준비, 프론트 34개·lint/build, Core 172개와 LocalDb 269개 JUnit(실패·오류·건너뜀 0), 실행 JAR의 admin 200/CSRF·잘못된 POST 403·API 미인증 401·OpenAPI 200·nosniff 확인. 백업/복구는 합성 fixture 포함 67 테이블의 구조·행 수, Unicode/decimal/마이크로초/NULL/binary를 비교했다. 기존 캐시를 사용한 작업 폴더 검증이며 독립 캐시나 원격 CI 성공으로 표현하지 않는다.

## 개별 백엔드 라이브러리

Commons Net 3.13.0, ModelMapper 3.2.8, Thumbnailator 0.4.21, JJWT api/impl/jackson 0.13.0, MyBatis starter/test 4.1.0으로 갱신했다. 반복되는 직접 버전은 gradle.properties로 통일했다. Boot 4.1.2와 springdoc 3.2.0 및 기존 보안 constraint는 유지했다.

Core `20261114-140619-968`의 프론트 34개·lint/build, 백엔드 선택 JUnit 172개 통과. JWT 서명/기간·FTP 루프백·사진 처리·오류 복구를 기존 테스트로 확인했다. 이전 ModelMapper 3.2.0에서 관찰한 Java 25 Unsafe 경고는 이 실행에서 더 이상 나타나지 않았다. DB 통합과 JAR 결과는 후속 기록에 남긴다.

같은 All 실행에서 LocalDb 269개도 통과해 백엔드 합계 441개(실패·오류·건너뜀 0)이며 JAR smoke(admin 로그인/CSRF 200, 무토큰 POST 403, API 401, OpenAPI 200, nosniff)까지 성공했다. DB는 위 Java 전환에서 만든 전용 합성 인스턴스를 재사용했다. 새 스키마 재생성과 백업/복구를 이 묶음에서 별도로 반복하지 않았다.

## QueryDSL 7.7 및 전이 의존성 감사

공식 Maven POM의 Java 17 baseline·Hibernate 7 계열과 현재 Boot/Hibernate 7.4.13.Final을 확인했다. QueryDSL JPA 7.7에는 jakarta classifier가 없어 API/entity의 JPA 선언에서 제거했으며, APT의 jakarta classifier와 JPAAnnotationProcessor 서비스 등록은 유지되는 것을 공식 JAR에서 확인했다. 서비스 코드는 바꾸지 않았다.

Core `20261114-141018-854`: Q클래스 생성·모든 모듈 컴파일·프론트 34개/lint/build·백엔드 172개·bootJar 통과. 캐시에 과거 Q클래스가 없는 커밋 파일 재현은 후속 검증에서 수행한다.

Gradle 실제 runtimeClasspath/annotationProcessor/testRuntimeClasspath 954개 모듈·구성 항목에서 고유 Maven 좌표·버전 232개를 수집해 OSV querybatch에 조회했다. 5개 매칭은 모두 **admin testRuntimeClasspath의 MINA 2.2.4**이며 API 시험 구성은 이미 2.2.10이었다. runtimeClasspath에서는 MINA가 발견되지 않았다. 철회되지 않은 공지는 CVE-2026-41635/GHSA-8297-v2rf-2p32, CVE-2026-42778/GHSA-995c-6rp3-4m4x, CVE-2026-41409/GHSA-f2wh-grmh-r6jm, CVE-2026-47065/GHSA-v3pr-hxpr-mfm8, CVE-2026-42779/GHSA-vf5j-865m-mq7c다. 역직렬화 관련 공지의 버전 매칭이며 FTP 테스트에서 공격 조건을 재현한 것은 아니다. 현재 QueryDSL DB 검증 뒤 시험용 MINA를 2.2.10으로 정렬하고 재감사한다.

실제 선택 버전 예: Spring 7.0.10, Security 7.1.2, Hibernate 7.4.13.Final, Jackson 3.1.7 및 JJWT용 Jackson 2.21.7. Jackson 2는 무조건 제거할 중복이 아니라 현재 JJWT serializer와의 호환 경계다.

QueryDSL LocalDb `20261114-141219-593`: 269개 테스트(검색·정렬·주문/쿠폰 동시성 포함), 실행 JAR의 admin/CSRF/API 인증/OpenAPI/nosniff 모두 통과. 앞선 Core 172개와 합쳐 해당 전환의 백엔드 검증은 441개다.

## 시험용 MINA 보안 정렬

admin과 API의 testImplementation을 공통 minaVersion=2.2.10으로 통일했다. 시험용 FTPServer 1.2.1은 유지하며 runtime 의존성으로 승격하지 않았다. Core `20261114-141512-293`: 프론트 34개·lint/build, 백엔드 172개·실제 루프백 FTP/사진/장애/보상·bootJar 통과. 로컬 DB FTP·최종 커밋 파일 검증은 다음 독립 재현에서 다시 확인한다.

정렬 후 동일 954개 모듈·구성 항목/고유 231개 Maven 좌표를 OSV에 재조회해 매칭 **0건**을 확인했다. 이전의 admin MINA 2.2.4 좌표가 사라져 고유 좌표가 하나 줄었다. npm audit도 0건이고 npm outdated는 `{}`였다. 버전 공지 매칭이지 실제 공격 가능성 전체를 증명하거나 미공개 취약점 부재를 보장하는 검사는 아니다.

## 유지 대상과 남은 한계

- 공식 최신 릴리스에서 checkout v7.0.1과 upload-artifact v7.0.2가 현재 고정 SHA와 일치함을 확인했다. 워크플로의 PR/main push/수동 실행 조건은 바꾸지 않았다. 작업 브랜치 푸시만으로 원격 CI가 성공했다고 주장하지 않는다.
- Boot 4.1.2·springdoc 3.2.0·검증 MySQL 8.4.13은 유지했다. MySQL 8.4.13.1 미출시 및 RC/Milestone 후보는 채택하지 않았다.
- 새 JAR의 운영 실행에는 JDK 25가 필요하다. 운영 서버의 JDK 버전은 조회하지 않았으며 서버 도구 설치나 배포는 수행하지 않았다. 로컬 도구는 프로젝트 `.tools`에 격리해 준비했다.
- lint의 기존/신규 경고(커밋 소스 44개, 미커밋 화면 변경을 포함한 작업 폴더 42개), 500kB 초과 번들 경고, Checkout 금액/위젯 effect 동기화 검토, 외부 OAuth/Toss/운영 FTP/운영 DB 검증은 남는다. 초기 npm 12 EALLOWREMOTE 문제는 최종 잠금 파일에서 재현되지 않아 npm 12.2.2를 채택했다. 현재 작업에서 실제 외부 결제나 운영 데이터 이전·배포는 수행하지 않았다.
- 고객 App의 Tawk 외부 채팅 스크립트도 동적 로드 의존성이다. Toss/주소 검색 등 CDN과 함께 npm/Maven 잠금 파일만으로 전체 외부 스크립트 버전·무결성이 고정된다고 볼 수 없다.
- AOS 2.3.4는 npm latest이지만 공식 레지스트리의 해당 릴리스 시점은 2018-10-03이다. `outdated {}`가 유지보수 상태까지 최신이라는 뜻은 아니다. 현재 보안 공지 매칭과 화면 검사는 통과했으므로 이번에는 유지하며, 후속 유지보수에서는 기존 Motion 14를 활용한 Home/Contact 스크롤 효과 통합·AOS 제거를 검토한다. 릴리스 날짜만으로 취약하거나 프로젝트가 중단됐다고 단정하지 않는다. [공식 npm 메타데이터](https://registry.npmjs.org/aos)
- 작업 종료 전 Git diff는 기존과 동일한 14개 파일/156줄 추가/87줄 삭제였다. 기존 root gradlew.bat 상태와 쿠폰 관련 미추적 3개 파일도 남아 있다. 이 변경을 업데이트 커밋에 포함하지 않았다.

## 기능 단위 반영

모두 origin/codex/verification-pipeline에 일반 푸시하고 원격 SHA를 확인했다.

| 기능 | 커밋 |
|---|---|
| Node 26 LTS | 5325a76 |
| React 및 일반 프론트 라이브러리 | c9291c6 |
| Vite 8 | 73fdb72 |
| ESLint 10 | de30a42 |
| Motion/Lucide/가변 폰트 정리 | c23cc5e |
| Toss v2/legacy SDK 정리 | 42785cd |
| Java 25/Gradle 9 | 486b7e0 |
| 백엔드 개별 라이브러리 | 129bea5 |
| QueryDSL 7.7 | b930b0d |
| MINA 테스트 보안 정렬 | 8b81c76 |
| 최종 잠금 파일에서 npm 12 채택 | f259879 |
| 복구 조회 출력 직접 수집 | 542a2c1 |
| 빈 SELECT 출력의 제한적 재조회 | 241ee23 |

## 최종 npm 12 채택

최신화된 최종 package/lock만 별도 복사한 폴더에서 npm 12.2.2의 lock 갱신 및 새 `npm ci --ignore-scripts`가 모두 성공했다. 초기 EALLOWREMOTE는 이 의존성 구성에서 더 이상 재현되지 않았다. 정확한 npm 내부 원인까지 확정한 것은 아니며 allow-remote/allow-scripts 제한을 완화하지 않았다.

프로젝트 npm pin/engines/packageManager와 실행 안내를 **12.2.2**로 정렬했다. 실제 프로젝트에서도 npm 12 lock 갱신·새 ci·인증 테스트 34개·lint 오류 0·검증용 build·audit 0건을 확인했다. lockfile 차이는 루트 npm engine 변경뿐이고 선택된 의존성 버전은 그대로다. 앞선 npm 11 기반 독립 캐시 검증과 최종 npm 12 기반 검증을 구분해 기록한다.

## 커밋 소스 독립 재현과 복구 검사 보강

`8b81c76`의 Git archive만 `.tools/dependency-repro-20261114-141701`에 풀었다. 개인 설정·미커밋/미추적 소스·node_modules·과거 생성 Q클래스를 복사하지 않았다. 공식 Node/JDK/MySQL 다운로드 ZIP만 재사용해 SHA256을 재검증했고 Gradle/npm 캐시는 빈 경로에서 새로 채웠다.

파이프라인 `20261114-141706-717`의 설치·66 엔티티 스키마 생성·프론트 32개·Core 172개·LocalDb 246개(백엔드 418개)·JAR smoke는 통과했다. 작업 폴더의 34/441과 다른 이유는 기존 미커밋 쿠폰 테스트/기능을 이 복사본에 포함하지 않았기 때문이다. 커밋 소스 lint는 오류 0/경고 44개다.

마지막 복구 비교에서 `chat_participants` 행 수 조회 결과가 source=0/restored=빈 값으로 들어와 **전체 파이프라인은 실패**했다. 서버/덤프/복구 클라이언트 오류 로그에는 원인 메시지가 없었다. 동일 전용 DB에서 새 스키마로 복구 단계를 한 번 재실행한 `20261114-142503-073`은 68 테이블 비교를 통과했지만 최초 누락 원인까지 확정하지는 않았다. 실패 기록을 성공으로 바꾸지 않았다.

VerifyDbRestore의 Query를 ProcessStartInfo의 독립 stdout/stderr·프로세스 ExitCode 수집으로 바꾸고 30초 제한을 뒀다. 양쪽 COUNT 결과가 숫자인지 먼저 검사해 빈 결과끼리 같아도 통과하지 못하게 했다. 원본 전용 합성 DB의 새 복구 스키마에서 `20261114-142603-849`는 68 테이블 구조/행 수와 Unicode/decimal/마이크로초/NULL/binary 비교를 통과했다. 최종 npm 12 커밋 소스의 전체 파이프라인에서 다시 확인한다.

`542a2c1`의 새 archive 환경 `.tools/dependency-repro-20261114-142720`, 파이프라인 `20261114-142725-610`에서도 npm 12 새 설치·66 테이블 준비·프론트 32개·백엔드 418개·JAR smoke는 통과했지만 복구 비교의 help_tickets 조회값 누락으로 전체는 실패했다. 명시 출력 수집만으로 현상이 해소됐다고 볼 수 없었다.

따라서 검증용 고정 SELECT에만 **성공 종료 코드 + 빈 출력일 때 최대 3회 조회**를 허용했다. 비정상 종료·시간 초과는 즉시 실패하며 CREATE/INSERT 등 변경 쿼리는 한 번만 실행한다. 재시도 횟수는 summary.emptySelectRetries와 별도 로컬 로그에 남긴다. 모든 실제 COUNT가 숫자이고 양쪽 값이 일치해야 하는 조건은 유지한다.

보강 후 원본 전용 DB 복구 `20261114-143429-405`는 69 테이블/재시도 0회로 통과했다. 실패했던 archive 환경에 새 검증 스크립트만 복사해 실행한 복구 `20261114-143524-756`은 **빈 SELECT 출력/exit 0을 실제 1회 감지해 재조회**한 뒤 68 테이블 및 합성 값 비교를 통과했다. 출력 누락의 OS/클라이언트 내부 원인은 미확정이며, 재시도로 실제 조회 값을 확보한 결과를 기록한 것이다. archive에 검증 스크립트를 복사한 이 개별 검사는 수정 없는 커밋 전체 검증으로 표현하지 않는다.

## 최종 전체 통과

최종 코드 `241ee23`의 Git archive만 새 `.tools/dependency-repro-20261114-143657`에 준비했다. 새 npm 캐시와 새 MySQL을 사용했고, Gradle은 최초 빈 상태에서 준비한 별도 `.tools/g9-repro-20261114-141701` 캐시를 재사용했다. 원래 작업 폴더의 Gradle 캐시·비밀 설정·미커밋 소스·생성 파일은 복사하지 않았다. 최종 실행에서 Gradle 캐시도 다시 비웠다고 표현하지 않는다.

파이프라인 **20261114-143702-346 passed**, 앱 검증 **20261114-143839-575 passed**:

- Node 26.13.1 / npm 12.2.2 / JDK 25.0.5.0.2 / Gradle 9.9.1 도구 준비와 새 npm ci.
- 66 엔티티 스키마 생성·새 MySQL 8.4.13 준비, 과거 Q클래스 없는 상태의 소스 컴파일.
- 프론트 테스트 32개, lint 오류 0/경고 44개, 검증용 build.
- Core 172개 + LocalDb 246개 = 백엔드 선택 테스트 **418개**, 실패·오류·건너뜀 0.
- API/admin bootJar, 실제 JAR 기동의 admin 200/CSRF·무토큰 POST 403·API 미인증 401·OpenAPI 200·nosniff.
- 복구 **20261114-144201-578 passed**: 합성 fixture 포함 67 테이블 구조·행 수 및 Unicode/decimal/마이크로초/NULL/binary 일치. 이 실행의 빈 SELECT 재시도는 0회였다.

CI 보고서의 누락 증거 거부·실패 횟수/비밀 모사 문자열 제외·과거 성공 재사용 거부 3개 계약 검사를 통과했고, 최종 복사본에서 허용된 집계 파일 2개의 export도 성공했다. 로컬 재현이며 원격 GitHub CI 실행/성공을 확인한 것은 아니다.

마지막 Git 상태에서도 기존 14개 파일의 156줄 추가/87줄 삭제 및 root gradlew.bat 표시, 미추적 쿠폰 관련 3개 파일을 보존했다. 최종 검증 기록 문서 외에 이 작업의 미커밋 제품/도구 변경은 남기지 않았다.
