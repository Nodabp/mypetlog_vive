# 백엔드 지원 계열 전환·호환성 검증 결과

이후 QueryDSL 잔여 공지 대응과 배포판 전환은 [후속 검토](QUERYDSL_SECURITY_REVIEW_2026-10-27.md)에 기록했다.

2026-10-27, `C:/lbm/Project/mypetlog_vive`의 현재 미커밋 변경을 보존하며 수행했다.
기준 HEAD는 `cf368a2`이며 새 커밋·푸시는 하지 않았다. 새 세션 없이 현재 채팅·모델을 유지했다.

## 결과와 선정 근거

API·어드민·공통 모듈을 Spring Boot 3.5.4에서 지원 계열인 4.1.2로 전환했다.
먼저 개인 설정을 제외한 시험 복사본에서 검증한 뒤 기존 파일 27개의 내용을 백업하고,
파일 해시가 바뀌지 않았는지 확인해 후보 28개 파일을 현재 코드에 반영했다. 이후 OGNL 보안 패치와 템플릿 테스트를 추가했다.

Boot 3.5의 마지막 OSS 패치로만 옮기는 방법은 장기 지원 문제를 해결하지 못한다. 지원 중인 4.1 계열이
기존 Java 17·Gradle 8.14.6으로 실행 가능하고, 시험 코드에서 실제 검증을 통과해 이 조합을 선택했다.
Jackson 2 임시 호환 모듈 대신 앱 JSON을 Jackson 3으로 전환했다.

근거: [Boot 요구사항](https://docs.spring.io/spring-boot/system-requirements.html),
[Boot 4 전환 안내](https://github.com/spring-projects/spring-boot/wiki/Spring-Boot-4.0-Migration-Guide),
[JSON 지원 안내](https://docs.spring.io/spring-boot/reference/features/json.html).

## 적용한 조합과 실제 선택 버전

| 항목 | 이전 | 전환 후 |
|---|---|---|
| Spring Boot | 3.5.4 | 4.1.2 |
| Spring Framework | 6.2.9 | 7.0.10 |
| Spring Security | 6.5.2 | 7.1.2 |
| Hibernate ORM | 6.6.22.Final | 7.4.13.Final |
| Tomcat | 10.1.43 | 11.0.27 |
| 앱 JSON | Jackson 2.19.2 | Jackson 3.1.7 |
| JJWT 내부 Jackson 2 | 2.19.2 | Boot BOM 관리 2.21.7 |
| MyBatis Starter | 3.0.5 | 4.0.0 |
| springdoc | 2.7.0 | 3.2.0 |
| QueryDSL JPA·core·APT | 5.0.0/5.1.0 혼용 | 5.1.0 통일 |
| Lombok processor | 1.18.28/1.18.38 혼용 | 1.18.48 통일 |
| Jakarta Persistence·Validation·Annotation | 일부 독립 버전 지정 | Boot BOM 관리 3.2.0·3.1.1·3.0.0 |
| JUnit | 모듈별 수동 버전 포함 | Boot BOM 관리 6.0.3 |
| Gson | 2.10.1/2.13.1 혼용 | 2.13.2 |
| Thymeleaf·layout dialect | 3.1.3.RELEASE·3.1.0 | 3.1.5.RELEASE·4.0.1 |
| OGNL | 3.3.4 | 3.4.13 |

Boot·QueryDSL·springdoc·MyBatis의 주요 버전은 `mypetlog-main/gradle.properties`로 모았다.
프레임워크 플러그인은 settings.gradle에서, 나머지 관리 대상은 동일 Boot BOM에서 버전을 받는다.
어드민의 OGNL은 보안 수정 버전을 dependency constraint로 지정했다.

MyBatis·springdoc 조합은 각각의 공식 호환 표를 확인했다.
[MyBatis 요구사항](https://mybatis.org/spring-boot-starter/mybatis-spring-boot-autoconfigure/),
[springdoc 호환 표](https://springdoc.org/).

## 코드·검증 도구 변경

- Boot 4에서 이동한 EntityScan·자동 설정·MockMvc·TestRestTemplate 패키지를 반영했다.
- HTTP 통합 테스트에 AutoConfigureTestRestTemplate와 필요한 모듈을 추가했다. JUnit 6의 MediaType 이름 충돌은 명시적 import로 해결했다.
- Security 7의 DaoAuthenticationProvider 생성자에 UserDetailsService를 전달한다. 기존 인증·권한 정책 자체는 변경하지 않았다.
- 앱의 ObjectMapper·TypeReference·JSON 예외를 Jackson 3 패키지로 전환했다. JSON 어노테이션은 공식 정책대로 com.fasterxml.jackson.annotation을 유지했다.
- `spring.jackson.use-jackson2-defaults=true`로 HTTP 기본 동작을 기존 계약에 맞췄다. JsonUtils는 ISO 날짜 문자열·정밀한 숫자 값을 보존하도록 builder를 사용한다.
- JJWT가 요구하는 Jackson 2 라이브러리는 별도로 남는다. 앱에 Jackson 2 호환 자동 설정이나 ObjectMapper 빈을 추가하지 않았다.
- 어드민의 OAuth 자동 설정 제외 클래스 이름을 갱신했다. 개인 설정을 API·어드민에서 분리하는 기존 정책은 유지했다.
- API의 외부 HTTP 호출에는 WebClient starter를 사용한다. MVC 서버에 불필요한 WebFlux 서버 자동 설정을 추가하지 않았다.
- JsonUtils 저장 형식 테스트 3개와 어드민 Spring 표현식·HTML 이스케이프 테스트 1개를 추가했다.
- 검증 도구에 작업 폴더 내부 BackendDirectory 시험 옵션, 새 테스트 선택, OpenAPI 생성 및 nosniff 응답 헤더 확인을 추가했다.

## 실제 검증 결과

| 검증 | 결과 |
|---|---|
| 시험 복사본: 기본 테스트 | 최초 65개 통과 |
| 시험 복사본: 전용 DB·contextLoads | 68개 통과 |
| 시험 복사본: API·어드민 JAR | 기동 및 HTTP 200·401 성공 |
| 최종 현재 코드: 프론트 API 대역 테스트 | 15개 통과 |
| 최종 현재 코드: DB 없는 백엔드 테스트 | 66개 통과 |
| 최종 현재 코드: 전용 DB·contextLoads | 68개 통과 |
| 최종 현재 코드: 프론트·API·어드민 빌드 | 성공 |
| 최종 JAR: Hibernate validate | 두 앱 성공, 기존 스키마 변경 없음 |
| 어드민 GET /login | HTTP 200 |
| API 미인증 POST | HTTP 401 |
| GET /v3/api-docs | HTTP 200, OpenAPI 3.1.0, 인증 로그인 경로 포함 |
| 어드민 로그인·API 401의 X-Content-Type-Options | nosniff 확인 |
| 최종 어드민 JAR의 OGNL | ognl-3.4.13.jar 확인 |
| 두 JAR의 개인 설정 파일명 검사 | 일치 항목 0 |
| 종료 후 13306·8081·8082·5173 포트 리스너 | 0 |
| 최종·시험 실행 로그/JUnit/요약의 로컬 자격증명 값 및 JWT 형태 문자열 | 각각 0 |

최종 실행에서 중복 재실행을 더하지 않은 선택 테스트 총수는 **149개**다.
프론트 15개 + 백엔드 134개이며 실패·오류·건너뜀은 없다. 직전 145개에 JSON 3개·템플릿 1개를 추가했다.

실제 DB는 기존 전용 `127.0.0.1:13306/mypetlog_integration`만 사용했다.
새 스키마 생성·수정이나 기존 데이터 이전은 하지 않았다. 기존 합성 데이터 생성·정리 및 롤백 방식의 테스트를 사용했다.
새 API JSON 매퍼에서도 passwordHash 미노출·인증 실패·토큰 만료·로그아웃·가입·정보/주소 수정·반려동물 회귀 테스트가 통과했다.

초기 시험에서는 제거된 Security 생성자, Jackson TypeReference, 테스트 패키지 이동과 JUnit 이름 충돌을 발견해 수정했다.
처음 offline 시험에 필요한 새 런타임 아티팩트가 없어 실패한 경우도 있었으며, 의존성을 준비한 뒤 재실행했다.
시험 중 실패를 최종 통과로 덮어쓰지 않고 원본 로그를 보존했다.

## 취약점 재조사와 남은 공지

동일한 runtimeClasspath·annotationProcessor 기준으로 고유 Maven 좌표 194개(플랫폼 BOM 포함)를 OSV에 조회했다.

- 전환 전: 매칭 좌표 36개, 철회되지 않은 고유 공지 ID 130개.
- Boot 전환 직후: 매칭 좌표 3개, 고유 공지 2개.
- OGNL 패치 후 최종: 매칭 좌표 2개, 고유 공지 **1개**.

남은 것은 QueryDSL JPA·APT 5.1.0에 함께 매칭되는 CVE-2024-49203이다.
앞선 작업에서 확인한 네 동적 정렬 경로는 허용 목록과 Q클래스 경로로 제한했다. 이번에도 정렬 정책·HTTP 거부·실제 DB 검증을 통과했다.
하지만 패키지 버전의 공지 매칭은 남으므로, 전체 공격 경로가 없다고 단정하거나 감사 0으로 보고하지 않는다.
다음 검토에서 추가 입력 경로와 유지되는 배포판·대체 라이브러리의 호환성을 평가해야 한다.

OGNL 공지는 조건부 방어 계층 우회이며 버전만으로 이 앱의 공격 성공을 확인한 것은 아니다.
그럼에도 수정 버전을 적용하고 Spring 템플릿 동작·이스케이프 및 실제 로그인 페이지를 재검증했다.
[OGNL 공식 보안 공지](https://github.com/orphan-oss/ognl/security/advisories/GHSA-crwc-vw2r-qr6m),
[QueryDSL 발견 기관 분석](https://www.csirt.sk/wp-content/uploads/2024/11/CVE-2024-49203_ENG.pdf).

공지 수는 버전 기준 매칭이며, 실제 취약한 기능 수·운영 JAR의 취약점 수 또는 공격 성공 수가 아니다.
최신 좌표·잔여 공지는 [전환 후 의존성 목록](BACKEND_BOOT4_DEPENDENCIES_2026-10-27.md)을 참고한다.

## 기록과 남은 작업

Git 제외 산출물은 `mypetlog-main/build/verification/` 아래에 있다.

- `boot4-probe/`: 개인 설정을 제외한 시험 소스 및 시험 기록.
- `backend-before-boot4/`, `boot4-promotion-plan.json`: 반영 전 실제 파일 내용과 해시. 이후 변경 여부를 확인하지 않고 전체 복원하지 않는다.
- `runs/20261027-124950-096/`: OGNL 패치까지 포함한 최종 All 실행 성공.
- `runs/20261027-124159-370/`: 초기 본 코드 전환 후 148개 실행 성공, OGNL 패치 전 결과와 구분한다.
- `backend-dependencies-boot4-2026-10-27.json`, `backend-osv-boot4-2026-10-27.json`: 최종 의존성·공지 원본.

남은 작업은 QueryDSL 잔여 공지 검토, 별도 MySQL 8.4 LTS 환경과 DB 초기화·스키마/복구 재현,
CI 자동화, ESLint 10 계열 전환, 어드민 권한·CSRF 및 미검증 업무·외부 연동 흐름이다.
이번에는 실제 OAuth·FTP·결제, 운영·NAS DB, 브라우저의 인증된 전체 업무 흐름·부하·동시성을 검증하지 않았다.
기존 lint 경고 29개, 큰 번들 경고, Java deprecated/unchecked 및 Gradle 9 비호환 경고도 남는다.

공용 도구 설치·개인 설정·DB 파일·AGENTS.md와 이 작업 전의 미커밋 변경을 보존했다. 운영 배포 합격 판정이나 배포는 수행하지 않았다.
