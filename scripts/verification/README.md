# 반복 검증 실행

GitHub 워크플로 구성·독립 캐시 재현 결과는 [CI 검증 기록](../../docs/CI_REPRO_VERIFICATION_2026-11-03.md)에 있다.
`.github/workflows/verification.yml`은 PR·main push·수동 실행에서 Windows 2025 실행기를 사용한다.
CI의 독립 Gradle 캐시는 `-GradleUserHome`으로 준비·앱 검증에 함께 전달한다.
공개 업로드 대상은 집계된 `build/ci-report/summary.json`·`verification.md` 두 파일뿐이다.
보고서 누락·비밀 모사 문자열 제외·과거 성공 재사용 거부 검사는 `tests/TestCiReport.ps1`로 실행한다.

프로젝트 루트의 PowerShell 7 이상에서 실행한다. 경로는 스크립트 위치로 계산하므로 다른 폴더에서도 호출할 수 있다.
`config/toolchain.json`에 고정한 Node 26.13.1·npm 12.2.2·Microsoft JDK 25.0.5.0.2와 설치된 프론트 의존성이 필요하다.
기존 미커밋 변경·로컬 비밀 설정·DB 파일을 보존하며 `clean`이나 의존성 업데이트는 실행하지 않는다.

## 프로젝트 전용 도구 준비

```powershell
./scripts/verification/InstallToolchain.ps1
$projectTools = Get-Content -Raw .tools/toolchain.local.json | ConvertFrom-Json
$env:PATH = $projectTools.node + ';' + $env:PATH
Push-Location mypetlog_customer-main
npm.cmd ci --ignore-scripts
Pop-Location
```

Windows x64용 공식 ZIP을 고정 SHA256과 대조한 뒤 Git 제외 `.tools`에 준비한다. 공용 설치·전역 PATH·서비스는 바꾸지 않는다.
검증 스크립트는 해당 로컬 도구를 기본 선택하고 버전을 확인한다. 다른 설치를 쓸 때는 같은 버전의 `-NodeHome`·`-JavaHome`을 지정한다.
검증 동안만 PATH/JAVA_HOME을 적용하고 종료 시 원래 값을 복구한다.
Gradle Wrapper 5곳은 SHA256이 지정된 9.9.1이며, Java toolchain 자동 탐색·다운로드를 끄고 JAVA_HOME의 JDK를 사용한다.
새 환경의 최초 Gradle 실행은 배포·의존성 준비를 위해 네트워크가 필요하므로 아래 예제의 `-Offline`을 뺀다.

## DB 없는 검사

```powershell
./scripts/verification/InvokeVerification.ps1 -Mode Core -Offline
```

- 프론트 API 대역 테스트, 린트, 검증용 빌드.
- 공통·API·어드민 설정/프로필 격리, 정렬 정책·HTTP 입력 거부, QueryDSL 수정 배포판의 동적 경로 거부, 저장 JSON·템플릿 이스케이프, 어드민 권한·CSRF·로그아웃 회귀 테스트.
- API·어드민 실행 JAR 빌드.
- 전체 Gradle test/build 대신 지정된 테스트 클래스만 실행한다. 고정 DB 데이터에 의존하는 과거 서비스 테스트와 운영 FTP 연결 테스트는 실행하지 않는다. 루프백 테스트 FTP의 실제 소켓 전송 검사는 포함한다.
- Gradle은 매번 `--rerun-tasks`로 선택 테스트를 실제 실행한다. `-Offline`은 기존 캐시 사용을 강제하며, 새 환경에서 의존성이 준비되지 않았다면 실패한다.
- 새 체크아웃에서는 먼저 `mypetlog_customer-main`에서 `npm ci`로 lockfile의 의존성을 설치하고, Gradle 의존성을 준비한다. 현재 저장소의 취약점 진단 결과도 함께 확인한다. 이 스크립트가 설치 성공이나 취약점 해소를 대신 보증하지 않는다.

프론트 빌드는 기존 Vite 설정을 사용하되 `envDir: false`와 고정 비실동 API·빈 결제 키를 적용한다.
개인 `.env`를 읽는 운영 빌드와 구분한다. 생성된 `dist`는 검증용이며 운영 배포 대상으로 사용하지 않는다.
Gradle 리소스 제외·test 프로필 격리는 기존 프로젝트 설정을 사용한다.

## 새 DB부터 전체 파이프라인 실행

```powershell
./scripts/verification/InvokeVerificationPipeline.ps1
```

Windows x64·PowerShell 7에서 프로젝트 전용 도구 설치·SHA256 확인, `npm ci --ignore-scripts`,
고정 MySQL 8.4.13 ZIP 준비, 새 인스턴스·엔티티 DDL 생성, All 검증, 별도 스키마 백업·복구를 차례로 실행한다.
새 체크아웃에서는 네트워크와 최초 다운로드 공간이 필요하다. 공용 설치·서비스·전역 PATH를 변경하지 않는다.
실행마다 `mypetlog-main/build/pipeline-mysql84/<UTC 시각>/`에 새 DB를 만든다.
기존 인스턴스나 데이터 디렉터리를 재사용·삭제하지 않는다. 개인 설정을 준비할 필요가 없다.
이 명령은 선택한 검증 범위의 로컬 파이프라인이며 원격 CI 실행 성공을 의미하지 않는다.

개별 단계도 실행할 수 있다.

```powershell
./scripts/verification/InstallMySql.ps1
./scripts/verification/PrepareVerificationDb.ps1 -Offline
./scripts/verification/InvokeVerification.ps1 -Mode LocalDb -Offline
./scripts/verification/VerifyDbRestore.ps1
```

`PrepareVerificationDb.ps1`의 기본 새 경로는 `mypetlog-main/build/local-mysql84`다.
이미 있으면 덮어쓰지 않고 실패한다. 다른 새 인스턴스는 `-InstanceDirectory`에 build 아래 절대 경로를 지정하고,
후속 검증·복구 명령에도 같은 경로를 전달한다. `-Offline`은 Gradle 캐시가 준비된 경우에만 사용한다.
새 스키마는 현재 엔티티에서 오프라인으로 생성하고 8.4 서버에서 적용한다. 앱 테스트·JAR는 `validate`를 유지한다.
MySQL 인증은 임의 생성하며 새 인스턴스 디렉터리 접근을 현재 Windows 사용자와 SYSTEM으로 제한한다.
복구는 새 DB 이름을 생성해 수행하고 기존 스키마를 덮어쓰지 않는다. 합성 데이터만 검증하며 운영 데이터 이전 도구가 아니다.
세 DB 실행 도구는 직접 시작한 서버의 종료 명령 후 프로세스가 완전히 종료됐는지 기다린다.

파이프라인 요약은 `build/verification/pipelines/<UTC 시각>/summary.json`, 앱 검증은 기존 runs 아래,
복구 요약·논리 덤프는 해당 인스턴스의 `restore-runs/` 아래에 남는다.
개인 설정·계정 파일·DB 데이터·덤프가 포함된 인스턴스 폴더 전체를 CI 아티팩트로 업로드하지 않는다.

## 전용 로컬 DB 검사

DB 선택 테스트에는 실제 어드민 로그인·게시판 작성/수정/삭제·오류 보존·정렬·페이지 검증도 포함한다.
게시판의 합성 사용자·참조·게시글·좋아요는 테스트별 ID에 한정해 정리한다.

```powershell
./scripts/verification/InvokeVerification.ps1 -Mode LocalDb -MySqlBin 'C:/Program Files/MySQL/MySQL Server 8.0/bin' -Offline
```

`LocalDb`는 인증·가입·내 정보/배송지·반려동물·정렬 검색·어드민 게시판·장바구니/주문 소유권·주문 취소 상태·승인 단일 처리/영속 복구 통합 테스트와 두 contextLoads를 실행한다.
쿠폰 조회 권한·주문 적용 조건·중첩 할인 계산·동시 사용/취소 경쟁도 포함한다. 계산 기준과 범위는 `docs/SHOP_COUPON_VERIFICATION_2026-11-05.md`를 참고한다.
포인트·개인 리뷰 조회 권한, 리뷰·이미지 소유권, 배송 완료 리뷰·중복 작성·정렬 검사도 포함한다. 실제 FTP는 대역이며 상세 범위는 `docs/SHOP_POINT_REVIEW_ACCESS_2026-11-05.md`에 있다.
JAR도 빌드하고 실제 기동 후 어드민 `/login` 200, API 미인증 POST 401, `/v3/api-docs` 200과 기본 nosniff 보안 헤더를 확인한다.
`-Mode All`은 Core와 LocalDb를 순서대로 실행한다. Gradle 검증을 동일 작업 폴더에서 동시에 실행하지 않는다.

이 저장소 안의 시험 복사본을 검증할 때는 `-BackendDirectory`로 지정할 수 있다. 해당 경로는 작업 폴더 내부의 준비된
백엔드 프로젝트여야 한다. 다른 백엔드 폴더를 쓸 때는 기본 DB 폴더도 달라지므로, 기존 전용 DB를 사용할 경우
`-InstanceDirectory`를 명시한다. 결과는 선택한 백엔드의 build 아래에 저장하고 Gradle 캐시는 원래 프로젝트의 것을 공유한다.

DB는 다음 조건으로 **미리 준비된 폐기 가능한 전용 인스턴스**여야 한다.

- 주소: `127.0.0.1:13306`, DB: `mypetlog_integration`.
- 기본 인스턴스 폴더: `mypetlog-main/build/local-mysql`; 다른 경로는 `-InstanceDirectory`로 지정.
- `my.ini`: loopback 바인딩, 13306 포트, 해당 인스턴스 바로 아래 `data` 디렉터리.
- `credentials.local.json`: 기존 로컬 전용 자격증명, `app` 필드 필요. 값을 출력하거나 저장소에 추가하지 않는다.
- `app-client.cnf`: host=127.0.0.1, port=13306, protocol=TCP, user=mypetlog_test 및 로컬 비밀번호.
- `control-client.cnf`: 같은 주소·포트·프로토콜, user=mypetlog_control 및 로컬 비밀번호.
- 앱 계정에는 전용 DB의 DML 권한, control 계정에는 전용 서버 종료 권한이 필요하다.
- 스키마는 현재 매핑과 호환돼야 한다. 테스트는 `validate`이며 스키마 생성·갱신을 수행하지 않는다.

기존 로컬 DB 준비 과정은 `docs/INTEGRATION_VERIFICATION.md`에 기록되어 있다. 개인 자격증명과 데이터 파일은 Git 제외 폴더에 남긴다.
이전 MySQL 8.0 인스턴스를 재검증할 때는 `-MySqlBin`과 `-InstanceDirectory`를 모두 명시한다.
`MySqlBin`을 생략하고 `.tools/mysql.local.json`이 있으면 고정된 8.4 바이너리와 새 기본 인스턴스를 선택한다.
실제 서버 버전이 선택한 바이너리와 일치하는지 확인하고 `summary.json`에 기록한다.
기존 8.0 데이터 디렉터리를 8.4 바이너리로 열거나 자동 업그레이드하지 않는다.

## 결과와 실패 처리

결과는 Git 제외된 `mypetlog-main/build/verification/runs/<UTC 실행 시각>/`에 저장한다.

- 단계별 로그와 `summary.json`.
- `core-junit/`, `local-db-junit/`에 각각 복사한 JUnit XML. 다음 Gradle 실행이 이전 단계 보고서를 덮어쓰지 않는다.
- 예상 테스트 클래스 누락, 0개 실행, 실패·오류·건너뜀, 명령 실패는 검증 실패로 처리한다.
- 원본 로컬 설정·환경변수는 출력하지 않으며 호출 전 환경을 종료 시 복구한다. DB 자격증명 값은 Gradle 명령 로그에서 가린다.
- 13306·8081·8082 포트가 이미 사용 중이면 중단한다. 기존 서비스를 재사용하거나 종료하지 않는다.
- 직접 시작한 앱만 종료하고 전용 MySQL을 정상 종료한다. DB 종료 실패는 성공으로 처리하지 않는다.

Core의 `FtpStorageIntegrationTest`는 루프백 전용 Apache FTP 서버에서 실제 소켓 전송·썸네일·삭제·장애를 검사한다. LocalDb의 `LocalFtpStorageIntegrationTest`는 같은 격리 FTP와 전용 MySQL을 함께 사용해 DB 커밋·롤백 및 삭제 재시도를 검사한다. FTP 서버 라이브러리는 testImplementation으로만 사용한다.

사진 전용 정책·회원/반려동물 공통 업로더·상품 JPG 썸네일 경로 회귀 검사를 포함한다. 관리자 `AdminPhotoUploadTest`도 Core 대상이며 설정으로 일반 파일이 허용되어도 전송 전에 차단하는지 확인한다. 화면 변경과 브라우저 검증 결과는 [사진 업로드 검증 기록](../../docs/PHOTO_UPLOAD_VERIFICATION_2026-11-12.md)을 참고한다.

커뮤니티 사진 교체 실패 시 기존 사진 보존과 교체 API의 소유권·배치 수 제한도 포함한다. 리뷰 사진의 형식 오류 보존과 원본·썸네일 삭제도 검사한다. 실제 브라우저에서 글·리뷰의 사진 전송 실패 후 중복 없는 재시도 결과는 [후속 검증 기록](../../docs/COMMUNITY_REVIEW_PHOTO_VERIFICATION_2026-11-12.md)에 있다.

LocalDb의 실제 FTP·DB 검사에는 회원 프로필 사진 동시 교체와 반려동물 사진 교체 실패·재시도도 포함한다. 브라우저 왕복·삭제 권한·모바일 폼 결과는 [프로필 사진 검증 기록](../../docs/PROFILE_PHOTO_VERIFICATION_2026-11-12.md)에 있다.

이 실행 결과는 선택한 로컬 검증이며, 운영 FTP 서버·외부 공개 URL/CDN·OAuth·결제·주소 검색 및 전체 브라우저 업무 흐름 성공을 의미하지 않는다. FTP 보상 실패·프로세스 중단 복구는 `LocalFtpRecoveryIntegrationTest`에서 전용 DB·루프백 FTP·강제 종료 자식 JVM으로 확인한다. 큐 테이블 적용 순서·재시도 설정·활성 파일 보호와 한계는 [FTP 영속 복구 큐](../../docs/FTP_RECOVERY_QUEUE_2026-11-14.md)를 따른다. 테스트 프로필은 자동 폴링을 끄고 복구를 직접 호출한다.

## 허용 정렬 필드

요청 필드가 없으면 기존 DTO 기본값인 `createdAt`을 사용한다. 명시적으로 빈 값·알 수 없는 값·표현식을 보내면 HTTP 400이며, 응답에 입력 원문을 포함하지 않는다.

| 대상 | 허용 sortBy |
|---|---|
| 게시판 목록·검색·내 게시글 | id, createdAt, updatedAt, title, viewCount, likeCount, commentCount |
| 게시글 댓글·내 댓글 | id, createdAt, updatedAt, content |
| 상품 목록·카테고리·검색 | id, createdAt, updatedAt, name, price.amount, stock, active |
| 주문 목록·검색 | id, createdAt, updatedAt, totalAmount.amount, discountAmount.amount, usedPoint, status, receiverName |
| 개인·상품 리뷰·리뷰 검색 | id, createdAt, updatedAt, rating, content |
| 중고 상품 목록 | id, createdAt, updatedAt, title, price.amount, status |
| 중고 댓글 | id, createdAt, updatedAt, content |
| 중고 찜 | id, createdAt, updatedAt |
| 중고 거래 | id, createdAt, updatedAt, status |

QueryDSL 검색에서는 문자열 동적 경로 대신 위 키에 연결된 Q클래스 표현식을 사용한다.
장바구니·주문 소유권 검수 범위와 외부 결제 대역의 한계는 `docs/SHOP_OWNERSHIP_VERIFICATION_2026-11-03.md`를 참고한다. 전체 API 권한 및 다른 페이지 처리 API의 정렬 정책은 별도 검수가 필요하다.

관리자 업로더도 `AdminFtpStorageIntegrationTest`에서 루프백 FTP의 원본·썸네일 전송, 배치·저장 실패 보상과 삭제 거부·재시도를 검사한다. `LocalAdminFtpStorageIntegrationTest`는 전용 DB의 실제 롤백, 사진 있는 게시글 삭제, FK 거부 시 사진 보존과 FTP 거부 시 게시글 보존·재시도 안내를 확인한다. 상세 내용은 [관리자 FTP 검증](../../docs/ADMIN_FTP_VERIFICATION_2026-11-13.md)에 있다. 운영 FTP는 사용하지 않는다.
