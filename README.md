# MyPetLog

고객 프론트(`mypetlog_customer-main`)와 백엔드·어드민(`mypetlog-main`)을 함께 관리합니다.
작업 절차는 `AGENTS.md`를 따릅니다.

## 로컬 설정

프로젝트 도구 버전은 `config/toolchain.json`에 고정돼 있습니다. Windows x64에서는
`./scripts/verification/InstallToolchain.ps1`로 SHA256 검증된 Node 26.13.1·npm 11.20.0·
Microsoft JDK 25.0.5.0.2를 Git 제외 `.tools`에 준비할 수 있습니다.
Gradle Wrapper는 9.9.1입니다. 설정·의존성·DB 검증 실행은 [검증 도구 안내](scripts/verification/README.md)를 참고하세요.
백엔드는 Spring Boot 4.1.2·Jackson 3 조합이며 주요 버전은 `mypetlog-main/gradle.properties`에서 관리합니다.
QueryDSL은 `io.github.openfeign.querydsl` 7.7 배포판을 사용합니다.
최신 기반 전환과 검증 결과는 [의존성 업데이트 기록](docs/DEPENDENCY_UPDATE_RESULTS_2026-11-14.md)에 있습니다.
이전 5.6.1 보안 전환의 배경은 [QueryDSL 보안 검토](docs/QUERYDSL_SECURITY_REVIEW_2026-10-27.md)에 있습니다.
개인 설정 없이 새 MySQL 8.4 DB부터 전체 검증·백업 복구를 실행하려면
`./scripts/verification/InvokeVerificationPipeline.ps1`을 사용합니다. [실행 조건과 범위](scripts/verification/README.md)를 확인하세요.

- 백엔드의 실제 설정: 루트 `config/local.properties` (Git 제외, JAR 미포함).
- 백엔드 예제: `config/local.properties.example`.
- 프론트의 실제 설정: `mypetlog_customer-main/.env` 또는 `.env.local` (Git 제외).
- 프론트 예제: `mypetlog_customer-main/.env.example`.

기존 환경에서는 분리된 실제 설정을 그대로 사용합니다. 새 환경에서만 아래처럼 복사합니다.
기존 파일을 덮어쓰지 마세요.

```powershell
# 프로젝트 루트에서, 실제 파일이 없는 경우에만 실행
Copy-Item config/local.properties.example config/local.properties
Copy-Item mypetlog_customer-main/.env.example mypetlog_customer-main/.env.local
```

DB 계정과 외부 서비스 개발용 설정을 입력한 후 실행합니다.
현재 분리된 로컬 파일은 기존 NAS 접속 설정을 유지합니다. Docker DB 전환은 아직 수행하지 않았습니다.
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
`local`을 사용합니다. `local`에서만 `config/local.properties`를 읽으며 해당 파일이 필요합니다.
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
