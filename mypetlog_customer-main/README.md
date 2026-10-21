# MyPetLog 고객 프론트

React 19 / Vite 7 기반 고객 웹. 백엔드는 `../mypetlog-main`에 있습니다.

## 개발 실행

```powershell
npm.cmd ci
Copy-Item .env.example .env.local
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
```

전체 진단과 화면–API 대응표: `../docs/PROJECT_DIAGNOSIS.md`.
