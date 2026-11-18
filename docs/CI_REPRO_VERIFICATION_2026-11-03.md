# CI 구성·독립 캐시 재현 검증

2026-11-03에 중단된 작업을 이어받아 2026-10-27 실행 기록과 현재 파일을 확인했다.
기존 미커밋 변경·개인 설정·DB·AGENTS.md를 보존했고 새 세션·모델 변경 없이 진행했다.

## 구성

`.github/workflows/verification.yml`은 PR·main push·수동 실행에서 Windows 2025 실행기를 사용한다.
저장소 읽기 권한, checkout 인증정보 미유지, 45분 제한으로 구성했다.
checkout 7.0.1과 upload-artifact 7.0.2는 당시 공식 릴리스의 전체 커밋 SHA로 고정했다.
앱용 GitHub Secrets 없이 새 MySQL 검증 계정과 DB를 실행 중 생성한다.

`ExportCiReport.ps1`은 최신 파이프라인에 속한 집계만 출력한다.
업로드 대상은 `build/ci-report/summary.json`, `verification.md` 두 파일이며 보존 기간은 7일이다.
원본 로그·JUnit 본문·예외 메시지·로컬 경로·계정·DB·덤프는 포함하지 않는다.
보고서 누락, 실패 횟수 보존·비밀 모사 문자열 제외, 과거 성공 재사용 거부의 세 검사를 통과했다.
워크플로는 공식 actionlint 1.7.12 ZIP을 릴리스 체크섬과 비교한 뒤 검사했으며 통과했다.

## 독립 재현

Git 추적 파일과 무시되지 않은 신규 소스를 별도 `build/verification/cold-ci/`에 복사했다.
개인 설정·도구·node_modules·기존 DB·Gradle/npm 캐시는 복사하지 않았다.
도구와 npm 의존성을 새로 준비했으며 첫 Gradle 캐시도 빈 상태에서 시작했다.
이 복사본은 실제 GitHub VM이나 원격 커밋 체크아웃이 아니므로 원격 CI 성공과 구분한다.

첫 파이프라인 `20261027-134732-351`은 Windows Gradle의 임시 transform 디렉터리 이동 오류로 실패했다.
원인을 경로 길이만으로 확정하지 않았다. 실패한 캐시와 기록은 보존했다.
준비·앱 검증·파이프라인에 `-GradleUserHome`을 추가해 짧은 경로의 새 캐시를 지정했다.
워크플로는 `$env:RUNNER_TEMP/mypetlog-gradle`을 사용한다.
캐시 수동 변조, 보안 프로그램 비활성화, Gradle/JDK 버전 변경은 하지 않았다.

다시 실행한 `20261027-135112-295` 파이프라인은 전체 성공했다.
도구·npm 다운로드는 첫 시도에서 새로 준비한 것을 재사용했고, 변경한 Gradle 캐시는 다시 빈 상태에서 다운로드했다.

| 항목 | 결과 |
|---|---|
| 새 MySQL 8.4.13 스키마 | 엔티티 65개 생성 |
| 프론트 테스트 | 15개 통과 |
| 백엔드 JUnit | 135개, 실패·오류·건너뜀 0 |
| 총 선택 테스트 | 150개 통과 |
| 프론트·API·어드민 빌드 | 성공 |
| 실제 JAR·HTTP | 로그인 200, 미인증 POST 401, OpenAPI 200·3.1.0, nosniff |
| 새 스키마로 복구 | 66개 테이블 구조·행 수 및 합성 값 일치 |
| 공개 집계 보고서 | pipeline·verification·restore 모두 passed |
| 최종 로그·보고서 | 해당 검증 계정 값 및 JWT 형태 매칭 0 |
| 재개 시 검증 포트 13306·8081·8082·5173 | 리스너 0 |

Git 제외 기록은 `mypetlog-main/build/verification/cold-ci/` 아래에 있다.

- `mypetlog-main/build/verification/pipelines/20261027-135112-295/`
- `mypetlog-main/build/verification/runs/20261027-135438-275/`
- `mypetlog-main/build/pipeline-mysql84/20261027-135112-295/restore-runs/20261027-140028-899/`
- `mypetlog-main/build/ci-report/`: 집계 보고서 두 파일.

## 남은 원격 검증

GitHub Actions 실행·아티팩트 업로드는 아직 수행하지 않았다. 커밋·푸시·PR 생성도 하지 않았다.
원격 실행에는 현재 미커밋 앱 변경과 검증 도구를 함께 검토해 별도 브랜치에 게시해야 한다.
게시 후보 파일·기준 커밋·SHA256은 원래 프로젝트의 Git 제외
`mypetlog-main/build/verification/ci-publication-plan.json`에 정리한다.
AGENTS.md와 무시된 개인 파일·DB·캐시는 게시 후보에서 제외한다.
게시 전 원격 main과 파일 해시를 다시 확인해야 한다.

당시 확인한 로컬·원격 main 기준은 `cf368a27b10271f6fcfe0959ad477f279fbccbb6`이다.
기존 lint 29개·큰 번들·deprecated/unchecked·Gradle 9 비호환 경고는 별도 과제로 남는다.
