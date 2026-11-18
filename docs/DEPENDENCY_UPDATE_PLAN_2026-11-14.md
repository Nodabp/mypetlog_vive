# 최신 안정 기반 의존성 업데이트 계획

기준일: 2026-11-14 (한국 시간). 브랜치 `codex/verification-pipeline`, HEAD `15ea325` 및 기존 미커밋·미추적 변경을 포함한 현재 파일을 조사했다. 이번 작업은 조사·계획이며 패키지 설치·변경, 앱 실행, DB 조작, 커밋·푸시는 하지 않았다.

## 결정 원칙

- 일반 라이브러리는 최신 안정 릴리스를 최종 목표로 한다. 런타임은 최신 LTS를 기본으로 한다. alpha/beta/RC/Milestone은 제외한다.
- 최신 버전 조회와 프로젝트 호환성 검증은 별개다. 아래 목표는 적용 후보이며, 구현 시 최신 패치와 peer/Java/Hibernate 요구사항을 다시 확인한다.
- 패치만 적용하고 메이저 전환을 무기한 미루지 않는다. 다만 서로 독립적인 전환을 한 번에 섞지 않고 원인 추적과 되돌리기가 가능한 묶음으로 진행한다.
- Spring BOM이 관리하는 Framework·Security·Hibernate·Jackson·Tomcat·Netty·Lombok·JDBC 드라이버는 개별 최신 버전 강제 지정보다 Boot의 검증된 조합을 우선한다. 보안상 예외는 근거와 제거 조건을 남긴다.

## 확인 결과와 한계

고객 프론트의 package.json·package-lock.json, 백엔드 네 모듈의 Gradle 설정, Wrapper 5곳, 도구 버전 파일, CI와 검증 안내, 실제 import 및 어드민 정적 자산을 확인했다. 과거 10월 진단은 업데이트 전 기록이므로 현재 상태로 재사용하지 않았다.

공식 npm 레지스트리에 `npm outdated --json`, `npm audit --json --ignore-scripts`를 실제 조회했다. 최초 제한 환경의 직접 fetch는 실패했지만 네트워크 허용 재조회는 성공했다. audit 보고 취약 항목은 **0건**(289 의존 항목 집계)이다. 이는 npm 공지 매칭 결과이며 전체 시스템 안전성이나 미공개 취약점 부재를 의미하지 않는다. outdated의 후보 존재 종료 상태와 audit 성공은 구분한다.

Maven Central metadata에서 아래 직접 고정 라이브러리 후보를 확인했다. Maven metadata의 release에도 RC/Milestone이 포함될 수 있으므로 그대로 채택하지 않았다. 백엔드의 현재 실제 resolved tree/새 OSV 감사, 새 도구 설치, 빌드·테스트·브라우저 회귀, 운영 Java/DB/FTP/OS 버전 조회는 이번에 수행하지 않았다. 과거 감사 수치를 현재 취약점 수로 인용하지 않는다.

PATH의 Node/npm은 22.17.1/10.9.2였고 프로젝트 전용 고정값 22.23.4/10.9.9와 달랐다. `.tools`에는 전용 Node/JDK 디렉터리가 있다. 이번 npm 조회는 PATH 도구로 실행했으며, 다음 기준 검증은 프로젝트 전용 도구를 명시해야 한다.

## 기반과 백엔드 목표

| 대상 | 현재 선언/고정값 | 목표와 처리 |
|---|---|---|
| Node | 22.23.4 | **26.13.1 LTS**. 22를 당분간 유지해야 할 경우 22.23.5는 임시 패치 후보 |
| npm | 10.9.9 | **12.2.2** 후보. Node 배포본 포함 버전과 engines, npm ci/lockfile 재현성 확인 |
| Java | Microsoft 17.0.21.0.2, toolchain 17 | **Microsoft JDK 25.0.5.0.2 LTS** 후보. 운영 실행 JDK와 컴파일 목표를 함께 결정 |
| Gradle | Wrapper 5곳 8.14.6 | **9.9.1**. JDK 25 실행 지원, 플러그인·생성 소스 DSL·검증 스크립트 호환성 확인 |
| Boot | 4.1.2 | 공식 현재 문서가 4.1.2이므로 유지. 전환 전에 최신 안정 패치 재확인 |
| springdoc | 3.2.0 | 공식 현재 문서와 일치, 유지 및 `/v3/api-docs` 검증 |
| MyBatis starter/test | 4.0.0 | **4.1.0** 후보. Boot 4.1·테스트 starter와 함께 정렬 |
| OpenFeign QueryDSL | 5.6.1, JPA/APT jakarta classifier | **7.7** 전환. 최소 Java·Hibernate 지원, classifier/좌표·APT 변경을 먼저 확인. 단순 숫자 치환 금지 |
| Commons Net | 3.9.0 (API/admin/core 반복) | **3.13.0**, FTP 전송·삭제·장애·복구 큐 회귀 |
| ModelMapper | 3.2.0 (API/admin) | **3.2.8**, DTO 변환·중첩/지연 로딩 검증 |
| Thumbnailator | 0.4.20 | **0.4.21**, 이미지 형식·회전·원본/썸네일·실패 보상 검증 |
| JJWT | api/impl/jackson 0.12.6 (세 모듈) | **0.13.0** 함께 정렬. 서명·만료·잘못된 토큰·기존 토큰 검증 및 Jackson 2/3 경계 확인 |
| Spring dependency-management plugin | 1.1.7 | 조회된 release와 일치, Gradle 9 실제 호환성 검증 |
| Kotlin plugin | 2.2.0, core에 적용 | `.kt` 소스 검색 결과 없음. 실제 태스크/간접 요구 확인 후 제거 우선. metadata의 2.5.0-RC 채택 금지 |
| FTPServer / MINA (테스트) | 1.2.1 / API 명시 2.2.10 | FTPServer 1.2.1 유지. MINA 3.0.0-M2 제외, 확인한 2.2 안정 계열 마지막은 2.2.10. admin 전이 선택값도 별도 확인 |
| OGNL constraint | admin 3.4.13 | 보안 사유가 있는 기존 constraint 보존. resolved tree·공식 공지 확인 없이 제거 금지 |
| MySQL 검증 환경 | 8.4.13 | 공식 안정 릴리스와 일치, 유지. 8.4.13.1은 아직 미출시. 운영 DB는 미확인 |

Java/Gradle은 중간에 Java 21을 반드시 거칠 필요는 없다. 현재 JDK 17에서 Wrapper를 9로 정리하고 이어서 JDK 25 및 모든 모듈의 컴파일 기준을 통일하는 순서를 우선 검토한다. common-entity 등 명시 toolchain이 없는 모듈도 함께 확인한다. 기존 Gradle 8.14.6을 JDK 25에서 바로 실행한다고 가정하지 않는다.

QueryDSL은 Java 기반 전환 뒤 별도 기능 묶음으로 진행한다. 7.7의 최신성은 확인했으나 현 프로젝트에서 호환된다고 입증하지 않았다. Q클래스 재생성, 정렬 허용 목록, 검색·페이지·조인·동적 쿼리·트랜잭션 회귀가 완료 조건이다. 5.6.1을 유지해야 한다면 구체적인 실패 원인과 재평가 조건을 기록한다.

## 프론트 전체 직접 의존성

현재 값은 lockfile이며 목표는 공식 npm latest 조회 결과다. 버전 범위 `^`가 있어도 잠금 파일이 자동 갱신되지는 않는다.

| 대상 | 현재 | 목표 |
|---|---|---|
| React / React DOM | 19.1.1 / 19.1.1 | 19.3.1 / 19.3.1 |
| React types / DOM types | 19.1.11 / 19.1.7 | 19.3.0 / 19.3.0 |
| Vite / plugin-react | 7.3.7 / 4.7.0 | 8.3.8 / 6.3.0 |
| Tailwind / @tailwindcss/vite | 4.3.3 / 4.3.3 | 4.3.5 / 4.3.5 |
| ESLint / @eslint/js | 9.39.5 / 9.39.5 | 10.15.0 / 10.0.1 |
| react-hooks / react-refresh lint plugins | 5.2.0 / 0.4.20 | 7.1.1 / 0.5.7 |
| globals | 16.3.0 | 17.14.0 |
| Axios | 1.21.0 | 1.21.1 |
| React Router DOM | 7.18.4 | 7.18.5 |
| TanStack React Query | 5.85.5 | 5.107.1 |
| Zustand | 5.0.8 | 5.1.0 |
| Day.js | 1.11.13 | 1.11.23 |
| react-toastify | 11.0.5 | 11.2.0 |
| react-icons | 5.5.0 | 5.7.0 |
| lucide-react | 0.541.0 | 1.73.0 |
| framer-motion | 12.23.12 | 14.14.0 |
| @tosspayments/tosspayments-sdk | 2.3.7 | 2.10.0 |
| 고정/가변 Noto Sans KR | 각각 5.2.6 | 사용하는 패키지 5.3.1, 미사용 가변 패키지는 제거 후보 |
| @tosspayments/sdk | 1.3.1 | outdated 후보 없음. v2 실제 import만 발견, 전역/동적 참조 확인 후 v1 제거 후보 |
| AOS | 2.3.4 | outdated 후보 없음. 실제 사용 중, 유지 또는 Motion 통합 별도 결정 |
| jwt-decode | 4.0.0 | outdated 후보 없음, 유지 |

Vite 8은 Rolldown/Oxc로 빌드 기반이 바뀐다. plugin-react 6.3.0의 Vite peer는 `^8.0.0`, Tailwind Vite 4.3.5는 Vite 8을 허용한다. plugin-react의 Oxc/Babel/Compiler peer는 optional 여부와 실제 설정을 추가 확인해 필요한 것만 설치한다. 현재 단순 react()/tailwindcss() 설정 및 검증용 Vite 호출 양쪽을 검증한다.

ESLint 10.15.0은 Node `^20.19.0 || ^22.13.0 || >=24`를 요구하며 hooks 7.1.1은 ESLint 10 peer를 허용한다. ESLint와 @eslint/js의 최신 버전 숫자는 서로 다르므로 같은 숫자로 강제하지 않는다. 새로운 hooks 규칙 위반은 일괄 비활성화하지 않고 기능 변경이 필요한지 구분한다.

Motion 14와 Lucide 1은 별도 메이저 묶음으로 올려 아이콘 export/이름, SVG 크기·stroke, 애니메이션·감소 모션 동작을 확인한다. Motion 패키지 이름 변경이나 AOS 통합은 최신화에 필수라고 가정하지 않는다.

## 적용 순서와 완료 조건

| 순서 | 구현·검증 묶음 | 완료 조건 |
|---|---|---|
| 1 | 현재 전용 도구로 기준 검증 후 Node 26/npm 12 기반 정리 | toolchain JSON·SHA256·.nvmrc·.node-version·engines·packageManager·설치/검증 안내 일치. 새 npm ci, auth 테스트·lint·검증용 build, Core 통과 |
| 2 | React 19.3 및 같은 메이저 프론트 라이브러리 | 로그인/갱신·401, 라우트/새로고침·쿼리 캐시·상태·날짜·알림 회귀. lockfile 재감사 |
| 3 | Vite 8/plugin-react 6/Tailwind 패치 | 개발 서버·HMR·환경변수 격리·정적 자산·빌드·preview 및 주요 화면/모바일 CSS 확인 |
| 4 | ESLint 10 및 관련 플러그인 | peer 충돌 없음, lint 통과, auth 테스트와 build 유지 |
| 5 | Gradle 9/JDK 25와 불필요 Kotlin 정리 | Wrapper 5곳/해시·도구 JSON·모든 모듈 컴파일 기준 일치. 독립 캐시 Core/All·실행 JAR·DB validate·백업 복구 통과 |
| 6 | 백엔드 개별 라이브러리·MyBatis 정렬 | FTP/사진·복구 큐, DTO, JWT·가입/인증, admin CSRF/권한, OpenAPI 회귀 및 실제 resolved tree 재감사 |
| 7 | QueryDSL 7.7 | JPA/APT 정렬·Q클래스 생성·검색/잘못된 정렬 거부·페이지·주문/쿠폰 동시성 회귀, All 통과 |
| 8 | Motion/Lucide 최신화·미사용 패키지 정리 | 주요 화면·아이콘·모바일·애니메이션 회귀, 제거 후 import/번들 오류 없음 |
| 9 | Toss v2 2.10과 v1 제거 | 테스트 결제 위젯 초기화·성공/실패/취소·새로고침/재시도·승인 중복 방지/복구 확인. 실제 승인 대역 검사와 외부 테스트 결제를 구분 |

위 순서는 의존 관계상 권장 순서다. 각 묶음 시작 전 프로젝트 규칙에 따라 사용자 진행 확인을 받는다. 구현 단계에 커밋·푸시가 포함돼 승인되면 각 기능 검증 → 선택 스테이징 → 커밋 → 원격 이력 확인 → 일반 푸시 → 반영 확인 순서로 진행한다. 현재 쿠폰/주문 등 기존 미커밋 변경과 공통 검증 스크립트를 섞어 커밋하지 않으며, 겹치는 부분은 먼저 diff를 분리한다.

## 운영·외부 의존성과 유지 관리

현재 admin static은 자체 CSS/JS/SVG이며 과거 문서의 jQuery/Bootstrap vendor 묶음을 현재 사용 구성으로 취급하지 않는다. Google/Kakao OAuth, Toss, Daum 주소 CDN, FTP/NAS는 패키지 최신화와 별개로 정책·API·TLS·허용 도메인·실패/타임아웃을 확인해야 한다. Commons Net 업데이트만으로 FTP가 암호화되지는 않는다.

검증 MySQL 8.4와 운영 DB가 같다고 가정하지 않는다. 최신 기반 원칙에도 DB는 지원 중인 LTS를 우선하며, Innovation 계열로 즉시 전환할 필요는 없다. 운영 데이터 이전과 배포는 이번 계획 및 다음 라이브러리 구현 승인에 자동 포함되지 않는다.

CI는 SHA로 고정한 checkout/upload-artifact와 Windows 2025를 사용한다. 버전 주석만으로 최신 여부를 확정하지 않았으며, Actions/실행기/PowerShell도 후속 공급망 점검 대상이다. 이후 정기적으로 npm outdated/audit, Maven 실제 선택 버전·공지, LTS 지원 상태를 확인하고 월별 일반 업데이트·긴급 보안 업데이트를 나눠 처리한다. 자동 머지는 도입하지 않는다.

## 공식 근거

- [Node 공식 릴리스](https://nodejs.org/en/blog/release), [npm registry](https://registry.npmjs.org/), [Maven Central](https://repo.maven.apache.org/maven2/)
- [Microsoft JDK 다운로드와 해시](https://learn.microsoft.com/en-us/java/openjdk/download), [Java LTS 정책](https://www.oracle.com/java/technologies/java-se-support-roadmap.html)
- [Gradle 현재 버전 JSON](https://services.gradle.org/versions/current), [Gradle 9 전환](https://docs.gradle.org/current/userguide/upgrading_major_version_9.html)
- [Boot 요구사항](https://docs.spring.io/spring-boot/system-requirements.html), [springdoc](https://springdoc.org/), [MyBatis](https://mybatis.org/spring-boot-starter/mybatis-spring-boot-autoconfigure/)
- [QueryDSL 릴리스](https://github.com/OpenFeign/querydsl/releases), [JJWT 릴리스](https://github.com/jwtk/jjwt/releases), [Commons Net](https://commons.apache.org/proper/commons-net/changes.html)
- [Vite 8 전환](https://vite.dev/guide/migration), [React 버전](https://react.dev/versions), [ESLint 10 전환](https://eslint.org/docs/latest/use/migrate-to-10.0.0)
- [MySQL 8.4 릴리스](https://dev.mysql.com/doc/relnotes/mysql/8.4/en/)
