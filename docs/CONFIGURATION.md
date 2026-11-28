# 설정 주입 및 실행 프로필

## 소유권과 등록

API와 어드민만 application.properties 및 프로필 파일을 소유한다.
공통 코어는 mypetlog-defaults.properties와 설정 타입을 제공하며 application.properties를 포함하지 않는다.
각 실행 앱이 SharedSettingsConfiguration을 명시적으로 import해 FrontProperties, FtpConfig,
ThumbnailConfig와 CORS 설정을 등록한다. API만 JwtProperties, JwtTokenProvider, TossProperties를 등록한다.
어드민의 OAuth 클라이언트 자동 설정은 제외해 공용 로컬 파일에 API 설정이 있어도 영향을 받지 않게 한다.

DB와 OAuth는 Spring 표준 프로퍼티를 사용한다. API의 DB·OAuth 필수값과 선택한 저장소의 필수값은
애플리케이션 빈 생성 전에 검사한다. 타입 바인딩 시 포트·URL·토큰 만료 시간·이미지 크기·서명 키를 검증한다.
비밀값의 검증 오류에는 실제 비밀값 대신 설정 이름과 조건만 포함한다.

## 프로필과 우선순위

| 프로필 | 로컬 파일 | 외부 서비스 설정 | 기본 스키마 정책 |
|---|---|---|---|
| local | .tools/local-data/application.local.properties 필수, 경로 변경 가능 | 필요한 값 전부 입력 | validate |
| test | 자동 import 안 함 | 테스트 리소스의 비실동 값·설정 테스트의 대역 | validate |
| prod | 자동 import 안 함 | 표준 프로퍼티 대응 환경변수 | validate |

local/test/prod 중 정확히 하나를 활성화한다. Gradle bootRun은 별도 지정이 없으면 local,
Gradle test는 test를 사용한다. IDE/JAR/배포에서는 SPRING_PROFILES_ACTIVE를 명시한다.
test 리소스는 테스트 classpath에만 포함되고 실행 JAR에는 포함되지 않는다.
기존 DB 통합 테스트는 별도의 폐기 가능한 테스트 DB가 필요하며, 모든 테스트의 성공을 보장하지 않는다.
기본 테스트 접속 대상은 127.0.0.1:1의 비실동 주소다. 실제 FTP 테스트는
MYPETLOG_RUN_EXTERNAL_TESTS=true를 명시하지 않으면 제외된다.

앱 application.properties가 공통 기본값을 import하고, 프로필 설정 및 local 외부 파일이 이를 덮어쓴다.
Spring Config Data의 import 값은 이를 선언한 파일의 같은 키보다 우선하므로,
공통 기본값을 변경하려면 프로필 파일이나 외부 설정을 사용한다.
표준 OS 환경변수와 JVM 시스템 프로퍼티, 명령행 값은 설정 파일보다 우선한다.
local에서만 MYPETLOG_LOCAL_CONFIG로 파일 절대 경로를 변경할 수 있다.
prod/test에서는 해당 변수를 지정해도 개인 파일을 import하지 않는다.
지원 기준은 현재 적용한 Spring Boot 4.1 외부 설정 규칙이다:
https://docs.spring.io/spring-boot/reference/features/external-config.html

앱 JSON 처리는 Jackson 3을 사용하며 `spring.jackson.use-jackson2-defaults=true`로 기존 HTTP 기본 동작을 유지한다.
공통 JsonUtils는 날짜를 ISO 문자열로 보존한다. JJWT 내부의 Jackson 2 의존성은 앱의 JSON 매퍼와 구분하며 Boot BOM으로 관리한다.
프레임워크·MyBatis·springdoc·QueryDSL 버전은 `mypetlog-main/gradle.properties`에서 지정한다.

## 주요 키와 환경변수

환경변수 이름은 프로퍼티의 점을 밑줄로 바꾸고 하이픈을 제거한 대문자 표기다.
이전 DB_URL/JWT_SECRET/TOSS_SECRET_KEY 등 별칭은 더 이상 사용하지 않는다.

| 프로퍼티 | 환경변수 | 사용 앱 |
|---|---|---|
| spring.datasource.url | SPRING_DATASOURCE_URL | API·어드민 |
| spring.datasource.username | SPRING_DATASOURCE_USERNAME | API·어드민 |
| spring.datasource.password | SPRING_DATASOURCE_PASSWORD | API·어드민 |
| com.mypetlog.front.url | COM_MYPETLOG_FRONT_URL | API·어드민 |
| com.mypetlog.ftp.host | COM_MYPETLOG_FTP_HOST | API·어드민 |
| com.mypetlog.ftp.port | COM_MYPETLOG_FTP_PORT | API·어드민 |
| com.mypetlog.ftp.username | COM_MYPETLOG_FTP_USERNAME | API·어드민 |
| com.mypetlog.ftp.password | COM_MYPETLOG_FTP_PASSWORD | API·어드민 |
| com.mypetlog.ftp.base-dir | COM_MYPETLOG_FTP_BASEDIR | API·어드민 |
| com.mypetlog.ftp.public-base | COM_MYPETLOG_FTP_PUBLICBASE | API·어드민 |
| com.mypetlog.jwt.secret | COM_MYPETLOG_JWT_SECRET | API |
| com.mypetlog.jwt.access-minutes | COM_MYPETLOG_JWT_ACCESSMINUTES | API |
| com.mypetlog.jwt.refresh-days | COM_MYPETLOG_JWT_REFRESHDAYS | API |
| com.mypetlog.payment.toss.secret-key | COM_MYPETLOG_PAYMENT_TOSS_SECRETKEY | API |
| spring.security.oauth2.client.registration.google.client-id | SPRING_SECURITY_OAUTH2_CLIENT_REGISTRATION_GOOGLE_CLIENTID | API |
| spring.security.oauth2.client.registration.google.client-secret | SPRING_SECURITY_OAUTH2_CLIENT_REGISTRATION_GOOGLE_CLIENTSECRET | API |
| spring.security.oauth2.client.registration.google.redirect-uri | SPRING_SECURITY_OAUTH2_CLIENT_REGISTRATION_GOOGLE_REDIRECTURI | API |
| spring.security.oauth2.client.registration.kakao.client-id | SPRING_SECURITY_OAUTH2_CLIENT_REGISTRATION_KAKAO_CLIENTID | API |
| spring.security.oauth2.client.registration.kakao.redirect-uri | SPRING_SECURITY_OAUTH2_CLIENT_REGISTRATION_KAKAO_REDIRECTURI | API |

공통 기본값은 FTP 포트 21, 썸네일 300×300, 이미지 최대 10MB·품질 0.85,
API JWT 만료 시간은 access 7분·refresh 15일로 기존 유효값을 유지한다.
JWT는 기존처럼 Base64를 먼저 해석하고 IllegalArgumentException일 때만 UTF-8로 재시도한다.
잘못된 Base64 문자는 DecodingException으로 거부될 수 있으며, 모든 일반 문자열을 지원한다는 뜻은 아니다.
이 키 해석 동작은 변경하지 않았다. HMAC 키는 최소 32바이트여야 한다.
Google/Kakao OAuth, 결제, FTP 기능은 이번 단계에서 끄는 옵션을 추가하지 않는다.

## 기존 설정 이전

- 루트 config/local.properties의 widgetSecretKey는 payment.toss.secret-key로 이름만 변경하고 값을 보존했다.
- 서버에서 사용하지 않는 widgetClientKey는 새 예제에서 제외했다. 기존 로컬 파일의 값은 보존돼 있으나 사용하지 않는다.
- 결제 컨트롤러와 주문 서비스는 동일한 TossProperties를 사용한다. 잘못된 @Value 문자열은 제거했다.
- 공통 application.properties와 기존 config/application-common.properties는 제거했다.
- API 계약, JWT 서명 알고리즘, 결제 처리 순서는 변경하지 않았다.
- DB 계정 입력, Docker DB 구성, 스키마 초기화·이전은 아직 별도 작업이다.

## 검증

백엔드 폴더에서 Java 25로 실행한다. 아래는 외부 서버에 연결하지 않는 설정 테스트만 선택한다.

```powershell
./gradlew.bat :mypetlog-common-core:test --tests '*Settings*Test' --tests '*PropertiesTest' :mypetlog-api:test --tests '*ApiSettingsConfigurationTest' --tests '*ProfileIsolationTest' :mypetlog-admin:test --tests '*AdminSettingsConfigurationTest' --tests '*AdminProfileIsolationTest'
./gradlew.bat :mypetlog-api:bootJar :mypetlog-admin:bootJar
```

검증 대상: 설정 바인딩·정규화, 잘못된 필수값, 비밀값 오류 출력 방지,
환경변수 우선순위, 프로필별 개인 파일 격리, API/어드민 설정 범위, 기존 JWT 서명·만료 호환.
애플리케이션 전체 기동과 실제 DB·OAuth·결제·FTP 통합 테스트는 별도 검증한다.

### 이번 구현 검증 결과

- 독립 검토에서 설정 관련 선택 테스트를 21개에서 42개로 보강하고 모두 통과(실패·오류 0).
- API·어드민 각각 local/test/prod 파일 격리 및 환경변수 우선순위 확인.
- 어드민 OAuth 제외 검증을 서블릿 컨텍스트로 수정하고, 양쪽 앱의 공통 패키지 스캔 중복·API 설정 누수 확인.
- API의 표준 환경변수로 실제 OAuth 자동설정 및 Google/Kakao 등록 바인딩 확인(외부 요청 없음).
- 필수 설정 16개를 각각 누락시켜 연결 대역 빈 생성 전 실패와 오류의 비밀값 미노출 확인.
- 기존 JWT Base64 서명·만료 시간 및 잘못된 Base64 키 거부 동작 확인. 키 해석 동작은 유지하고 문서 설명을 정정.
- API·어드민 실행 JAR 패키징 및 테스트 소스 컴파일 통과.
- 두 실행 JAR와 내부 공통 모듈 JAR에서 개인 설정, 테스트 설정, 이전 공통 설정 및 실제 비밀값 미포함 확인.
- 공통 모듈 JAR에 application.properties가 없고 고유 이름의 기본값 리소스만 존재함을 확인.
- 비밀값을 출력하지 않고 Git 추적 후보 715개와 실행 JAR의 중첩 의존 JAR까지 보존한 비밀값이 남지 않았는지 대조.
- Git diff 공백 검사 통과. 서버 실행, DB 접속·스키마 변경, 실제 FTP·OAuth·결제 요청은 수행하지 않음.
- 라이브러리 버전은 변경하지 않았고 설정 검증에 필요한 기존 Boot 관리 테스트 의존성만 추가.

## 로컬 파일 저장 설정

기본 개발은 PrepareLocal.ps1이 생성하는 .tools/local-data/application.local.properties를 사용한다.
`com.mypetlog.storage.driver=local`이면 namespace, root(절대 경로), public-base가 필요하며 FTP 설정은 필수가 아니다.
`driver=ftp` 또는 driver 생략은 기존 FTP 호환 설정을 사용한다. S3 driver는 아직 구현되지 않았으며 알 수 없는 driver는 기동을 거부한다.
prod는 공급자와 무관하게 표준 환경 설정으로 주입하며 로컬 파일을 자동 import하지 않는다.
전체 실행/검증은 [로컬 개발 안내](LOCAL_DEVELOPMENT.md)를 따른다.
## FTP 이후 계획

2026-11-28 결정: NAS는 새 개발·운영 구조의 필수 구성에서 제외한다. FTPS/SFTP 전환은 목표가 아니다.
로컬 파일 저장과 공급자를 선택할 수 있는 S3 호환 객체 저장을 위한 경계·이전·검증 기준은
[개발 및 운영 저장소 설계](STORAGE_ARCHITECTURE.md)를 따른다. 현재 FTP 구현이 이미 교체되었다는 뜻은 아니다.

## 스키마 마이그레이션 (Flyway)

- 마이그레이션 스크립트: `mypetlog-main/mypetlog-common-entity/src/main/resources/db/migration` (`V<번호>__<설명>.sql`). 엔티티 옆에 둬서 스키마 변경과 엔티티 변경이 한 커밋에 들어간다.
- **실행 주체는 API 하나**다. API만 `spring-boot-starter-flyway`·`flyway-mysql`을 의존하고, 어드민은 Flyway가 없어 `ddl-auto=validate`로 확인만 한다. 같은 DB를 두 앱이 쓰므로 동시 마이그레이션 경쟁을 처음부터 없앤다. 어드민은 API가 먼저 마이그레이션한 DB에서 기동한다.
- 기본값은 **꺼짐**(`spring.flyway.enabled=false`)이라 테스트·CI·운영이 암묵적으로 DDL을 실행하지 않는다. 켜는 곳:
  - 로컬: `PrepareLocal.ps1`이 로컬 설정에 `spring.flyway.enabled=true`와 전용 DB 관리자(root) 계정을 기록한다(Git 제외 파일). 로컬 프로필은 `db/local-seed`의 개발용 시드도 함께 읽는다.
  - 검증 DB: `PrepareVerificationDb.ps1`이 `MigrateSchema.java`로 같은 마이그레이션을 새 DB에 적용한다. 앱·테스트는 `validate`라서 마이그레이션이 엔티티와 어긋나면 기동·테스트가 실패한다.
  - 운영: 자동으로 켜지 않는다. 배포 시 `SPRING_FLYWAY_ENABLED=true`와 DDL 권한이 있는 `SPRING_FLYWAY_USER`/`SPRING_FLYWAY_PASSWORD`(앱 계정과 분리)를 환경변수로 준다.
- V1은 엔티티에서 생성한 기준선(66개 테이블)이다. 새 DB는 V1부터 만들어지고, 이미 스키마가 있는 DB는 `baseline-on-migrate=true`·`baseline-version=1`로 V1을 적용된 것으로 기록한 뒤 V2부터 실행한다. **기존 DB가 V1과 같다는 전제**이므로 첫 적용 전에 운영 스키마와 V1을 대조해야 한다(이번 작업에서 운영 DB는 건드리지 않았다).
- 이미 적용된 마이그레이션 파일은 수정하지 않는다(체크섬 검증). 변경은 새 번호의 파일로 추가한다. `R__*.sql`(반복 마이그레이션)은 로컬 시드 전용이다.
- 새 Gradle 의존성이 추가됐으므로 오프라인 캐시만 있는 환경에서는 한 번 온라인 빌드가 필요하다.
