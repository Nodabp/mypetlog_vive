# 전체 시스템·의존성 진단 및 후속 계획

이 문서는 업데이트 전 진단 기록이다. 이후 정렬 입력 보호와 검증 도구 구현·검증 결과는
[후속 작업 결과](SEARCH_SORT_VERIFICATION_2026-10-27.md)를 참고한다. 그다음 도구·프론트 업데이트 결과는
[보안 업데이트 기록](TOOLCHAIN_FRONTEND_UPDATE_2026-10-27.md)에 있다. 아래의 버전·감사 수치는 업데이트 전 기준이다.
이후의 백엔드 지원 계열 전환은 [Boot 4 전환 결과](BACKEND_BOOT4_UPGRADE_2026-10-27.md)를 참고한다.

기준일: 2026-10-27, 프로젝트: `C:/lbm/Project/mypetlog_vive`, HEAD: `cf368a2`의 현재 미커밋 변경 포함.

## 판단

현재 채팅에는 직전 검증 기준과 제한 사항이 남아 있어 새 세션이 필요하지 않다. 이번에는 전체 구성·의존성을 진단하고 업데이트 계획을 수립했다. 제품 코드, 의존성 선언·잠금 파일, DB, 개인 설정 및 AGENTS.md는 변경하지 않았다.

기존 테스트 121개 통과는 현재 구현의 비교 기준이다. 이번 진단은 해당 테스트를 다시 실행한 결과가 아니며, 보안·지원 상태까지 통과했다는 뜻도 아니다. 기능 검증만 계속 확대하기 전에 아래의 위험 조치와 검증 재현성을 정리해야 한다.

## 시스템 구성과 확인한 버전

| 영역 | 현재 구성·실제 확인 버전 | 판단 |
|---|---|---|
| 고객 화면 | React·React DOM 19.1.1, Router DOM 7.8.2, Axios 1.11.0, Zustand 5.0.8 | 브라우저 SPA, 직접 의존성 보안 업데이트 우선 |
| 프론트 빌드 | Vite 7.1.3, Tailwind·Vite 플러그인 4.1.12, ESLint 9.34.0 | 개발 서버·빌드 공급망도 별도 조치 대상 |
| Node·npm | 로컬 Node 22.17.1, npm 10.9.2 | Node 보안 패치 갱신 우선, 프로젝트 엔진·버전 고정 없음 |
| API | Spring Boot 3.5.4, MVC·Security·JPA·MyBatis·WebSocket, WebClient | DB·JWT·OAuth·FTP·Toss 의존 |
| 어드민 | Spring Boot 3.5.4, MVC·Thymeleaf·Security·JPA·MyBatis | 자체 폼 로그인과 정적 vendor 자산 보유 |
| 공통 | common-core, common-entity | 공통 설정·FTP·JWT·페이지 처리 및 JPA 엔티티·QueryDSL Q클래스 생성 |
| Java | 로컬 Oracle JDK 17.0.12 | Java 17을 유지하면서 최신 보안 패치 배포판 검토 |
| Gradle | 루트·entity 8.14, API·admin·core의 별도 Wrapper 8.14.3 | 공식 8.14.6 패치 및 실행 진입점 통일 우선 |
| Kotlin 플러그인 | 2.2.0, common-core에 적용 | 기존 검증 시 Kotlin 소스 없음; 필요성 확인 후 유지·제거 판단 |
| 로컬 검증 DB | MySQL 8.0.43 | 8.0 계열 EOL, 별도 MySQL 8.4 LTS 검증 환경 계획 필요 |
| 외부 연동 | Google/Kakao OAuth, FTP/NAS, Toss 결제, Daum 우편번호 스크립트 | 이번 실제 접속·결제·파일 변경은 수행하지 않음 |

운영 서버의 Java·Node·DB·프록시·OS 버전은 조회하지 않았다. 로컬 버전을 운영 버전으로 간주하지 않는다.

## 실행한 취약점·업데이트 조사

### 프론트 npm

공개 레지스트리에 `npm audit --json`, `npm outdated --json`을 실제 조회했다. 첫 샌드박스 실행은 DNS 제한으로 실패했고, 권한을 확보한 재실행에서 아래 결과를 얻었다. audit의 종료 코드 1은 취약점 보고이며, outdated의 종료 코드 1은 업데이트 후보 존재를 의미한다.

- 취약 패키지 항목 20개: critical 1, high 15, moderate 3, low 1.
- 이 숫자는 패키지별 감사 집계이며, 서로 다른 CVE 수나 실제로 악용 가능한 취약점 수가 아니다.
- 직접 의존성 중 Axios, React Router DOM, Vite가 보고됐다.
- critical인 `tar 7.4.3`은 `@tailwindcss/oxide` 경로의 빌드 도구 의존성이다. 고객 브라우저에 tar 파서를 제공한다는 뜻이 아니다.
- `follow-redirects`·`form-data`는 Axios의 Node 측 의존성이다. SPA 사용과 Node HTTP 어댑터 사용 조건을 구분해야 한다.
- `@tailwindcss/vite`가 일반 dependencies에 있어 Vite·PostCSS 등도 lockfile에서 dev 전용으로 표시되지 않는다. `--omit=dev` 결과만으로 브라우저 공격 표면을 분류할 수 없다.
- Router의 SSR·Meta 전용 공지는 사용 여부를 별도로 확인해야 한다. 이번에는 모든 공지의 도달 가능성을 판정하지 않았다.

Axios 공식 공지에는 1.20.0의 수정이 있으므로 단순히 과거의 첫 수정 버전만 목표로 삼지 않는다. [Axios 공식 보안 공지](https://github.com/axios/axios/security/advisories/GHSA-j8rh-479h-cp32)

조회 시점의 후보는 아래와 같다. Wanted는 package.json 범위 내 후보이고, 호환성·취약점 해소가 검증됐다는 뜻은 아니다.

| 대상 | 현재 | Wanted | 적용 계획 |
|---|---|---|---|
| Axios | 1.11.0 | 1.21.0 | 첫 보안 업데이트 묶음, 인터셉터·쿠키·401 재시도 회귀 검증 |
| React Router DOM | 7.8.2 | 7.18.4 | 같은 메이저에서 경로·권한·새로고침 회귀 검증 |
| Vite | 7.1.3 | 7.3.7 | Vite 8 전환과 분리, 플러그인 peer 범위 확인 |
| Tailwind·Vite 플러그인 | 4.1.12 | 4.3.3 | 관련 node·oxide·tar 잠금 결과까지 재감사 |
| React·React DOM | 19.1.1 | 19.3.1 | 보안·호환성 필요성을 확인해 함께 갱신, 단순 최신화는 후순위 |
| Toss v2 SDK | 2.3.7 | 2.10.0 | 결제 전용 작업에서 테스트 환경·실패·취소 흐름과 검증 |

ESLint 10, Vite 8, plugin-react 6, React Hooks 플러그인 7 등 메이저 전환은 보안 패치와 함께 일괄 적용하지 않는다. 전체 조회표는 같은 날짜의 의존성 목록 문서를 참고한다.

### 백엔드 Maven

앱을 실행하지 않고 Gradle 캐시에서 각 모듈의 runtimeClasspath와 annotationProcessor를 읽었다.
362개 모듈·구성 항목에서 플랫폼 BOM을 포함한 고유 Maven 좌표 169개를 수집해 OSV API에 이름·버전만 조회했다.

- 36개 좌표에서 철회되지 않은 공지 ID 130개가 매칭됐다. CVE alias도 고유 130개로 집계됐다.
- 공지별 DB severity: critical 14, high 44, moderate 59, low 13. npm의 패키지별 집계와 더하지 않는다.
- 이는 버전 범위 매칭이다. 실제 공격 재현, 각 공지의 구성 조건 충족, 모든 항목의 실행 JAR 포함 여부는 판정하지 않았다.
- devtools와 annotation processor·공통 모듈 단독 구성도 조사 범위에 있다. 운영 JAR의 취약점 수로 그대로 보고할 수 없다.
- 전체 패키지별 공지 ID는 `DEPENDENCY_ADVISORIES_2026-10-27.md`에 기록했다.

대표 실제 선택 버전은 Framework 6.2.9, Security 6.5.2, Tomcat 10.1.43, Netty 4.1.123.Final,
Jackson 2.19.2, Hibernate 6.6.22.Final, MySQL Connector/J 9.3.0이다. 선언 버전만으로 조사하지 않았다.

Security 6.5.2는 보안 응답 헤더 누락 공지의 영향 범위에 포함된다. 공식 수정 6.5.9는 이 한 공지의 수정 기준이며 전체 진단의 최종 목표 버전은 아니다. API·어드민의 헤더 회귀 검증을 추가해야 한다. [Spring 공식 CVE-2026-22732](https://spring.io/security/cve-2026-22732/)

## 우선 처리할 구조·지원 문제

1. **QueryDSL 정렬 입력 제한:** BoardService, ShopProductService, ShopOrderService가 정렬 속성을 `PathBuilder.getComparable`에 전달한다. 공통 SearchRequest와 PaginationUtils에는 정렬 필드 허용 목록이 없다. 외부 정렬 문자열이 쿼리 표현식으로 이어지는 경로를 우선 제한하고 잘못된 필드를 400으로 거부해야 한다. 실제 공격 성공은 검증하지 않았다. 5.1.0으로만 통일해도 해결됐다고 볼 수 없다. [발견 기관의 CVE-2024-49203 분석](https://www.csirt.sk/wp-content/uploads/2024/11/CVE-2024-49203_ENG.pdf)
2. **Boot 3.5 OSS 지원 종료:** 공식 발표에서 3.5.16이 마지막 OSS 릴리스라고 명시한다. 3.5.4 → 3.5.16은 단기 완화 후보이며 장기 해결로 취급하지 않는다. 지원 중인 Boot 4 계열로의 전환 또는 상용 지원 여부를 검토해야 한다. [공식 3.5.16 발표](https://spring.io/blog/2026/06/25/spring-boot-3-5-16-available-now/)
3. **메이저 전환 의존 관계:** Boot 4에서는 Jackson·Security·Hibernate·starter 구성·테스트 변경과 QueryDSL 호환성을 함께 검토해야 한다. MyBatis 공식 표는 Boot 4에 starter 4.0 계열, Boot 3.2~3.5에 3.0 계열을 대응시킨다. 버전 문자열만 일괄 치환하지 않는다. [Boot 전환 안내](https://github.com/spring-projects/spring-boot/wiki/Spring-Boot-4.0-Migration-Guide), [MyBatis 요구사항](https://mybatis.org/spring-boot-starter/mybatis-spring-boot-autoconfigure/)
4. **버전 혼용:** API에서 QueryDSL JPA 5.0.0·core 5.1.0, entity·annotation processor에서 5.0.0, admin에서 5.1.0이 선택된다. Gson은 API·core 2.10.1/admin 2.13.1, Lombok processor도 1.18.28/1.18.38로 다르다. JPA·core·APT와 생성된 Q클래스를 함께 검증하며 버전 정책을 통일해야 한다.
5. **springdoc 조합:** 현재 Boot 3.5.4·springdoc 2.7.0은 공식 Boot 3.5 권장 표의 2.8~2.10 범위 밖이다. 기동 성공만으로 API 문서 생성 성공을 판단하지 않는다. Boot 3 유지 시 맞는 2.x, Boot 4 전환 시 3.x를 검증한다. [공식 호환 표](https://springdoc.org/v2/)
6. **도구 보안 패치:** Node는 22 계열을 유지해 22.23.4 또는 이후 패치를 우선 평가하고, JDK는 17.0.21 또는 이후 보안 패치 배포판을 검토한다. Gradle Wrapper는 현재 별도 버전을 8.14.6으로 통일하는 후보를 평가한다. 시스템 설치는 변경하지 않았다. [Node 보안 릴리스](https://nodejs.org/en/blog/vulnerability/october-2026-security-releases), [JDK 17 패치](https://www.oracle.com/java/technologies/javase/17-0-21-relnotes.html), [Gradle 8.14.6](https://docs.gradle.org/8.14.6/release-notes.html)
7. **DB 지원 종료:** 로컬 MySQL 8.0은 공식 EOL이다. 별도 8.4 LTS에서 스키마 생성·validate·선택 통합 테스트·백업/복구를 확인한 뒤 전환한다. 기존 데이터 디렉터리나 서비스에 바로 업그레이드하지 않는다. 운영 DB 버전은 미확인이다. [MySQL 공식 8.0 릴리스 노트](https://dev.mysql.com/doc/relnotes/mysql/8.0/en/)

## 어드민 정적 자산과 연동 점검

- 파일 헤더에서 jQuery 3.6.0, Bootstrap 5.1.3, Chart.js 2.9.4, datalabels 0.6.0, Select2 4.0.13, typeahead.js 0.11.1을 식별했다.
- 여섯 npm 이름·버전을 OSV에 추가 조회했으며 매칭 공지는 0개였다. 이는 번들의 무결성·지원 상태·전체 자산의 안전성을 보증하지 않는다.
- vendor.bundle.base.js는 로그인·인덱스 템플릿에 참조된다. npm/Maven lockfile만으로 관리되지 않는 버전 목록과 교체 절차가 필요하다.
- Chart.js와 datalabels는 등록 API가 함께 바뀌므로 묶어서 화면 회귀 검증한다. 단순 최신 파일 교체는 피한다. [플러그인 공식 전환 안내](https://chartjs-plugin-datalabels.netlify.app/guide/migration.html)
- Toss SDK v1·v2가 함께 설치돼 있지만 src의 실제 import는 v2만 발견했다. v1 제거 후보로 분류하며, 번들·동적 참조를 추가 확인한 뒤 삭제한다.
- 가변·고정 Noto 폰트 패키지가 함께 있고 실제 정적 import는 고정 폰트다. 중복 설치 정리는 보안 조치 다음으로 배치한다.
- FTPClient를 사용하며 TLS 적용은 해당 연결 코드에서 확인되지 않았다. 실제 전송망·서버 지원을 확인해 FTPS/SFTP 등 전송 정책을 검토한다.
- API는 GET /api/**를 전역 허용하고 일부 컨트롤러가 별도 소유권 검사한다. 어드민 폼 로그인은 CSRF를 비활성화한다. 의존성 갱신과 별도로 엔드포인트별 권한·CSRF·쿠키 검토가 필요하다. 전체 취약 여부는 이번에 판정하지 않았다.
- Daum 우편번호 CDN 스크립트와 실제 OAuth·Toss·FTP 성공·실패·타임아웃 동작은 이번 미검증이다.

## 다음 작업 순서와 완료 조건

| 순서 | 작업 묶음 | 완료 조건 |
|---|---|---|
| 1 | 검증 도구 저장소 관리 + 정렬 입력 보호 | 비밀값 없는 scripts로 기존 선택 검증을 실행 가능, 세 검색 경로의 허용 정렬·잘못된 입력·정상 페이징 테스트 통과 |
| 2 | Node/JDK/Gradle 보안 패치와 버전 고정 | 패치된 도구에서 설치·컴파일·기존 121개 비교 검증 및 JAR 기동 성공; 시스템 공용 설치 변경은 별도 범위로 처리 |
| 3 | 프론트 보안 업데이트 | Axios·Router·Vite·Tailwind 묶음별 잠금 변경, audit 재검사, 인증·라우팅·파일·스타일 회귀 확인; 잔여 항목은 사유·기한 기록 |
| 4 | 백엔드 지원 버전 전환 검증 | Boot 4 후보 조합의 MyBatis·springdoc·Jackson·Security·QueryDSL 호환성 확인, 단기 3.5 패치 필요 여부 결정; 이후 BOM·수동 핀 통합 및 관련 회귀 검증 |
| 5 | 별도 MySQL 8.4 LTS 환경 검증 | validate·합성 데이터 통합 테스트·백업 복구 성공; 기존 DB 보존 |
| 6 | 어드민 자산·권한 및 외부 연동 검증 | 실제 쓰는 자산 목록 확정, 어드민 로그인·권한·CSRF·화면, OAuth·FTP·주소·결제 테스트 환경 검증 |
| 7 | 업무 흐름·CI 완성 | 게시판·쇼핑·주문·어드민 시나리오와 독립 픽스처 보강, 깨끗한 체크아웃에서 자동 설치·검사·테스트·빌드 성공 |

지원 계열 전환 설계와 검증 도구 정리는 같은 변경에 한꺼번에 섞지 않는다. 보안 조치가 끝나기 전 운영 배포 합격 판정은 내리지 않는다.

## 산출물·한계

버전·패키지별 전체 목록: `DEPENDENCY_INVENTORY_2026-10-27.md`.
백엔드 매칭 공지 목록: `DEPENDENCY_ADVISORIES_2026-10-27.md`.
원본 npm·OSV JSON 및 임시 조사 도구는 Git 제외된 `mypetlog-main/build/verification/`에 보존했다.

이번 변경은 진단 문서와 임시 조사 도구뿐이다. 의존성 설치·업데이트, 앱/DB 기동, 테스트 재실행,
운영·NAS 접속, 원격 CI 조회·설정, 커밋·푸시는 수행하지 않았다. 취약점 매칭을 해결 완료로 표시하지 않는다.
