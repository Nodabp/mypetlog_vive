# 로컬 개발 실행

실행기 분리 운영은 [고정 실행본 안내](LOCAL_RUNTIME_ISOLATION.md)가 최신 기준이다. 실행기에서 매번 빌드하지 않고 준비된 실행본을 사용한다.
2026-11-28 21시 점검: 새 보험 기능과 개발 DB 사이의 V4 이력/누락 컬럼 문제로 전체 실행본 승격은 보류했고, 프론트 전용 실행본만 검증·활성화했다. DB 전환 승인 전에는 프론트만 시작을 사용한다.

현재 기본 개발 환경은 전용 MySQL과 로컬 디스크 저장, 읽기 전용 이미지 HTTP, API·어드민·고객 화면이다.
FTP/NAS·클라우드 계정 없이 실행한다. 공급자 선택과 다음 구현 기준은 [저장소 설계](STORAGE_ARCHITECTURE.md)를 따른다.

## 준비와 실행

PowerShell 7에서 프로젝트 루트를 기준으로 실행한다. 고정 Java/Node/MySQL 준비는 [검증 도구](../scripts/verification/README.md)를 따른다.

```powershell
./scripts/local/PrepareLocal.ps1 -Offline
./scripts/local/InstallLauncher.ps1
```

이후 바탕화면 **MyPetLog 실행기 → 전체 시작**을 누른다. 창을 닫거나 전체 종료를 누르면 직접 시작한 서버만 종료하며 MySQL은 정상 종료한다.
Gradle/npm 의존성 준비와 빌드는 PrepareRuntime.ps1 갱신 단계에서만 수행한다. 평소 실행기는 Gradle/Vite/node_modules를 사용하지 않는다.
프론트만 시작은 DB·API·이미지 서버를 시작하지 않는다. 다른 프로세스가 포트를 점유하면 종료하지 않고 실패한다.

| 서비스 | 주소 |
|---|---|
| 고객 화면 | http://localhost:5173 |
| API / OpenAPI | http://localhost:8081/v3/api-docs |
| 어드민 | http://localhost:8082/login |
| 개발 DB | 127.0.0.1:13306 / mypetlog_integration |
| 이미지 | http://localhost:8090/uploads |

모든 서비스는 loopback에 바인딩한다. FTP 2121 포트는 사용하지 않는다. 이미지 HTTP는 개발 전용이며 운영 공개 서버로 사용하지 않는다.
관리자 계정·운영 콘텐츠는 자동 생성하지 않는다. 일반 회원가입이 가능한 최소 참조 데이터만 없는 행을 추가한다.
OAuth·결제는 비실동 설정이며 주소 검색·상담 위젯 외부 스크립트는 로컬 프론트에서 로드하지 않는다.
관련 기능이 모두 오프라인 대체된 것은 아니므로 해당 경로를 선택하면 외부 이동/실패 안내가 가능하다.

## 실행 설정과 프로젝트 경계

- 실행기 원본: `scripts/local/Launcher.cs`, `Bootstrap.ps1`, `Manager.ps1`. 실행 EXE는 Git 제외 `.tools/local-launcher`에 생성한다.
- Bootstrap은 PowerShell 7 또는 현재 Codex 런타임을 찾아 앱 업데이트 이후의 경로 변경을 처리한다.
- `bootRun`과 local JAR도 기본적으로 `.tools/local-data/application.local.properties`를 읽는다. DB와 이미지 서버를 함께 관리하려면 실행기를 사용한다.
- 다른 파일을 명시적으로 사용할 때만 `MYPETLOG_LOCAL_CONFIG`를 지정한다. 기존 `config/local.properties`의 NAS 정보는 보존하며 자동으로 사용하지 않는다.
- prod/test는 개인 설정을 자동 import하지 않는다. 기존 FTP 방식은 호환 어댑터로 남아 있으며 기본 driver가 생략된 과거 설정은 FTP로 처리한다.
- common-core의 `ManagedFileUploader`가 이미지·썸네일·복구 절차를 공유하고 `ObjectStorage`가 바이트 저장을 담당한다.
- API·어드민은 각 repository의 메타데이터 저장 어댑터만 보유한다. common-core는 common-entity에 의존하지 않는다.
- `FtpFileUploader`/`FtpRecoveryQueue` 클래스와 큐 테이블 이름은 호환을 위해 유지하지만 로컬 실행에서는 실제 FTP를 호출하지 않는다.

## 데이터와 저장소 식별

| 경로 | 용도 |
|---|---|
| `.tools/local-data/mysql` | 영구 개발 DB와 자격증명 |
| `.tools/local-data/storage/uploads` | 원본·썸네일 |
| `.tools/local-data/application.local.properties` | 개발 DB·스토리지·JWT·외부 연동 비실동 설정 |
| `.tools/local-data/backups/<시각>` | 논리 DB 백업·파일 복사·SHA256 목록 |
| `.tools/local-launcher/logs/<시각>` | 실행별 빌드·서버·검증 로그 |

전체 `.tools`는 Git 제외다. DB·파일·비밀 설정을 지우거나 공개하지 않는다. 개발 데이터를 회귀 검사에 사용하지 않는다.
준비 스크립트는 기존 DB를 재초기화하지 않는다. 개발 설정의 DB/로컬 저장 경로는 현재 프로젝트 전용 값으로 갱신하며 기존 JWT 등 다른 설정은 보존한다.
DB와 설정은 준비 계정·SYSTEM·프로젝트 소유자가 접근할 수 있게 한다.

로컬 설정은 `com.mypetlog.storage.driver=local`, namespace=development, 절대 root, public-base를 사용한다.
메타데이터 provider는 `LOCAL:development`, 복구 큐 식별자는 경로·계정과 무관한 논리 namespace에서 생성한다.
같은 namespace를 유지하고 파일을 함께 옮기면 머신 경로 변경으로 복구 작업의 식별이 바뀌지 않는다.
다른 namespace/공급자의 메타데이터는 잘못된 저장소에서 삭제하지 않고 실패한다. 아직 다중 저장소 동시 라우팅은 구현하지 않았다.

## 예전 로컬 FTP 파일

전체 시작은 앱 기동 전에 `MigrateLocalStorage.ps1`을 실행한다. DB 스키마나 파일 내용·URL은 바꾸지 않는다.
활성 FTP 메타데이터가 현재 로컬 공개 주소를 가리키고 원본 SHA256과 썸네일 존재가 확인될 때만 provider를 LOCAL:development로 전환한다.
검사 전체가 끝나기 전에 업데이트하지 않는다. 미처리 복구 작업, 알 수 없는 원격 URL, 파일 누락·체크섬 불일치가 있으면 중단한다.
기존 개발 DB에 활성 FTP 파일이 있으면 전환 전에 **전체 종료 → ExportLocal**로 스냅샷을 보존한다.
NAS 데이터를 가져오거나 원격 파일을 다운로드하지 않는다. 나중에 요청하면 별도 새 영역으로 선택적으로 가져온다.

## 검증

전체 시작 후 실제 API·DB·파일·HTTP 왕복을 검사한다. 합성 계정·게시글은 개발 DB에 남으며 자격증명은 Git 제외 smoke-account.local.json에만 보관한다.

```powershell
./scripts/local/VerifyLocal.ps1
# 실행기로 재시작한 뒤
./scripts/local/VerifyLocal.ps1 -AfterRestart
# 같은 검증 이미지의 인증 삭제와 HTTP 404까지 검사
./scripts/local/VerifyLocal.ps1 -AfterRestart -DeleteAfterCheck
```

삭제 검사 후에는 마지막 smoke 이미지가 없으므로 VerifyLocal을 다시 실행해 새 이미지를 만든 후 영속성 검사를 한다.

전체 종료 후 DB 통합·설정 격리·로컬 파일 경로·기존 FTP 회귀 검사를 수행한다.

```powershell
./scripts/local/TestLocalStorage.ps1
```

새 검증 DB는 backend build 아래에 별도로 생성한다. 개발 DB를 넘길 수 없다.
prepared DB를 재사용할 때만 `-InstanceDirectory`로 build 아래 검증 인스턴스를 지정한다.
전체 테이블 생성은 현재 엔티티를 기준으로 하고 앱은 validate를 유지한다. 검사 후 DB 정상 종료와 환경변수 복원을 수행한다.

## 백업과 이전

전체 종료 후:

```powershell
./scripts/local/ExportLocal.ps1
./scripts/local/VerifyExport.ps1
```

앱과 이미지 서버가 멈춘 상태에서 DB만 잠시 기동해 DB SQL과 파일의 같은 시점 스냅샷을 만든다.
계정·JWT 설정은 내보내지 않는다. manifest status=exported인 스냅샷만 완료로 취급한다.
VerifyExport는 같은 개발 MySQL에 새 local_restore 스키마를 만들고 테이블별 행 수와 파일 해시를 검사하며 원본과 복원 스키마를 보존한다.
이 결과는 다른 OS/공급자에서의 실제 이전 완료를 의미하지 않는다.

운영으로 옮길 때는 파일 원본/썸네일과 DB를 함께 복원하고 메타데이터와 복구 큐를 대상 저장소에 맞춰 검증한다.
기존 전체 URL이 여러 테이블과 본문에 남아 있으므로 public-base 설정만 바꾸면 기존 URL이 바뀌지 않는다.
파일 ID 중심 참조 전환, S3 호환 구현, 공급자 개발 버킷 검증과 원격 배포는 다음 단계다.

## 로컬 테스트 계정

`local` 프로필로 API를 기동하면 `classpath:db/local-seed/R__01_dev_users_pets_seed.sql`이 아래 가상 테스트 계정을 멱등하게 적재한다(`prod`·`test` 프로필에서는 실행되지 않는다).
모든 계정의 이메일·이름·전화번호·주소는 가상 값이며, DB에는 BCrypt 해시만 저장된다.

- 공통 로컬 테스트 비밀번호: `Mypetlog!Local2026`

| 이메일 | 닉네임 | 역할 | 보유 시드 반려동물 |
|---|---|---|---|
| `admin@example.com` | 로컬관리자 | `ADMIN`, `USER` | 없음 |
| `minji.kim@example.com` | 민지집사 | `USER` | 초코(말티즈·유년), 나비(코리안 숏헤어·노령), 별이(품종 미지정) |
| `junho.park@example.com` | 준호보호자 | `USER` | 코코(닥스훈트·성년), 모찌(페르시안·유년) |
| `seoyeon.lee@example.com` | 서연이네 | `USER` | 보리(골든 리트리버·노령), 루나(브리티시 숏헤어·성년) |
| `doyoon.choi@example.com` | 도윤펫 | `USER` | 몽이(프렌치 불독·성년) |
| `haeun.jung@example.com` | 하은하우스 | `USER` | 없음 (빈 목록·소유권 403 확인용) |

기존 로컬 개발 DB에 V4 도입 전 임시 시드(품종 7종·미검증 태그 19건)가 남아 있는 경우, 백업 후 `scripts/local/cleanup-legacy-insurance-seed.sql`을 먼저 실행해 정리한다.

## 로컬 시드 이미지 배치

시드 이미지 원본 25장은 `scripts/local/seed-assets/<종류>/`에 커밋되어 있으며, 실행 시 로컬 스토리지(`.tools/local-data/storage/uploads/seed/<종류>/`)와 `300×300` 썸네일(`thumbs/*.jpg`)로 자동 복사된다.

- **자동 실행**: `scripts/local/PrepareLocal.ps1` 완료 단계와 `scripts/local/Manager.ps1`의 API 기동 직전에 `scripts/local/CopySeedAssets.ps1`을 호출한다. 이미 존재하고 SHA-256이 같은 파일은 건너뛰며, 복사에 실패해도 경고만 남기고 기동은 계속한다.
- **수동 실행** (로컬 스토리지 또는 임시 검증 스토리지 대상):

```powershell
# 기본 개발 스토리지(.tools/local-data/storage/uploads)로 복사
./scripts/local/CopySeedAssets.ps1

# 임의 검증 스토리지 경로로 복사
./scripts/local/CopySeedAssets.ps1 -TargetRoot "C:/path/to/temp/uploads"
```

복사된 `.tools/local-data/storage/uploads/seed/**` 파일과 썸네일은 Git 제외 경로에 위치하므로 커밋하지 않는다.

