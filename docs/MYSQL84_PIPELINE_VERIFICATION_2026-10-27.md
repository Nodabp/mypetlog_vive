# MySQL 8.4 검증 환경·연속 파이프라인

이후 GitHub CI 구성과 개인 파일·기존 캐시 없는 소스 복사본 재현은 [후속 기록](CI_REPRO_VERIFICATION_2026-11-03.md)에 있다.

2026-10-27, `C:/lbm/Project/mypetlog_vive`에서 현재 채팅·모델을 유지했다.
기존 미커밋 변경·로컬 비밀 설정·8.0 데이터 디렉터리·공용 설치·서비스·AGENTS.md를 보존했다.
커밋·푸시·원격 CI 실행·운영 DB 이전은 수행하지 않았다.

## 구현

- `config/mysql-verification.json`: 공식 MySQL 8.4.13 Windows x64 ZIP, SHA256 및 공식 MD5 고정.
- `InstallMySql.ps1`: 프로젝트 `.tools`에만 설치하고 SHA256·실행 파일 버전 확인.
- `GenerateSchema.java`, `schema.init.gradle`: Boot 4·Hibernate 7의 현재 엔티티에서 JDBC 연결 없이 DDL 생성.
- `PrepareVerificationDb.ps1`: build 아래 새 폴더만 허용, 기존 경로 거부, 현재 사용자·SYSTEM으로 ACL 제한.
  임의 인증정보·65개 엔티티의 새 스키마·DB 한정 DML 앱 계정·서버 종료 계정을 준비한다.
  비밀번호는 명령행에 전달하지 않고 개인 클라이언트 파일로 접속한다. 초기화 SQL은 종료 시 제거한다.
- `InvokeVerification.ps1`: portable MySQL 메타데이터가 있으면 8.4를 기본 선택하고 실제 서버·바이너리 버전 일치를 확인한다.
  기존 `validate`를 유지하고 서버 버전을 결과 JSON에 기록한다.
- `VerifyDbRestore.ps1`: 전용 새 인스턴스만 시작해 논리 백업을 새 이름의 스키마에 복원한다.
  테이블·열·인덱스·외래키·행 수와 한글·소수·마이크로초 날짜·NULL·바이너리 합성 값을 비교한다.
- `InvokeVerificationPipeline.ps1`: portable 도구, npm 잠금 재설치, portable DB, 새 스키마,
  All 검증과 백업·복구를 한 명령으로 실행한다. 실행마다 새 인스턴스를 준비한다.

공식 다운로드 페이지에서 8.4.13 LTS와 MD5를 확인했다. HTTPS로 받은 ZIP이 공식 MD5와 일치한 뒤
SHA256 `e9cd98b1d23f122987b1afca26ad942efec5891481103d48ae3cde237fa3ea54`를 계산·고정했다.
GPG 서명 검증을 수행한 것으로 보고하지 않는다.
[공식 다운로드](https://dev.mysql.com/downloads/mysql/8.4.html),
[8.4 릴리스 기록](https://dev.mysql.com/doc/relnotes/mysql/8.4/en/),
[공식 데이터 디렉터리 초기화 안내](https://dev.mysql.com/doc/refman/8.4/en/data-directory-initialization.html).

## 실행 방법

Windows x64·PowerShell 7에서 프로젝트 루트 기준:

```powershell
./scripts/verification/InvokeVerificationPipeline.ps1
```

새 환경에는 다운로드 네트워크가 필요하다. 기존 개인 설정·DB는 필요하지 않다.
실행 조건·개별 명령·결과 경로는 [검증 도구 안내](../scripts/verification/README.md)에 있다.
인스턴스 폴더는 계정 파일·DB·덤프를 포함하므로 전체 폴더를 원격 아티팩트로 올리지 않는다.

## 실제 검증과 수정 기록

첫 새 8.4 인스턴스 `build/local-mysql84/`의 스키마 65개 생성·서버 종료가 성공했다.
`build/verification/runs/20261027-131943-058/`에서 실제 DB 통합 테스트 68개,
API·어드민 Hibernate validate·JAR 기동, 로그인 200·미인증 POST 401·OpenAPI 200·nosniff 확인을 통과했다.

첫 복구 실행 `local-mysql84/restore-runs/20261027-132153-322/`은 PowerShell의 행 수 출력 비교 문제로 실패했다.
양쪽 결과를 문자열로 정규화한 뒤 `20261027-132225-263/`에서 구조·행 수·합성 값 비교가 통과했다.
두 번째 실행의 67개 테이블은 원래 65개와 두 실행에서 추가된 검증 전용 합성 테이블 두 개다.

두 번째 새 인스턴스 `build/local-mysql84-repro/`도 스키마 생성은 성공했지만,
준비 직후 복구를 연속 실행한 `restore-runs/20261027-132332-107/`에서 서버 기동이 실패했다.
종료 명령이 반환됐어도 직전 mysqld가 완전히 종료되기 전 데이터 파일 잠금이 남은 것이 로그에서 확인됐다.
준비·검증·복구 도구 모두 종료 명령 후 직접 시작한 프로세스의 종료를 최대 30초 기다리도록 수정했다.
타임아웃·종료 실패를 성공으로 처리하지 않는다. 다른 서비스의 프로세스를 중지하지 않는다.

기존 인스턴스 경로를 준비 명령에 전달하면 새 초기화를 거부하고 기존 my.ini 해시가 변하지 않는 것도 확인했다.

## 최종 연속 파이프라인 결과

`InvokeVerificationPipeline.ps1`을 실제 실행해 다음 전 과정을 한 번에 통과했다.

| 검증 | 결과 |
|---|---|
| portable Node·JDK·MySQL 설치/무결성·버전 | 통과 |
| npm ci --ignore-scripts | 잠금 재설치 성공, audit 매칭 0; ESLint 9 지원 종료 경고 유지 |
| 새 MySQL 8.4.13 스키마 | 기존 DB 재사용 없이 엔티티 65개의 테이블 생성 |
| 프론트 테스트 | 15개 통과 |
| 기본 백엔드 테스트 | 67개 통과 |
| 8.4 DB 통합 테스트 | 68개 통과 |
| 선택 테스트 합계 | 150개; 실패·오류·건너뜀 0 |
| 프론트·API·어드민 빌드 | 성공 |
| 실제 JAR 기동·Hibernate validate | API·어드민 성공 |
| HTTP 스모크 | 로그인 200, API 미인증 POST 401, OpenAPI 200·3.1.0, nosniff 확인 |
| 논리 백업·새 스키마 복원 | 66개 테이블 구조·행 수 일치; 실제 엔티티 65개 + 검증 전용 1개 |
| 합성 값 2행 | 한글·정밀 소수·마이크로초 시간·NULL·빈 문자열·바이너리 일치 |
| 초기화 비밀 SQL | 삭제 확인 |
| 최종 로그·JUnit·요약 40개 | 해당 인스턴스 자격증명 값·JWT 형태 매칭 0 |
| 종료 후 검증 포트 13306·8081·8082·5173 | 리스너 0 |
| PowerShell 구문·Git diff 공백 검사 | 통과 |

Git 제외 산출물:

- `build/verification/pipelines/20261027-132423-840/`: 6단계 전체 성공 요약·npm 설치 로그.
- `build/verification/runs/20261027-132508-299/`: All 성공·백엔드 JUnit 135개·실제 MySQL 8.4.13 기록.
- `build/pipeline-mysql84/20261027-132423-840/`: 새 DB·개인 접속 파일·생성 DDL.
- 위 새 인스턴스의 `restore-runs/20261027-132819-796/`: 백업 덤프·SHA256·복구 비교 성공 요약.

기존 lint 경고 29개·큰 번들·Java deprecated/unchecked·Gradle 9 비호환 경고는 남는다.
기존 Gradle 캐시와 현재 작업 폴더에서 실행했으므로 완전히 빈 캐시의 깨끗한 원격 체크아웃 검증과 구분한다.

## 범위와 다음 작업

이번 검증은 현재 엔티티로 새 DB를 만들고 선택한 합성 시나리오를 실행하는 작업이다.
기존 8.0·운영/NAS DB를 8.4로 이전한 결과가 아니다. 기존 데이터의 정합성·권한·저장 루틴·외부 시스템 호환성은 별도 검증해야 한다.
복구 검증의 비어 있지 않은 값 비교는 검증용 합성 테이블에 한정된다. 실제 운영 데이터 전체 값을 비교한 것은 아니다.
DDL 생성은 현재 매핑과의 일치를 확인하지만 버전별 운영 스키마 마이그레이션을 대체하지 않는다.

다음은 Windows 기반 원격 CI에 이 명령을 연결하고, 개인 파일 없는 깨끗한 체크아웃에서 네트워크 설치부터
전체 검증까지 실행하는 것이다. 원격 실행·로그 공개·아티팩트 범위는 실제 CI 구성에서 확인해야 한다.
그 뒤 어드민 권한·CSRF 및 전체 인증된 업무 흐름, 실제 OAuth·FTP·결제 연동을 검증한다.
