# 로컬 실행본과 개발 작업 분리

2026-11-28. 평소 실행은 고정 실행본을 사용하고 소스 빌드·의존성 준비·DB 전환은 별도 작업으로 수행한다.
실행기 복구 과정에서 앱 소스·DB 스키마·Flyway 이력·데이터를 변경하지 않았다.

## 확인한 실패 원인

1. 21:02 실행: 새 common-ai 모듈의 Spring AI/Resilience4j 등 의존성이 Windows Gradle 캐시에 없어 오프라인 빌드 실패.
2. 기존 20:40 JAR 기동: 현재 DB의 V4 checksum과 JAR에 포함된 V4 checksum 불일치.
3. 자동 마이그레이션 없이 Hibernate validate로 기동: insurance_reviews.age_band 등 새 엔티티 컬럼 누락.

Linux 터미널 자체가 원인이라는 근거는 확인하지 못했다. 공유 소스와 build/libs, OS별 캐시에 매번 의존하는 실행 방식이 변경을 그대로 받는 구조였다.
현재 DB 이력은 V4까지이며 보험 후기 확장과 보험 가입 내역 테이블이 준비되지 않았다. V4가 다르다고 무조건 repair를 실행하지 않는다.
전체 실행은 DB 정합성 전환을 별도로 승인·검증한 뒤 복구해야 한다. 현재 활성화한 것은 프론트 전용 실행본이다.

## 평소 실행

바탕화면 실행기는 .tools/local-launcher/Start.ps1을 호출한다. 이 시작 스크립트와 PowerShell 7 복사본은 소스 경로와 분리된 Git 제외 폴더에 보관한다.
프론트는 Vite 개발 서버 대신 Node 기본 HTTP 서버로 빌드된 정적 파일을 제공한다. 소스 감시·node_modules·Gradle을 사용하지 않는다.
전체 실행본은 복사된 API/admin JAR와 고정 지원 스크립트를 사용한다. 시작 시 파일별 SHA256을 검사한다.
평소 전체 시작에서는 자동 DB DDL/Flyway/시드 입력을 하지 않으며 Hibernate validate를 유지한다.

| 위치 | 내용 |
|---|---|
| .tools/local-launcher/releases/<ID> | JAR·정적 프론트·Node·지원 스크립트·파일 해시 manifest |
| .tools/local-launcher/active.json | 검증된 전체 실행본 선택 |
| .tools/local-launcher/frontend-active.json | 프론트 전용 실행본 선택 |
| .tools/local-launcher/runtime/powershell | Codex 앱 버전 경로와 분리한 PowerShell 복사본 |
| .tools/local-launcher/build-work/<ID> | 갱신용 소스 복사본과 실패/빌드 로그 |
| .tools/local-launcher/build-cache | 갱신 전용 Gradle/npm 캐시 |

## 실행기 전용 DB

실행기는 같은 MySQL 인스턴스(13306)의 전용 스키마 `mypetlog_launcher`를 사용한다. 워크트리 세션·DB 테스트는 계속 `mypetlog_integration`을 사용하므로 그쪽의 마이그레이션·초안 V 파일이 실행기 DB에 들어오지 않는다.
2026-11-28 전환 원인: 모든 세션이 `mypetlog_integration`을 공유했고, `ins-breed-v4` 워크트리의 커밋 전 V4 초안이 그 DB에 적용되어 V4 checksum이 main과 달라졌다.
`mypetlog_launcher`는 빈 스키마에서 V1–V8과 저장소의 local-seed(R__ 파일)로 만든다. 전환 전 비교 결과 `mypetlog_integration`에서 seed 파일에 없는 행은 검증용 계정·게시글과 보험 테스트 계정·반려동물(콩이, 치키)뿐이었다. 기존 DB는 그대로 두고 `.tools/local-data/backups/pre-launcher-db-*`에 덤프를 남겼다.
Flyway는 `PrepareRuntime.ps1`의 후보 검증(`Manager.ps1 -MigrateDatabase`)에서만 실행한다. 이때 먼저 `backups/launcher-*`에 실행기 DB를 덤프하고, API가 마이그레이션을 마친 뒤 admin을 시작한다. 평소 시작은 Flyway off·Hibernate validate를 유지한다.
다른 세션은 `mypetlog_launcher`에 접속하거나 마이그레이션하지 않는다.

현재 기본 포트와 .tools/local-data의 업로드 파일은 공유한다. 프론트만 실행하면 API 데이터·로그인은 사용할 수 없다.
서버가 실행 중인 동안 전체 갱신/전환 검증은 기존 프로세스를 종료하지 않고 실패한다.

## 최신 코드 반영

전체 종료 후 PowerShell 7에서:

```powershell
./scripts/local/PrepareRuntime.ps1
```

현재 작업 트리의 앱 소스를 별도 경로에 복사하고 독립 Gradle 캐시와 별도 npm 설치로 빌드한다.
새 의존성 준비는 네트워크가 필요하다. 캐시가 완성된 경우에만 -Offline을 사용한다.
후보 서비스의 기동·HTTP 준비·종료 검사가 통과해야 active.json을 원자적으로 바꾼다. 실패한 후보는 활성화하지 않고 이전 실행본/로그를 보존한다.
코드 복사 중에도 소스를 동시에 수정하면 복사본이 서로 다른 시점의 파일을 포함할 수 있으므로 갱신 시점에는 작성 작업을 마무리한다.
검증은 기동 확인이며 전체 업무 회귀 성공을 대신하지 않는다.

프론트만 갱신하려면 -FrontendOnly를 사용한다. 이 경우 frontend-active.json만 바뀌며 전체 실행본으로 승격하지 않는다.
복구용 -ImportExistingBackend는 기존 실행 JAR를 가져오며 현재 소스와 일치한다고 보장하지 않는다. manifest에 출처 미확인임을 기록한다.
-UseSharedFrontendDependencies는 복구 시 빌드 중에만 공유 node_modules를 읽는 선택이다. 일반 갱신은 이 옵션 없이 별도 설치를 사용한다.
어느 옵션을 쓰더라도 평소 실행은 node_modules와 build/libs를 읽지 않는다.

## 이전 전체 실행본 선택

```powershell
./scripts/local/SetRuntime.ps1 -Previous
# 또는 -ReleaseId <ID>
```

기동/종료 검사를 다시 통과한 경우에만 전환한다. 이 명령은 DB를 과거 상태로 되돌리지 않는다.
새 코드가 DB 구조를 바꾼 뒤에는 이전 코드가 호환되지 않을 수 있으므로 앱 실행본 보존만으로 DB 롤백을 보장하지 않는다.

## 다른 세션과의 경계

다른 세션의 소스 편집, build 정리, Gradle 캐시 변경, node_modules 재설치는 이미 준비된 실행본을 수정하지 않는다.
Java는 준비 때 선택한 설치 경로를 사용한다. 해당 JDK나 실행본 폴더 자체를 삭제·수정하는 작업까지 방어하는 구조는 아니다.
DB는 실행기 전용 스키마로 분리했다. MySQL 인스턴스·업로드 저장소·포트는 여전히 공유하므로 인스턴스 자체 종료, 전체 Java 프로세스 강제 종료, 포트 충돌은 별도로 통제해야 한다.
같은 DB를 두고 동시 마이그레이션하지 않으며 검증 작업은 별도 인스턴스를 사용한다.

## 수행한 검증

- 독립 정적 서버 검사: SPA 직접 경로, JS MIME, 누락 asset 404, HEAD, POST 거부, 역슬래시/NUL 경로 거부 통과.
- manifest: 정상, 소스 변경 독립성, 실행본 변조 거부, 경로 경계 검사 통과.
- 기존 JAR 후보: Flyway/V4 불일치와 누락 컬럼을 확인하고 전체 실행본 승격하지 않음.
- 프론트 전용 후보: 기동/종료 후 선택 파일 생성, 실제 Windows 실행기에서 private PowerShell·고정 Node로 실행, 브라우저 홈 렌더 확인.
- 프론트 전용이므로 API 실패 안내는 표시된다. 전체 실행·보험 기능 회귀·새 의존성의 온라인 준비·이전 전체 실행본 복귀는 아직 미완료다.

DB 후속 작업 범위는 백업, 복제 DB에서 기존 V4와 현행 V4 차이 확인, 누락 V5–V8 적용 검증, 검토된 변경의 개발 DB 반영과 전체 실행본 재검증이다.
현재 스키마/이력에 대한 repair, DDL 또는 데이터 초기화는 실행하지 않았다.
