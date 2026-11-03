# 도구 보안 패치·프론트 의존성 업데이트 결과

이 작업 다음의 Boot 4 지원 계열 전환과 최종 백엔드 재검증은 [후속 결과](BACKEND_BOOT4_UPGRADE_2026-10-27.md)에 기록했다.

2026-10-27, 현재 채팅·모델을 유지해 수행했다. 프로젝트 경로는 `C:/lbm/Project/mypetlog_vive`이며,
기존 미커밋 변경·개인 설정·DB 데이터·AGENTS.md를 보존했다. 커밋·푸시는 하지 않았다.

## 적용한 도구

| 도구 | 기존 검증 환경 | 이번 프로젝트 전용 환경 |
|---|---|---|
| Node | 시스템 22.17.1 | 22.23.4 |
| npm | 시스템 10.9.2 | 10.9.9 |
| Java | 시스템 Oracle 17.0.12 | Microsoft OpenJDK 17.0.21.0.2 |
| Gradle | 루트·entity 8.14, 나머지 Wrapper 8.14.3 | Wrapper 5곳 모두 8.14.6 |

공식 Node·Microsoft ZIP과 Gradle 배포의 SHA256을 확인했다. Node/JDK는 Git 제외 `.tools`에 준비하고
공용 설치·전역 PATH·Windows 서비스를 바꾸지 않았다. 기존 시스템 Node 22.17.1·Oracle JDK 17.0.12가 그대로인 것도 확인했다.

- `config/toolchain.json`에 버전·다운로드 URL·체크섬을 고정했다.
- `InstallToolchain.ps1`은 Windows x64 포터블 도구를 준비하고 실행 버전을 확인한다. 재실행 시 기존 아카이브를 다시 검증했다.
- `.node-version`·`.nvmrc`, 프론트 packageManager·engines·engine-strict를 추가했다.
- 검증 스크립트는 지정된 Node/npm/JDK 버전을 검사하고, 해당 실행 동안만 환경을 적용한 뒤 복구한다. 요약 JSON에도 도구 버전을 기록한다.
- Gradle distribution SHA256을 Wrapper마다 지정하고 공식 Wrapper JAR를 갱신했다. 다섯 Wrapper JAR의 SHA256이 동일함을 확인했다.
- Java toolchain 자동 탐색·다운로드를 끄고 JAVA_HOME의 JDK만 사용한다. `javaToolchains`에서 새 Microsoft JDK 한 개만 선택되는 것을 확인했다.

Gradle Wrapper를 처음 재생성할 때 Gradle 자체 작업은 성공했지만, Windows에서 실행 중인 배치 파일이 교체되며
명령 마지막에 오류가 발생했다. 재생성된 런처로 `--version`과 `javaToolchains`, 최종 전체 검증을 다시 실행해 정상 종료를 확인했다.

버전 선정 근거: [Node 보안 릴리스](https://nodejs.org/en/blog/vulnerability/october-2026-security-releases),
[Microsoft 공식 다운로드](https://learn.microsoft.com/en-us/java/openjdk/download),
[Gradle 8.14.6 릴리스](https://docs.gradle.org/8.14.6/release-notes.html).

## 프론트 변경

| 직접 의존성 | 이전 실제 버전 | 적용 버전 |
|---|---|---|
| Axios | 1.11.0 | 1.21.0 |
| React Router DOM·Router | 7.8.2 | 7.18.4 |
| Vite | 7.1.3 | 7.3.7 |
| Tailwind·Vite 플러그인 | 4.1.12 | 4.3.3 |
| ESLint·@eslint/js | 9.34.0 | 9.39.5 |

변경한 직접 의존성은 정확한 버전으로 지정했다. 관련 취약 간접 의존성은 부모가 허용하는 버전 범위 안에서 갱신했다.
예를 들어 PostCSS는 8.5.6 → 8.5.32, Rollup은 4.48.0 → 4.65.1로 바뀌었고 기존 tar 경로는 제거됐다.
React·React DOM, 결제 SDK, React Hooks 플러그인의 메이저 버전은 변경하지 않았다.
`npm audit fix --force`는 사용하지 않았다. 이번 설치·재설치는 모두 `--ignore-scripts`로 수행했다.

업데이트 전 package.json·package-lock.json은 Git 제외된 `build/verification/frontend-before-security-update/`에 보존했다.
이 백업을 복구할 때는 이후 추가 변경이 없는지 먼저 확인해야 하며, 기존 작업 폴더 전체를 되돌리지 않는다.

## 감사와 실제 검증 결과

| 검증 | 결과 |
|---|---|
| npm audit: 초기 | 취약 패키지 항목 20개: critical 1, high 15, moderate 3, low 1 |
| Axios·Router 적용 후 | 테스트 15개·빌드 통과, 감사 항목 15개 |
| 도구·간접 의존성 적용 후 | 감사 항목 0개 |
| 새 lockfile로 npm ci | 성공, 설치 스크립트 미실행 |
| 깨끗한 재설치 후 테스트·린트·검증용 빌드 | 모두 통과 |
| 깨끗한 재설치 후 npm ls --all | 성공, 의존성 트리 오류 없음 |
| 깨끗한 재설치 후 npm audit | 종료 코드 0, 알려진 취약 패키지 항목 0개 |
| 새 도구로 InvokeVerification -Mode All | 처음부터 끝까지 성공 |
| 프론트 API 대역 테스트 | 15개 통과 |
| DB 없는 백엔드 선택 테스트 | 62개 통과 |
| 전용 DB 선택 테스트·두 contextLoads | 68개 통과 |
| 프론트·API·어드민 빌드 | 성공 |
| 두 실행 JAR 기동 | 새 JDK, test 프로필, Hibernate validate 성공 |
| 어드민 /login·API 미인증 POST | HTTP 200·401 |
| 종료 후 13306·8081·8082·5173 리스너 | 0개 |
| 최신 실행 로그·JUnit·npm 조사 결과의 로컬 자격증명/JWT 형태 문자열 | 각각 0개 |

중복 재실행을 더하지 않은 선택 테스트 기준은 총 145개다. 백엔드는 실패·오류·건너뜀 0,
프론트는 실패·취소·건너뜀 0이었다. npm audit의 0은 조회 시점에 해당 패키지 트리에서 알려진 공지가 없다는 뜻이며,
애플리케이션 전체의 보안 보증이나 Maven·정적 vendor 자산의 검사 결과를 대신하지 않는다.

최종 전체 실행 기록은 Git 제외된 `mypetlog-main/build/verification/runs/20261027-121319-046/`에 있다.
프론트 단계별 감사·재설치·의존성 트리·빌드 로그는 `build/verification/security-update-2026-10-27/`에 있다.

## 브라우저 확인

패치된 Node의 로컬 Vite 서버와 외부 요청을 제한하는 기존 검증 CSP를 사용했다.

- 로그인 화면 렌더링과 새로고침 후 유지.
- 로그인 화면의 회원가입 링크 → 약관 화면 이동.
- 약관 미선택 시 계속하기 버튼 비활성.
- 미인증 `/mypage` → 로그인 화면 이동.
- 약관 없이 `/signup` 직접 진입 시 안내 표시와 약관 이동 버튼 동작.
- 로그인·약관 화면의 스타일이 렌더링되는 것을 스크린샷으로 확인했다.

기록: `security-update-2026-10-27/login-updated.png`, `agreement-updated.png`.
이 검증에서는 실제 자격증명을 입력하거나 약관에 동의·가입하지 않았다. 인증된 브라우저의 전체 업무 흐름,
결제·OAuth·주소 검색·FTP 및 전체 반응형/시각적 회귀까지 확인한 결과는 아니다. 임시 브라우저 탭과 직접 시작한 Vite 서버는 종료했다.

## 남은 문제와 다음 작업

1. **ESLint 9 EOL:** 이번에는 현재 플러그인 호환성을 유지하며 9.39.5로 정리했다. 공식 지원은 2026-08-06 종료됐으므로
   ESLint 10·React Hooks 플러그인 등 peer 의존성과 규칙 변화를 함께 검토하는 전환이 필요하다. 감사 0과 지원 상태를 혼동하지 않는다.
   [ESLint 공식 지원 표](https://eslint.org/version-support/)
2. **사용 중단 권고 SDK:** 깨끗한 설치에서 기존 `@tosspayments/sdk@1.3.1`의 deprecated 경고가 확인됐다. 실제 소스 import는 v2여서
   v1 제거 후보지만, 결제 전용 검증에서 동적 참조·번들을 확인한 뒤 처리한다.
3. **성능·린트 경고:** 린트 오류 0·경고 29가 유지된다. JS 번들은 약 686 kB → 720.71 kB(gzip 226.39 kB), CSS는 173.81 kB이며
   500 kB 번들 경고가 남는다. 크기 증가를 숨기지 않고 경로별 코드 분할·실측 작업으로 배치한다.
4. **백엔드 지원 전환:** Boot 3.5 EOL·기존 Maven 취약점 매칭은 해결되지 않았다. 다음 우선 작업은 Boot 지원 계열 전환의
   MyBatis·springdoc·Jackson·Security·QueryDSL 호환성 검증과 단기 패치 여부 결정이다.
5. **DB·CI:** MySQL 8.0 EOL·별도 8.4 검증 환경, 빈 DB 초기화·스키마 준비·원격 CI 자동화는 남아 있다.

기존 런타임을 제거하거나 운영·NAS 환경을 변경하지 않았다. 프로젝트 검증 도구의 보안 패치와 프론트 패키지 감사·회귀 검증을 완료한 범위로 판단한다.
