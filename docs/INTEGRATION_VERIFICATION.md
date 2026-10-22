# 로컬 DB 실행·통합 검증 준비

2026-10-22 갱신, 설정 통합 기준 커밋 6ec643f. 로컬 DB 구축, Hibernate 스키마 검증,
API·어드민 실행 JAR 기동·로컬 HTTP 조회·contextLoads 검증을 완료했다.
이어 로컬 인증 HTTP 통합 검증과 승인된 인증 응답 오류 수정을 수행했다.
현재 설정 구현은 CONFIGURATION.md가 기준이고 PROJECT_DIAGNOSIS.md는 과거 진단 기록이다.

## 현재 확인 결과

- 사용자가 테스트 DB가 없다고 확인한 뒤 로컬 전용 DB 구축을 승인했다.
- 권한을 확보한 서비스 조회에서 기존 MySQL80·MariaDB가 실행 중임을 확인했다. 두 기존 DB에는 접속하지 않았다.
- 설치된 MySQL 8.0.43 실행 파일을 재사용해 별도 데이터 디렉터리·포트의 인스턴스를 생성했다.
  새 패키지 다운로드·Windows 서비스 등록·기존 서비스 설정 변경은 수행하지 않았다.
- DB/DB_SAMPLE.sql은 0바이트다. 저장소에서 스키마 SQL 및 Flyway/Liquibase 마이그레이션은 확인되지 않았다.
- API·어드민은 com.mypetlog 전체 엔티티를 스캔한다. 첫 화면에 필요한 테이블만으로는 validate 기동을 보장하지 않는다.
- 기본 ddl-auto=validate는 스키마를 생성하지 않는다. 빈 DB에 바로 기동하면 실패할 수 있다.
- 기존 BoardServiceTest·BoardCommentServiceTest·BoardLikeServiceTest는 고정 ID에 의존하며 데이터를 변경한다.
  일부는 결과를 로그로만 출력한다. 첫 실행에 전체 test를 사용하지 않는다.
- 준비 중 AuthController.java의 access/refresh 토큰 로그 출력을 발견했고, 후속 인증 검증 단계에서 제거했다.

## 준비할 접속 대상

| 항목 | 계획 | 현재 상태 |
|---|---|---|
| DB 호스트 | 127.0.0.1만 사용 | 바인딩 및 실제 연결 확인 |
| DB 포트 | 13306 | 기존 리스너 없음 확인 후 사용 |
| DB 이름 | mypetlog_integration | 생성 완료 |
| 앱 계정 | mypetlog_test | 위 DB의 SELECT/INSERT/UPDATE/DELETE만 허용 |
| 스키마 준비 계정 | mypetlog_schema | 위 DB에만 ALL PRIVILEGES, 앱 계정과 분리 |
| 스키마 | 현재 JPA 매핑과 앱 이름 규칙으로 생성 | 테이블 65개·외래키 83개 적용, validate 통과 |
| 샘플 데이터 | 새로 작성한 합성 데이터만 사용 | 인증 테스트에서 생성·정리, 다른 기능은 미준비 |

NAS·기존 DB 덤프·개인 설정의 DB 주소는 사용하지 않는다. Docker와 라이브러리 버전 변경도 이 준비 범위에 포함하지 않는다.
로컬 DB 접속·스키마 생성 후 별도 승인된 단계에서 애플리케이션 기동도 수행했다.
운영용 마이그레이션 설계는 로컬 테스트 스키마 생성과 별개다.

## 실행 순서와 완료 조건

1. 로컬 MySQL 설치 상태와 포트 충돌을 확인하고 전용 서버·DB·계정을 준비한다.
2. 현재 엔티티 기반 DDL 후보를 생성·검토하고 전용 빈 DB에만 적용한다.
   앱의 기본 validate 정책은 변경하지 않는다. create/update를 기존 DB에 적용하지 않는다.
3. API와 어드민을 각각 아래 비실동 설정으로 기동한다. `Started ...Application` 확인과 스키마 검증 성공을 기록한다.
4. 기동한 서버의 127.0.0.1 포트만 조회한다. 어드민 /login 화면과 API의 보호된 미인증 요청 응답을 확인한다.
5. 서버를 종료한 후 contextLoads 테스트만 선택 실행한다. 전체 서비스 테스트는 픽스처·assertion·정리 방법을 보강한 뒤 실행한다.

첫 완료 조건인 API·어드민 validate 기동과 두 contextLoads 테스트 성공을 충족했다.
이 결과만으로 회원가입·로그인·게시판·쇼핑·결제의 통합 동작이 검증됐다고 보고하지 않는다.
합성 사용자 인증 시나리오도 아래 결과와 같이 검증했다. FTP/OAuth/결제 실제 요청은 별도 단계에서 진행한다.

## 기동 명령 — 전용 DB 준비·접속 승인 후에만 실행

저장소 루트에서 새 PowerShell 검증 터미널을 사용한다. API와 어드민은 각각 별도 터미널에서 실행한다.
아래 포트와 DB 이름은 이번에 준비한 전용 인스턴스와 일치한다. 실행 전에 전용 DB를 시작한다.
기존 config/local.properties는 읽거나 덮어쓰지 않는다.

```powershell
Set-Location C:/lbm/Project/mypetlog_vive
$env:JAVA_HOME = 'C:/Program Files/Java/jdk-17'
$env:GRADLE_USER_HOME = Join-Path $PWD 'mypetlog-main/.gradle-user-home'

# 이 검증 터미널에서만 상속된 Spring/서비스 설정 및 JVM 옵션 제거.
# 제거한 환경을 복구하려고 값을 로그나 파일에 저장하지 말고 검증 후 터미널을 닫는다.
Get-ChildItem Env: | Where-Object {
    $_.Name -match '^(SPRING_|COM_MYPETLOG_|MYPETLOG_)' -or
    $_.Name -in @('JAVA_TOOL_OPTIONS', 'JDK_JAVA_OPTIONS', '_JAVA_OPTIONS')
} | ForEach-Object { Remove-Item -LiteralPath ("Env:" + $_.Name) }

$module = 'mypetlog-api' # 어드민 터미널에서는 mypetlog-admin
$fixture = (Resolve-Path "mypetlog-main/$module/src/test/resources/application-test.properties").Path.Replace('\', '/')
$env:SPRING_PROFILES_ACTIVE = 'test'
# 실행 JAR에는 test 리소스가 없으므로 공개 비실동 픽스처를 명시적으로 import한다.
# SPRING_CONFIG_IMPORT가 기본 import를 대체하므로 공통 기본값도 함께 명시한다.
$env:SPRING_CONFIG_IMPORT = "classpath:mypetlog-defaults.properties,file:$fixture"
$env:SPRING_DATASOURCE_URL = 'jdbc:mysql://127.0.0.1:13306/mypetlog_integration'
$env:SPRING_DATASOURCE_USERNAME = 'mypetlog_test'
$env:SPRING_JPA_HIBERNATE_DDLAUTO = 'validate'
$env:SERVER_ADDRESS = '127.0.0.1'
$env:MYPETLOG_RUN_EXTERNAL_TESTS = 'false'

# 파일 내용을 콘솔에 출력하지 않는다. 생성된 로컬 테스트 자격증명만 사용한다.
$dbCredential = Get-Content -Raw -LiteralPath 'mypetlog-main/build/local-mysql/credentials.local.json' | ConvertFrom-Json
$env:SPRING_DATASOURCE_PASSWORD = $dbCredential.app
$dbCredential = $null
try {
    & "$env:JAVA_HOME/bin/java.exe" -jar "mypetlog-main/$module/build/libs/$module-0.0.1-SNAPSHOT.jar"
} finally {
    Remove-Item Env:SPRING_DATASOURCE_PASSWORD -ErrorAction SilentlyContinue
}
```

기동 확인 후 다른 터미널에서 로컬 HTTP만 조회한다. 로그인·파일·결제 API는 호출하지 않는다.
실제 API 미인증 요청은 401, 어드민 로그인 화면은 200을 반환했다.

```powershell
curl.exe --silent --output NUL --write-out '%{http_code}' http://127.0.0.1:8082/login
curl.exe --silent --output NUL --write-out '%{http_code}' -X POST http://127.0.0.1:8081/api/integration-probe
```

두 서버를 종료한 뒤 같은 DB 환경을 준비한 검증 터미널에서 아래 테스트만 실행한다.
DB 비밀번호는 위와 같이 생성된 자격증명 파일에서 다시 설정하고 실행 후 환경변수에서 제거한다.
테스트 리소스는 각 모듈 classpath에서 자동 로드되므로 명시적 import는 제거한다.

```powershell
Remove-Item Env:SPRING_CONFIG_IMPORT -ErrorAction SilentlyContinue
Set-Location C:/lbm/Project/mypetlog_vive/mypetlog-main
./gradlew.bat --offline :mypetlog-api:test --tests 'com.mypetlog.mypetlogapi.MypetlogApiApplicationTests' :mypetlog-admin:test --tests 'com.mypetlog.mypetlogadmin.MypetlogAdminApplicationTests' --rerun-tasks
```

기록할 결과: 대상 DB 식별자(비밀번호 제외), MySQL 버전, DDL 출처, 각 앱 기동 여부,
validate 결과, 로컬 HTTP 상태 코드, 선택 테스트 수·실패 원인, 종료 및 정리 여부.
토큰·쿠키·Authorization 헤더·개인 설정 전문은 기록하거나 커밋하지 않는다.

## 이번 단계에서 수행한 검증과 한계

- 준비 단계에서는 정적 확인만 수행했고, 이번 구축 단계에서 전용 MySQL 시작·접속·DDL 적용·스키마 검증을 수행했다.
- Hibernate 6.6.22.Final과 Spring Boot의 implicit/physical 이름 규칙으로 65개 엔티티의 DDL을 오프라인 생성했다.
  CREATE TABLE 65개·외래키 83개를 확인했고 DROP/TRUNCATE/DELETE/UPDATE/INSERT/USE/CREATE DATABASE 명령은 없었다.
  새 DB의 테이블이 0개인지 확인한 뒤 DDL을 적용했다.
- DML 전용 앱 계정으로 전체 65개 엔티티의 Hibernate validate가 통과했다. 데이터 및 비밀번호를 출력하지 않았다.
- 기존 복합키 클래스 2개의 equals/hashCode 누락 경고는 남아 있다. 이번 단계에서 엔티티 코드는 변경하지 않았다.
- 생성한 DB 비밀값이 Git 후보 716개에 포함되지 않는지 대조했고, 자격증명 디렉터리는 현재 사용자만 접근하도록 설정했다.
- PowerShell 예제의 구문 확인과 별도로 전용 실행 스크립트로 JAR 기동·HTTP·contextLoads 검증을 실제 수행했다.
- 이전 단계의 설정 테스트 42개와 실행 JAR 빌드 성공은 DB 연결·스키마 호환성 검증과 구분한다.
- 검증 문서는 인증 코드·테스트와 함께 관리하며, 별도 AGENTS.md 변경과 기존 로컬 비밀 설정은 제외·보존한다.

## API·어드민 기동 및 선택 테스트 결과

2026-10-22, 기존 빌드된 API·어드민 실행 JAR를 각각 `test` 프로필로 기동했다.
상속된 Spring·서비스 환경변수와 JVM 옵션을 제거한 실행 환경에서 전용 DB 자격증명 및
모듈별 공개 테스트 픽스처만 주입했다. 개인 `config/local.properties`는 import하지 않았다.

| 검증 | 결과 |
|---|---|
| API 실행 JAR | Started MypetlogApiApplication 확인, test 프로필 및 ddl-auto=validate |
| 어드민 실행 JAR | Started MypetlogAdminApplication 확인, test 프로필 및 ddl-auto=validate |
| GET http://127.0.0.1:8082/login | HTTP 200 |
| 미인증 POST http://127.0.0.1:8081/api/integration-probe | HTTP 401 |
| MypetlogApiApplicationTests.contextLoads | 1개 통과 |
| MypetlogAdminApplicationTests.contextLoads | 1개 통과 |

선택 테스트는 `--offline --no-daemon --rerun-tasks`로 실제 재실행했으며 Gradle BUILD SUCCESSFUL을 확인했다.
설정 테스트 42개 통과는 이전 설정 검토 단계의 결과이고, 이번 선택 테스트 2개와 구분한다.
해당 기동 단계에서는 전체 서비스 테스트와 실제 로그인·FTP·OAuth·결제 요청을 수행하지 않았다.
어드민 contextLoads의 테스트용 비밀번호 해시 출력은 실제 로그인 검증을 의미하지 않는다.

검증용 Java 프로세스와 전용 MySQL 인스턴스는 종료했고, DB 데이터·로컬 자격증명은 보존했다.
해당 기동 단계에서는 애플리케이션 기능 코드·의존성 버전·개인 설정을 변경하지 않았다.
기존 deprecated/unchecked 경고 및 복합키 equals/hashCode 경고는 해결 범위에 포함하지 않았다.

원본 로그는 Git 제외 폴더 `mypetlog-main/build/verification/smoke/`에 있다.
반복 검증용 `InvokeLocalSmoke.ps1`, `InvokeLocalContextTests.ps1`도 `build/verification/`에 보존했다.
두 스크립트는 전용 포트가 이미 사용 중이면 중단하고, 직접 시작한 앱·DB만 종료한다.
후속 인증 검증의 수정·결과는 아래와 같다.

## 로컬 인증 흐름 검증 및 수정

2026-10-22, 실제 HTTP 서버·Spring Security·JPA·전용 로컬 MySQL을 사용하는
`LocalAuthenticationIntegrationTest`를 추가했다. 매 테스트마다 임의 합성 계정과 역할을 만들고,
종료 시 해당 테스트가 만든 사용자·역할·토큰만 삭제한다. 고정 ID나 실제 사용자 데이터에 의존하지 않는다.

최초 12개 테스트에서 9개가 실패했다. 정상 흐름은 동작했지만 인증 실패가 HTTP 200으로 반환됐고,
`/api/auth/me`의 user 객체에 passwordHash가 노출됐다. 인증 API에 한정해 아래와 같이 수정했다.

- AuthController의 access/refresh 토큰 로그 두 곳을 삭제했다.
- AuthController 전용 AuthExceptionHandler를 추가했다. AuthenticationException은 일반화된 401 응답,
  CustomException은 기존 ErrorCode의 상태 코드로 응답한다. 기존 success/data/message JSON 구조는 유지한다.
- LoginMeResDTO의 user 속성에만 passwordHash 직렬화 제외를 적용했다. 공통 Users 엔티티 및 다른 API 응답은 변경하지 않았다.
- 다른 API의 공통 GlobalExceptionHandler와 토큰 서명·만료·회전·쿠키 정책은 변경하지 않았다.

보강 후 인증 통합 테스트 15개가 모두 통과했다(실패·오류·건너뜀 0).

| 검증 | 결과 |
|---|---|
| 정상 로그인 → 내 정보 → refresh → logout | 통과, 저장 토큰 폐기 및 refresh 쿠키 삭제 확인 |
| 기존 일반 로그인 access 15분, remember-me access 30분·refresh 30일 | 유지 확인 |
| 잘못된 비밀번호·존재하지 않는 계정·잠금·비활성 계정 | 401 |
| 미인증 /me·누락·형식 오류 refresh | 401 |
| JWT 만료·DB refresh 만료·로그아웃 후 refresh | 401 |
| 로그아웃 후 access 재사용 | 401 |
| 만료 임박 refresh 회전과 이전 refresh 재사용 | 새 refresh 발급, 이전 refresh 401 |
| /me의 passwordHash | 응답에서 제외 |
| 발급 토큰·테스트 비밀번호의 로그 포함 여부 | 각 테스트 캡처 검사 통과, stdout JWT 형태 문자열 0개 |

기본 JWT 설정의 만료값과 AuthService에서 명시적으로 지정하는 로그인 만료값은 별개다.
이번 검증은 기존 AuthService의 동작을 유지하며 프론트 브라우저·동시 요청·실제 소셜 로그인·운영 쿠키 정책은 검증하지 않았다.
전체 서비스 테스트나 인증 외 API의 보안 검토를 완료했다는 뜻은 아니다.

테스트는 `MYPETLOG_RUN_AUTH_TESTS=true`일 때만 실행하며 DB URL이 정확히
`jdbc:mysql://127.0.0.1:13306/mypetlog_integration`인지 추가 검사한다.
기존 공개 test 픽스처와 전용 앱 DB 계정 환경을 준비한 터미널에서 선택 실행한다.

```powershell
$env:MYPETLOG_RUN_AUTH_TESTS = 'true'
try {
    ./gradlew.bat --offline --no-daemon :mypetlog-api:test --tests 'com.mypetlog.mypetlogapi.login.LocalAuthenticationIntegrationTest' --rerun-tasks
} finally {
    Remove-Item Env:MYPETLOG_RUN_AUTH_TESTS -ErrorAction SilentlyContinue
    Remove-Item Env:SPRING_DATASOURCE_PASSWORD -ErrorAction SilentlyContinue
}
```

로컬 반복 실행 스크립트는 `build/verification/InvokeLocalAuthenticationTests.ps1`,
로그는 `build/verification/smoke/auth-tests.log`에 있다. 비밀값이나 전체 HTTP 응답을 콘솔에 출력하지 않는다.
합성 사용자·역할·토큰이 모두 0개 남았음을 확인했고 API JAR 재빌드도 통과했다.
수정 후 API JAR를 재빌드해 두 앱의 validate 기동과 HTTP 200/401도 다시 확인했다.
별도 AGENTS.md 변경과 로컬 비밀 설정은 인증 변경 커밋에 포함하지 않는다.

## 로컬 인스턴스 파일 및 시작·종료

인스턴스 파일은 `mypetlog-main/build/local-mysql/`에 있고 Git에서 제외된다.
데이터, 설정, 클라이언트 접속 파일과 임의 생성한 자격증명을 포함하므로 내용을 공유하지 않는다.
기존 `config/local.properties`는 수정하지 않았다. 구축 완료 후 전용 인스턴스는 정상 종료했다.
`build/` 아래의 폐기 가능한 DB이므로 Gradle clean 등으로 삭제하기 전에는 반드시 인스턴스를 종료한다.

다음 단계에서 시작할 때 초기화나 bootstrap SQL을 다시 실행하지 않는다.

```powershell
$instance = 'C:/lbm/Project/mypetlog_vive/mypetlog-main/build/local-mysql'
$mysqlBin = 'C:/Program Files/MySQL/MySQL Server 8.0/bin'
Start-Process -FilePath "$mysqlBin/mysqld.exe" -ArgumentList "--defaults-file=`"$instance/my.ini`"" -WindowStyle Hidden
# 검증이 끝나면 전용 control 계정으로 이 인스턴스만 종료한다.
& "$mysqlBin/mysqladmin.exe" "--defaults-file=$instance/control-client.cnf" shutdown
```

로컬 작업용 DDL·검증 도구도 Git 제외 폴더에 보존했다.
`build/verification/local-schema.sql`, `SchemaPreparation.java`, `schema-preparation.init.gradle`이다.
애플리케이션을 기동하지 않고 같은 스키마 검증을 반복하려면 전용 MySQL을 시작한 뒤 아래 명령을 사용한다.

```powershell
Set-Location C:/lbm/Project/mypetlog_vive/mypetlog-main
$env:JAVA_HOME = 'C:/Program Files/Java/jdk-17'
$env:GRADLE_USER_HOME = Join-Path $PWD '.gradle-user-home'
./gradlew.bat --offline --no-daemon -I build/verification/schema-preparation.init.gradle :mypetlog-api:validateLocalSchema
```
