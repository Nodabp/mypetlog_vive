# 의존성 업데이트 실행 기록

계획: [업데이트 계획](DEPENDENCY_UPDATE_PLAN_2026-11-14.md). 사용자는 단계별 중단 없이 연속 진행을 승인했다. 기존 쿠폰/주문 관련 미커밋·미추적 변경 및 로컬 비밀 설정은 보존한다.

## Node 26 LTS 기반

- Node 26.13.1 공식 Windows ZIP의 SHA256을 공식 SHASUMS와 대조했다. 시스템 설치와 전역 PATH는 변경하지 않았다.
- npm 12.2.2는 `npm install --package-lock-only --ignore-scripts`에서 공식 registry.npmjs.org의 Tailwind WASM tarball을 EALLOWREMOTE로 거부했다. 레지스트리를 명시해도 재현됐다. 원격 URL 전체 허용으로 우회하지 않고 **Node 배포본에 포함된 npm 11.20.0**을 사용한다. npm 12는 이 잠금 파일 호환 문제가 해결된 후 재평가한다.
- 설치 도구는 프로젝트 전용 Node prefix 안의 npm 버전을 확인·정렬한다. .node-version/.nvmrc, engines/packageManager, 도구 manifest, lockfile, 실행 안내를 정렬했다.
- npm 11.20.0에서 lockfile 갱신과 `npm ci --ignore-scripts` 성공, audit 0건. lockfile에 Tailwind WASM의 기존 bundled 하위 의존성 메타데이터가 추가됐으며 직접 패키지는 이 묶음에서 갱신하지 않았다.
- 새 도구에서 인증 테스트 34개, lint, 개인 .env를 읽지 않는 검증용 build가 통과했다.
- 최초 제한 환경의 기존 도구 Core는 Gradle 로컬 데몬 연결 전에 실패했다. 로컬 통신을 허용한 새 도구 Core 결과는 아래 후속 기록에 남긴다. 이 최초 실행을 기존 코드 전체의 통과 기준으로 주장하지 않는다.

운영 배포·외부 OAuth/결제·운영 FTP/DB 검증과 원격 CI 성공은 로컬 검사와 별개다.

Core 실행 `20261114-134158-508`: 프론트 34개, lint/build, 백엔드 선택 JUnit 172개(실패·오류·건너뜀 0), API/admin bootJar 모두 통과. 원본 실행 로그는 Git 제외 build에 보관한다.
