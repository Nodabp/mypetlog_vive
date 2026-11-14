# MyPetLog 고객 프론트

React 19 / Vite 7 기반 고객 웹. 백엔드는 `../mypetlog-main`에 있습니다.

## 개발 실행

먼저 루트의 `scripts/verification/InstallToolchain.ps1`로 프로젝트 전용 도구를 준비하세요.
Node 26.13.1·npm 11.20.0를 고정하며, 설치 시 최소 버전을 검사합니다.

```powershell
$projectTools = Get-Content -Raw ../.tools/toolchain.local.json | ConvertFrom-Json
$env:PATH = $projectTools.node + ';' + $env:PATH
npm.cmd ci
if (-not (Test-Path .env.local)) { Copy-Item .env.example .env.local }
npm.cmd run dev
```

`.env.local`의 `VITE_API_SERVER_HOST` 기본값은 `http://localhost:8081`입니다.
서버의 `com.mypetlog.front.url`은 실제 프론트 접속 origin과 일치해야 합니다.
Vite 프록시는 없으며 API 서버로 직접 요청합니다.

`.env.local`은 기존 `.env`보다 우선합니다. 결제 테스트 시 공개 클라이언트 키도 설정하세요.
VITE 변수는 브라우저에 공개되므로 서버 비밀 키를 넣으면 안 됩니다.
환경변수 변경 후 개발 서버를 재시작하세요.

## 검증

```powershell
npm.cmd run build
npm.cmd run lint
npm.cmd run test:auth
```

`test:auth`는 기존 Vite와 Node 테스트 러너를 사용하며 API 요청을 대역 처리합니다.
갱신 저장·재시도·실패 정리를 검사하고 실제 DB나 외부 서버에 연결하지 않습니다.
실제 로컬 HTTP·브라우저 인증 검증 결과와 한계는 `../docs/INTEGRATION_VERIFICATION.md`를 참고하세요.

전체 진단과 화면–API 대응표: `../docs/PROJECT_DIAGNOSIS.md`.

2026-10-27 보안 업데이트·검증 결과는 `../docs/TOOLCHAIN_FRONTEND_UPDATE_2026-10-27.md`를 참고하세요.
