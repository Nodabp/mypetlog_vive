# 로컬 DB 실행·통합 검증 준비

2026-10-22 갱신, 설정 통합 기준 커밋 6ec643f. 로컬 DB 구축, Hibernate 스키마 검증,
API·어드민 실행 JAR 기동·로컬 HTTP 조회·contextLoads 검증을 완료했다.
이어 로컬 인증 HTTP 통합 검증과 승인된 인증 응답 오류 수정을 수행했다.
이후 고객 가입·인증 화면 보완과 로컬 브라우저 검증을 수행했다. 최신 결과는
아래 「고객 인증 화면–API 연동 보완 및 브라우저 검증」 절에 기록했다.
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

## 고객 인증 화면–API 연동 보완 및 브라우저 검증

2026-10-22, `cf368a27` 이후 기존 Local 폴더에서 수행했다. 시작 시 미커밋 변경은
AGENTS.md뿐이었으며 해당 변경과 개인 설정·전용 DB 데이터 디렉터리를 보존했다.
이 절은 앞의 백엔드 인증 테스트 15개 결과와 별개인 추가 검증이다.

### 변경 내용

- 기본 Axios 클라이언트의 인증 처리를 실제 호출 경로에 연결했다. 설정된 API origin과
  `/api/` 경로에만 access를 주입한다. 401은 갱신 후 한 번만 재시도하며, 진행 중인 갱신은 공유한다.
  로그인·회원가입·갱신·로그아웃은 자동 재시도에서 제외한다.
- 갱신에는 재귀 인터셉터가 없는 전용 transport를 사용하고 JSON Content-Type과
  withCredentials를 명시한다. 성공 시 새 access와 기존 remember-me 저장 위치를 유지하고,
  실패하면 사용자와 양쪽 저장소의 인증 상태를 지운다.
- 로그인 직후 새 access를 저장하지 않던 불필요한 갱신을 제거했다. 앱 시작 시 인증 복구를
  마친 뒤 화면을 표시하고, 새로고침에서도 sessionStorage를 유지한다.
- 사용자 저장 위치를 전환할 때 반대 저장소의 사용자 정보를 지운다. 일반 가입·로그인·복구·로그아웃의
  폼/응답/오류 객체 로그를 제거하고 중복 제출을 방지한다.
- 필수 약관 동의 없이 가입 화면을 직접 열면 약관 화면으로 안내한다. 미선택 상태의 약관 이동을
  버튼에서 차단하고, 약관을 배열로 전달한다. 주소를 입력하지 않았으면 빈 주소 객체 대신 null을 보낸다.
- 가입 요청에 Bean Validation과 서버 필수 약관 검증을 적용했다. 가입 컨트롤러에 한정해
  잘못된 입력은 400, 중복 이메일은 409로 반환한다. 응답에 거절된 입력값을 포함하지 않는다.
  실패 메시지는 오류 알림으로 표시한다. 공통 예외 처리기는 바꾸지 않았다.
- 브라우저에서 만료 access와 기존 세션을 함께 보냈을 때 `/me`가 세션 principal로 200을
  반환하는 문제를 발견했다. JWT 필터는 명시적으로 보낸 만료·폐기·저장소에 없는 bearer를
  401로 거부하도록 수정했다. 토큰 없이 사용하는 OAuth 세션 경로는 변경하지 않았다.
- 서버 로그아웃에 실패하면 완료된 것으로 홈에 보내지 않고 재시도 안내를 표시한다.

### 실제 수행한 검증

| 구분 | 결과 |
|---|---|
| 프론트 build / lint | 빌드 성공, 린트 오류 0·경고 34. 기존 번들 크기 경고는 남음 |
| 프론트 `npm.cmd run test:auth` | 6개 통과: 갱신 저장·remember-me, 중복 401의 갱신 공유, 갱신 실패 정리, 재시도 상한, 로그인 실패 제외, 타 origin 제외 |
| `LocalAuthenticationIntegrationTest` | 16개 통과: 기존 15개 + 인증된 세션이 있어도 만료 bearer 401 회귀 검증 |
| `LocalSignupIntegrationTest` | 8개 통과: 가입→로그인→내 정보, 주소·약관·해시 저장, 중복 이메일, 빈 비밀번호, 이메일 형식, 누락·거부·형식 오류·중복 약관 |
| API 실행 JAR | 수정 후 bootJar 성공, test 프로필·전용 DB·validate로 재기동 |

HTTP 통합 테스트는 여전히 opt-in이며 정확히 `127.0.0.1:13306/mypetlog_integration`만 허용한다.
기존 인증 테스트는 실제 HTTP를 사용하며, 추가한 세션 우회 회귀 케이스는 같은 Spring 컨텍스트의
MockMvc에 인증된 MockHttpSession을 주입한다. 토큰이 포함된 MockMvc 요청 출력은 껐다.
가입 테스트는 필요한 USER 역할이 없을 때만 만들고 자신이 만든 역할과 합성 계정만 정리한다.

실제 브라우저에서는 `http://127.0.0.1:5173` 고객 앱과 `http://127.0.0.1:8081` API를 사용했다.
검증용 Vite 서버는 개인 `.env`를 읽지 않고 API 주소를 로컬로 고정했다. CSP로 외부 스크립트,
이미지·프레임·연결을 차단해 상담 위젯·주소 검색·외부 서비스에 접속하지 않았다.

| 브라우저 시나리오 | 결과 |
|---|---|
| `/signup` 직접 접근·필수 약관 미선택 | 가입 차단·약관 안내, 계속하기 비활성 |
| 필수 약관만 선택 → 가입 | 합성 계정 생성, 로그인 화면과 성공 알림 확인 |
| 비밀번호 확인 불일치 | 가입 버튼 비활성 |
| 중복 이메일 가입 | 가입 화면 유지·중복 이메일 오류 알림 |
| 잘못된 비밀번호 로그인 | 로그인 화면 유지·오류 알림 |
| 일반 로그인·내 정보·새로고침 | 합성 사용자 표시, sessionStorage 유지 |
| remember-me 로그인·새로고침 | localStorage 사용, 반대 저장소에 사용자·access 없음 |
| 만료 access → 내 정보 | 401 → refresh → 재시도 200, 유효한 새 access 저장 |
| 만료 access 상태로 앱 재진입 | 갱신·내 정보 복구 후 합성 사용자 표시 |
| remember-me의 만료 access 갱신 | 갱신 후 localStorage와 remember-me 유지 |
| DB의 합성 refresh 만료 후 요청 | 갱신 실패, 사용자·access가 양쪽 저장소에서 제거됨 |
| 고객 메뉴 로그아웃 | 홈의 로그인 링크 복구, 양쪽 저장소 정리, 후속 refresh 거부 |
| 검증용 API 종료 후 메뉴 로그아웃 | 실패 안내와 재시도 버튼, 성공으로 처리하지 않음 |

만료 테스트는 15분을 기다리는 대신 Git 제외된 로컬 검증 페이지에서 공개 test 서명 키로
이미 만료된 합성 access를 만들어 같은 프론트 인증 모듈에 저장했다. 쿠키 refresh와 `/me`는
실제 API·DB를 사용했다. 갱신 실패는 이번 합성 계정 한 개의 DB refresh 만료 시각만 조정했다.
제품 코드에 테스트용 토큰 발급 경로나 만료 조작 기능을 추가하지 않았다.

브라우저 로그 44개와 마지막 API 기동 로그에서 JWT 형태 문자열 0개, 합성 비밀번호 미포함을
확인했다. 통합 테스트도 각 실행의 토큰·비밀번호가 캡처 로그에 없는지 검사했다.
브라우저 검증 계정은 실행별로 생성·정리했고 종료 시 해당 계정 0개를 확인했다.
직접 기동한 API·Vite·전용 MySQL을 종료했으며 기존 MySQL80·MariaDB 서비스는 사용하지 않았다.

로컬 반복 도구는 `build/verification/InvokeLocalCustomerAuthTests.ps1`,
`InvokeLocalCustomerBrowser.ps1`, `customer-browser-server.mjs`, `customer-auth-harness.html`이다.
검증 화면은 `build/verification/smoke/customer-auth-refresh.jpg`,
`customer-auth-refresh-failure.jpg`, `customer-logout-failure.jpg`에 보존했다.
도구·화면·실행 식별자는 Git 제외 대상이다. 실제 자격증명·토큰·쿠키 값은 문서에 기록하지 않는다.

### 남은 검증과 한계

- 프론트의 갱신 공유는 대역 테스트로 확인했다. 실제 동시 인증·로그아웃·다중 탭 경쟁과
  운영 쿠키 정책, 브라우저 전체 종료 후 복구는 검증하지 않았다.
- 내 정보는 인증 API `/me`와 고객 헤더 표시를 확인했다. 마이페이지 전체·개인정보 수정,
  반려동물·게시판·쇼핑·주문의 전체 흐름은 별도 검증 대상이다.
- 주소 검색 외부 서비스는 차단했다. 주소 저장 자체는 합성 주소를 사용하는 HTTP 테스트로 확인했다.
- 실제 FTP·OAuth·결제, NAS·운영 DB, 어드민 기능 전체와 인증 외 API의 보안 검토는 수행하지 않았다.
- 서비스 의존성 버전·Docker·Redis·N+1·스키마 정책은 변경하지 않았다. 소셜 로그인 전용 화면은
  이번 수정·실행 검증 대상이 아니다.

## 고객 내 정보 화면·수정 API 검증

2026-10-22, 고객 인증 검증 다음으로 마이페이지 기본 정보와 수정 화면을 보완했다.
기존 미커밋 변경과 로컬 설정은 보존했다. 커밋·푸시는 수행하지 않았다.

### 변경과 확인 결과

- `updateUser`는 `{user, headers, withCredentials}`를 JSON 본문으로 보내던 오류를 수정했다.
  사용자 필드는 본문 최상위에, 헤더·쿠키 옵션은 Axios 설정에 보낸다. 논리적 실패 응답도 거부한다.
- 수정 화면은 저장 후 `/api/auth/me`를 다시 읽어 Zustand 및 기존 remember-me 저장소를 갱신한다.
  저장 실패와 저장 후 재조회 실패를 구분하고, 공백 닉네임·전화번호 형식을 검사하며 중복 제출을 막는다.
- 기본 배송지가 없는 계정은 주소 필드를 요청에서 빼고 기본 정보만 저장한다.
  배송지 로딩 실패는 재시도 안내와 저장 비활성 상태로 표시한다. 선택 생년월일의 빈 문자열은 삭제로 처리한다.
- 상세 주소는 첫 쉼표 뒤 전체를 보존하고, 마이페이지 전화번호는 첫 배송지가 아닌 기본 배송지에서 읽는다.
  기본 배송지·활동 정보가 없을 때의 표시와 인증 없는 마이페이지 접근을 보완했다.
- `MemberOwnership`으로 로그인 사용자와 요청 userId를 대조한다. 정보 PUT, 주소 목록·기본 주소 GET,
  주소 추가·삭제·기본 설정, 프로필 파일 업로드·삭제에 적용했다. 인증 없는 주소 조회는 401,
  다른 userId는 403이며, 본인 userId에 다른 사용자 addressId를 붙인 요청도 거부된다.
- 해당 정보 컨트롤러들에 한정해 입력 오류와 날짜 형식 오류를 400, 소유권·주소 오류를
  해당 상태 코드로 반환한다. 공통 예외 처리기는 유지한다. 실패한 수정 트랜잭션은 되돌린다.
- 수정 화면 및 마이페이지 조회의 응답·오류 객체 로그를 제거했다. 프로필 업로드의 응답 문자열은
  `ApiResponse.data`에서 확인하고, 업로드 전 기존 파일을 먼저 삭제하지 않는다.

| 검증 | 결과 |
|---|---|
| `LocalUserInfoIntegrationTest` | 14개 통과, 실패·오류·건너뜀 0 |
| 기존 인증·가입 회귀 테스트 | 인증 16개 + 가입 8개 통과 |
| 프론트 인증·정보 API 대역 테스트 | 8개 통과. 기존 6개 + 평평한 수정 본문·설정 분리·논리적 실패 처리 |
| 프론트·API JAR 빌드 | 성공 |
| 프론트 린트 | 오류 0, 경고 33. 기존 번들 크기 경고는 남음 |

새 HTTP 테스트는 전용 로컬 DB의 두 합성 계정·각자의 주소·역할을 만들고 정리한다.
정상 수정 후 `/me`·주소 재조회, 다른 사용자 조회/수정 차단, 미인증 요청, 잘못된 본문·닉네임·날짜·전화번호,
선택 날짜 삭제, 주소 없는 기본 수정, 주소 오류 시 닉네임 변경 롤백을 확인했다.
프로필 파일의 타인 요청 거부는 파일 서비스를 대역 처리해 FTP에 접속하지 않고 검증했다.
토큰·비밀번호의 테스트 로그 미포함도 확인했다.

실제 브라우저는 이전과 같은 로컬 전용 주소와 외부 요청 차단 CSP를 사용했다.

| 브라우저 시나리오 | 결과 |
|---|---|
| 미인증 `/mypage` | 로그인 화면 이동 |
| 비기본 주소가 먼저 있는 합성 계정 조회 | 두 번째인 기본 배송지의 주소·전화번호 표시 |
| 닉네임·생년월일·전화번호·상세 주소 수정 | 저장 성공, 헤더 사용자 갱신, 마이페이지 재조회·새로고침 후 유지 |
| 공백 닉네임·잘못된 전화번호 | 저장 차단·오류 안내 |
| 타인 userId의 수정 URL | 본인 정보만 수정 가능하다는 안내, 편집 화면 차단 |
| 기본 배송지가 없는 별도 계정 | 주소 등록 안내, 닉네임 저장과 선택 생년월일 삭제 성공·새로고침 후 유지 |
| 검증 API 종료 후 저장 | 오류 안내, 기존 저장된 사용자 상태 유지, 성공으로 표시하지 않음 |
| API 종료 후 수정 화면 재진입 | 주소 로딩 실패·재시도 안내, 저장 비활성 |

별도 SQL 읽기 확인으로 수정된 기본 정보·기본 배송지와 비기본 배송지 보존을 각각 확인했다.
브라우저 로그 35개 및 API 기동 로그에서 JWT 형태 문자열과 합성 비밀번호가 발견되지 않았다.
작업 중 중단으로 남은 합성 계정은 실행 기록의 ID와 이메일을 함께 대조해 정리했다.
최종적으로 이번 계정 0개와 13306·8081·5173 리스너 0개를 확인했다. DB 파일은 보존했다.

반복 도구는 Git 제외된 `build/verification/InvokeLocalUserInfoTests.ps1`,
`InvokeLocalUserInfoBrowser.ps1`이다. 검증 화면은 `build/verification/smoke/user-info-updated.jpg`,
`user-info-save-failure.jpg`에 보존했다.

### 이 단계의 한계

- 실제 FTP 업로드·삭제 및 기존 파일 정리, 이미지와 기본 정보 저장의 원자적 처리·실패 복구는 미검증이다.
  외부 주소 검색도 차단했으며 합성 주소의 기존 값·연락처·상세 주소 저장을 확인했다.
- 마이페이지 활동 목록은 빈 합성 데이터에서 화면이 표시되는 수준을 확인했다.
  반려동물·게시판·쇼핑 CRUD 전체를 검증한 결과는 아니다.
- 회원 탈퇴, 이메일·비밀번호 변경, 소셜 연동 및 다른 개인정보 API의 전체 권한 검토는 이 단계에 포함하지 않았다.
- 사용자 소유권은 이번에 명시한 API들에 적용했다. 전체 서비스의 보안 검토 완료를 의미하지 않는다.

## 배송지 관리 화면–API 검증

2026-10-22, 등록·목록·기본 배송지 변경·삭제 화면과 API를 보완하고 로컬 검증했다.

### 변경

- 배송지 등록에 수령인·전화번호·주소·5자리 우편번호·길이 검증을 적용했다.
  서버는 `@Valid`를 적용하고, 입력 오류를 400으로 반환한다.
- 기본 배송지가 없는 계정의 새 배송지는 자동으로 기본 지정한다. 추가 등록의 기본 지정 옵션을
  화면에 제공하며, 선택하지 않으면 기존 기본 배송지를 보존한다. null 기본 지정 플래그도 안전하게 처리한다.
- 이미 기본인 배송지에 PATCH를 반복하면 일괄 해제 쿼리만 반영되어 기본값이 사라질 수 있던 문제를
  수정했다. 이미 기본이면 그대로 성공 반환한다.
- 기본 배송지 삭제는 기존 화면의 비활성 정책과 맞춰 서버에서도 400으로 거부한다.
  다른 배송지를 기본으로 바꾼 뒤 이전 배송지를 삭제할 수 있다.
- 주소 API 모듈은 HTTP 200의 `success:false`도 거부하고, 목록은 배열인지 검사한다.
  화면은 변경 후 서버 목록을 다시 읽고 기본 배송지를 먼저 정렬한다. 중복 제출·중복 변경을 막는다.
- 목록의 로딩·빈 결과·실패를 구분하고 재시도를 제공한다. 등록·변경 실패는 성공으로 표시하거나
  목록에서 제거하지 않는다. 변경 성공 후 재조회만 실패한 경우도 별도로 안내한다.
- 미인증 화면 접근은 로그인으로 이동하고, 다른 userId의 배송지 URL은 차단한다.
  이전 단계에서 추가한 API 소유권 검사는 유지했다. 오류 객체의 콘솔 출력은 제거했다.

### 검증 결과

| 구분 | 결과 |
|---|---|
| `LocalUserInfoIntegrationTest` | 기존 14개 + 배송지 10개 = 24개 통과 |
| 인증·가입 회귀 테스트 | 16개 + 8개 통과. 백엔드 합계 48개, 실패·오류·건너뜀 0 |
| 프론트 대역 테스트 | 기존 8개 + 배송지 실패·응답 형식·소유권 파라미터 검사 3개 = 11개 통과 |
| 프론트·API JAR 빌드 | 성공 |
| 프론트 린트 | 오류 0, 경고 29. 기존 번들 크기 경고는 남음 |

추가 HTTP 테스트는 첫 배송지 자동 기본 지정, 추가 등록 시 기본값 보존, 명시적 기본 지정 등록,
null 플래그, 반복 PATCH, 기본 변경 후 이전 주소 삭제·삭제 후 재조회·재삭제 404,
기본 배송지 삭제 400, 잘못된 입력의 기존 기본값 보존, 다른 사용자 addressId 차단,
미인증 변경 거부를 확인했다. 기존 테스트의 타인 등록 요청도 유효한 배송지 본문으로 보강했다.

실제 브라우저에서 다음을 확인했다.

| 시나리오 | 결과 |
|---|---|
| 미인증 목록 접근·배송지 없는 계정 | 로그인 이동·빈 목록 표시 |
| 필수값 없는 등록 | 오류 안내, 제출 차단 |
| 첫 주소 A 등록, 기본 옵션 미선택 | 자동 기본 지정, 기본 설정·삭제 버튼 비활성 |
| 주소 B 추가, 기본 옵션 미선택 | 기존 A 기본 유지 |
| B를 기본으로 변경·새로고침 | B 기본 유지·목록 최상단 정렬 |
| 주소 C를 기본 지정해 등록 | C만 기본 지정 |
| A 삭제 취소 후 확정 | 취소 시 유지, 확정 시 서버 재조회·새로고침 후 제외 |
| 마이페이지 재조회 | C의 주소와 전화번호 반영 |
| 다른 userId의 배송지 URL | 본인 배송지만 조회 가능하다는 안내 |
| API 종료 후 기본 변경·삭제 | 실패 안내, 기존 기본 표시·목록 보존 |
| API 종료 후 등록 | 오류 안내, 입력 유지·성공 이동 없음 |
| API 종료 후 목록 재진입 | 빈 결과와 구분된 실패·재시도 안내 |

주소 검색은 실제 외부 서비스를 호출하지 않았다. Git 제외된 로컬 Vite 검증 서버가
`window.daum.Postcode`에 고정 합성 응답을 제공했다. 제품의 주소 검색 콜백·폼 상태·API 저장을
검증한 것이며 실제 주소 검색 서비스 성공을 의미하지 않는다. CSP 외부 요청 차단과 개인 `.env` 제외는 유지했다.

별도 SQL 읽기 확인에서 삭제 후 본인 배송지 2개·기본 지정 1개와 다른 합성 계정의 배송지 보존을 확인했다.
브라우저 로그 20개와 API 기동 로그에서 JWT 형태 문자열 0개·합성 비밀번호 미포함을 확인했다.
이번 합성 계정은 종료 시 0개를 확인했고 직접 기동한 API·프론트·전용 MySQL을 종료했다.
기존 서비스·DB·개인 설정은 변경하지 않았다. Git 커밋·푸시는 수행하지 않았다.

반복 HTTP 검증은 기존 `build/verification/InvokeLocalUserInfoTests.ps1`,
브라우저 준비는 `InvokeLocalAddressBrowser.ps1`를 사용했다.
화면 기록은 `build/verification/smoke/address-default-delete.jpg`, `address-load-failure.jpg`다.
도구·화면·합성 실행 식별자는 Git 제외 대상이다.

동시 주소 변경의 경쟁 조건, 기존에 기본 배송지가 중복된 데이터의 복구, 실제 주소 검색,
주문·결제에서의 주소 선택까지 검증한 결과는 아니다. 실제 FTP·OAuth·결제와 운영 쿠키 정책은 여전히 미검증이다.

## 로컬 인스턴스 파일 및 시작·종료

아래는 기존 MySQL 8.0 인스턴스 기록이다. 이후 새 MySQL 8.4 환경·자동 준비·파이프라인 검증은
[후속 보고서](MYSQL84_PIPELINE_VERIFICATION_2026-10-27.md)를 참고한다.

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
