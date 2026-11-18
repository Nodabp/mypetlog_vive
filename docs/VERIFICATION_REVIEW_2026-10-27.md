# 앱 검증 및 파이프라인 검수 — 2026-10-27

## 범위와 실행 조건

- 프로젝트: `C:/lbm/Project/mypetlog_vive`, 기준 HEAD: `cf368a2`.
- 기존 미커밋·미추적 변경을 포함한 현재 작업 폴더를 검증했다. 기존 변경과 로컬 비밀 설정은 보존했다.
- 사용자 지시에 따라 이번 작업은 단계별 승인 대기 없이 연속 수행했다. 이후 채팅에 적용할 규칙 변경은 하지 않았다.
- 프론트는 기존 설치된 의존성을 사용했다. 백엔드는 JDK 17·Gradle 8.14와 기존 캐시로 offline 실행했다.
- DB 검증은 `127.0.0.1:13306/mypetlog_integration` 전용 인스턴스와 공개 test 프로필을 사용했다. 기존 DB 서비스 및 운영 환경은 사용하지 않았다.

## 실제 재실행 결과

| 검증 | 결과 |
|---|---|
| 프론트 `npm run test:auth` | 15개 통과, 실패·건너뜀 0 |
| 프론트 `npm run lint` | 오류 0, 경고 29 |
| 프론트 `npm run build` | 성공, JS 번들 약 686 kB의 크기 경고 |
| 로컬 인증 통합 테스트 | 16개 통과 |
| 로컬 가입 통합 테스트 | 8개 통과 |
| 로컬 내 정보·배송지 통합 테스트 | 24개 통과 |
| 로컬 반려동물 통합 테스트 | 14개 통과 |
| 공통 설정·런타임 검증 테스트 | 12개 통과 |
| API 설정·프로필 격리 테스트 | 24개 통과 |
| 어드민 설정·프로필 격리 테스트 | 6개 통과 |
| API·어드민 contextLoads | 각 1개, 합계 2개 통과 |
| API·어드민 bootJar | 두 빌드 성공 |
| API·어드민 실행 JAR 기동 | test 프로필, Hibernate validate로 두 앱 기동 성공 |
| 어드민 `GET /login` | HTTP 200 |
| API 미인증 `POST /api/integration-probe` | HTTP 401 |
| 두 실행 JAR의 로컬 설정 파일명 검사 | local.properties, users.properties, *.local.properties, credentials.local.json 일치 항목 0 |
| `git diff --check` | 성공; 줄바꿈 변환 경고는 존재 |

테스트는 총 121개가 통과했다(프론트 15개 + 백엔드 106개). 선택 실행한 테스트에서 실패·오류·건너뜀은 없었다.
JAR 파일명 검사는 전체 비밀값 탐지를 의미하지 않는다.

통합 테스트는 Git 제외된 `build/verification/InvokeLocalPetTests.ps1`로 네 테스트 클래스를 선택하고
`--rerun-tasks`로 재실행했다. 설정 테스트는 공통의 SettingsPropertiesTest·RuntimeSettingsValidatorTest,
API의 ApiSettingsConfigurationTest·ProfileIsolationTest, 어드민의 AdminSettingsConfigurationTest·AdminProfileIsolationTest를
명시해 실행했다. 컨텍스트와 기동은 기존 InvokeLocalContextTests.ps1·InvokeLocalSmoke.ps1을 사용했다.
각 명령의 성공 종료와 JUnit XML의 테스트 수를 확인했다. 서로 다른 선택 실행은 같은 모듈의 JUnit XML을 덮어쓰므로
최종 test-results 디렉터리 하나만으로 위 전체 결과를 집계할 수 없다.

## 파이프라인 검수 결과와 미비점

1. 저장소에서 GitHub Actions 워크플로, Jenkinsfile, GitLab CI 또는 다른 파이프라인 정의를 찾지 못했다.
   원격 서비스에 별도로 설정된 파이프라인의 존재나 실행 이력은 확인하지 않았다.
2. 현재 반복 검증 도구와 전용 DB 준비 자료는 Git 제외된 `mypetlog-main/build/verification/` 및
   `build/local-mysql/`에 있다. 새 체크아웃이나 CI 작업자가 저장소만으로 동일 검증을 재현할 수 없다.
   특히 스크립트는 현재 Windows 프로젝트 경로와 로컬 MySQL/JDK 설치에 의존한다.
3. 기존 BoardServiceTest·BoardCommentServiceTest·BoardLikeServiceTest는 고정 데이터에 의존하고
   DB를 변경하며 일부는 결과를 로그로만 확인한다. 전체 `test`/`build`를 무조건 실행하는 파이프라인에
   바로 연결하기 전에 독립 픽스처·검증 assertion·정리 절차를 보완해야 한다. 이번에는 실행하지 않았다.
4. 프론트 테스트 스크립트 이름은 test:auth지만 정보·배송지·반려동물 API 대역 검증도 포함한다.
   린트는 경고가 있어도 성공 종료한다. 이번 성공은 경고 0 또는 전체 기능 검증을 의미하지 않는다.
5. Gradle deprecated 기능, Java deprecated/unchecked 경고가 남아 있다. Gradle 9 호환성은 검증하지 않았다.

이 결과는 로컬에서 선택한 검증과 빌드가 성공했다는 뜻이며, CI/CD 또는 운영 배포 파이프라인의 합격 판정이 아니다.
자동 배포 설정, 원격 변경, 커밋·푸시 및 의존성 버전 변경은 수행하지 않았다.

## 미수행 검증과 정리

- 이번 실행에서는 브라우저 UI 시나리오를 다시 수행하지 않았다. 이전 문서의 브라우저 결과와 구분한다.
- 전체 게시판·쇼핑·주문·결제·어드민 업무 흐름, 실제 FTP·OAuth·주소 검색·결제 서비스는 검증하지 않았다.
- 다중 탭·동시 요청·동시 주소 변경, 운영 쿠키 정책 및 운영 DB 마이그레이션은 검증하지 않았다.
- 깨끗한 체크아웃에서의 npm ci, 네트워크를 사용하는 의존성 설치·취약점 검사 및 원격 CI 실행은 수행하지 않았다.
- 검증 스크립트는 직접 시작한 앱과 전용 MySQL을 종료했고 성공 종료했다. 로컬 DB 파일과 자격증명은 보존했다.
- 실행 로그는 Git 제외된 `mypetlog-main/build/verification/smoke/` 아래에 있다. 토큰·쿠키·비밀번호 값은 이 문서에 기록하지 않았다.
