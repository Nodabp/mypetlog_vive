# MyPetLog

고객 프론트(`mypetlog_customer-main`)와 백엔드·어드민(`mypetlog-main`)을 함께 관리합니다.
작업 절차는 `AGENTS.md`를 따릅니다.

## 로컬 설정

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

Java 17이 필요합니다. 아래 명령은 프로젝트 루트에서 실행합니다.

```powershell
./mypetlog-main/gradlew.bat -p mypetlog-main :mypetlog-api:bootRun
# 별도 터미널
./mypetlog-main/gradlew.bat -p mypetlog-main :mypetlog-admin:bootRun
```

`bootRun`은 작업 디렉터리를 프로젝트 루트로 맞춰 `config/local.properties`를 읽습니다.
IDE나 JAR를 다른 디렉터리에서 실행한다면 `MYPETLOG_LOCAL_CONFIG` 환경변수에 실제 파일의
절대 경로를 지정하세요. Windows에서는 `C:/.../config/local.properties`처럼 슬래시를 사용할 수 있습니다.

백엔드는 공통 기본 설정을 먼저, 외부 로컬 파일을 나중에 가져옵니다.
운영에서는 로컬 파일을 배포하지 않고 환경변수로 설정합니다. 환경변수 이름은
`mypetlog-main/config/application-common.properties`의 `${...}` 참조를 확인하세요.
선택한 로컬 파일의 프로퍼티는 해당 환경변수 참조를 덮어쓰므로,
파일과 별칭 환경변수를 동시에 사용하면서 별칭이 파일보다 우선한다고 가정하지 마세요.

## Git 추적 기준

소스, 테스트, 빌드 설정, 잠금 파일, Gradle Wrapper JAR, 문서와 값이 비어 있는 설정 예제는 추적합니다.
실제 개인 설정, 빌드 결과, 캐시, 로그, 개인 IDE 설정과 인증서 개인키는 제외합니다.
기존 `config/users.properties` 방식은 외부 `config/local.properties` 방식으로 대체되었습니다.

상세 실행 진단: `docs/PROJECT_DIAGNOSIS.md`.
