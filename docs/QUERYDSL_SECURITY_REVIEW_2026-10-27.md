# QueryDSL 잔여 공지 검토

이후 MySQL 8.4와 새 DB 준비·연속 파이프라인 검증은 [후속 결과](MYSQL84_PIPELINE_VERIFICATION_2026-10-27.md)에 기록했다.

2026-10-27, 현재 채팅과 프로젝트의 미커밋 변경을 유지하며 진행했다.

## 입력 경로 확인

전체 Java 소스(생성·빌드 디렉터리 제외)를 확인했다.

| 사용처 | 입력 처리와 정렬 |
|---|---|
| BoardService 게시글 검색·내 글 검색 | 검색어는 Q경로의 containsIgnoreCase, 날짜·ID는 값 조건. 정렬은 SearchSortPolicy.BOARD |
| ShopProductService 상품 검색 | Q경로의 값 조건. 정렬은 SearchSortPolicy.PRODUCT |
| ShopOrderService 주문 검색 | Q경로의 값 조건. 정렬은 SearchSortPolicy.ORDER |
| ShopReviewService 리뷰 검색 | Q경로의 값 조건. 정렬은 review.createdAt.desc()로 고정 |

애플리케이션 소스에서 PathBuilder, Expressions 템플릿, 동적 Path 생성,
QuerydslPredicateExecutor 및 Querydsl 바인딩 사용은 발견하지 못했다.
이 결과는 현재 소스의 해당 입력 경로에 대한 검토이며 전체 권한·업무 흐름 보안 판정이 아니다.

## 수정 배포판 선정

기존 com.querydsl 5.1.0에는 CVE-2024-49203 공지 매칭이 남는다.
OpenFeign 배포판은 5.6.1에 해당 수정이 포함됐다고 명시한다.
7.x로 함께 전환하는 대신 같은 5.x 계열의 수정 버전을 먼저 시험해 변경 영향을 제한한다.
수정은 PathBuilder의 공백 포함 속성 거부이므로 애플리케이션의 엄격한 정렬 허용 목록은 유지한다.

- [공식 보안 공지](https://github.com/OpenFeign/querydsl/security/advisories/GHSA-6q3q-6v5j-h6vg)
- [5.6.1 릴리스](https://github.com/OpenFeign/querydsl/releases/tag/5.6.1)
- [수정 코드](https://github.com/OpenFeign/querydsl/pull/742/files)

개인 설정을 제외한 시험 복사본은 Git 제외 경로인
`mypetlog-main/build/verification/querydsl-probe/`에 준비했다.
컴파일·Q클래스 생성·기존 테스트·실제 DB 및 JAR 실행을 확인한 뒤 반영했다.

## 반영 범위

- API·entity의 JPA와 entity APT 좌표를 `io.github.openfeign.querydsl`로 변경했다.
- 중앙 `gradle.properties`의 QueryDSL 버전을 5.6.1로 고정했다.
- `SearchSortPolicyTest`에 정상 동적 경로와 공백 포함 경로의 거부를 확인하는 회귀 테스트를 추가했다.
- 기존 Q클래스·쿼리 API·정렬 허용 목록을 유지했다. 수정 배포판의 간단한 검사가 입력 검증을 대체하지 않는다.

기존 파일 네 개는 `build/verification/backend-before-querydsl/`에 백업하고
`querydsl-promotion-plan.json`의 SHA256과 실제 파일이 일치할 때만 시험 복사본을 반영했다.
이 백업은 이후 변경을 확인하지 않고 일괄 복원하는 용도가 아니다.

시험 검증 기록:

- `querydsl-probe/build/verification/runs/20261027-130336-360/`: Core 기본 66개와 프론트 15개·린트·빌드 통과.
- `querydsl-probe/build/verification/runs/20261027-130534-109/`: LocalDb 68개와 JAR 스모크 통과.
- 위 시험 검증의 선택 테스트에는 새 의존성 회귀 테스트 실행을 포함하지 않는다. 실제 프로젝트의 후속 All 실행에서 함께 검증한다.

## 최종 결과

실제 프로젝트의 `build/verification/runs/20261027-130829-534/`에서 All 모드를 완료했다.

| 항목 | 결과 |
|---|---|
| 프론트 테스트 | 15개 통과 |
| 기본 백엔드 테스트 | 새 의존성 회귀 테스트 포함 67개 통과 |
| 실제 전용 DB 테스트 | 68개 통과 |
| 선택 테스트 합계 | 150개, 실패·오류·건너뜀 0 |
| 프론트 린트·빌드, API·어드민 JAR 빌드 | 통과; 기존 경고 유지 |
| JAR 실행 | 어드민 로그인 200, API 미인증 POST 401, OpenAPI 200·3.1.0, nosniff 확인 |
| 의존성 좌표 | JPA·core·APT·codegen·codegen-utils 모두 5.6.1; com.querydsl 좌표 0 |
| API·어드민 JAR | JPA 5.6.1 jakarta·core 5.6.1 포함 |
| 최종·시험 로그의 로컬 DB 자격증명 값 및 JWT 형태 | 매칭 0 |
| API·어드민 JAR의 개인 설정 파일명 | 매칭 0 |
| 종료 후 검증 포트 13306·8081·8082·5173 | 리스너 0 |

최종 runtimeClasspath·annotationProcessor 및 BOM의 고유 Maven 좌표 194개를 OSV에 재조회했다.
활성 공지 매칭은 직전 1개에서 **0개**로 줄었다. 앞선 최초 진단 130개와 비교해도 최종 매칭은 0개다.
이 수치는 조회 시점의 해당 Maven 범위만 의미하며 전체 앱·도구·어드민 정적 자산의 보안 합격 판정이 아니다.
공개 조회에 소스·설정·비밀값은 보내지 않았다.

- [최종 의존성 목록](QUERYDSL_DEPENDENCIES_2026-10-27.md)
- Git 제외 원본: `build/verification/backend-dependencies-querydsl-2026-10-27.json`, `backend-osv-querydsl-2026-10-27.json`.

기존 미커밋 변경·개인 설정·DB 파일·AGENTS.md를 보존했다. 커밋·푸시·운영 배포는 하지 않았다.

## 다음 작업과 완료 조건

1. 별도 MySQL 8.4 LTS 환경에서 빈 스키마 준비와 합성 데이터 검증, 백업·복구를 재현한다.
   기존 8.0 데이터 디렉터리·서비스는 보존하고 새 환경에서 validate·선택 통합 테스트·JAR 기동이 통과해야 한다.
2. DB 준비 과정을 검증 스크립트와 연결한 뒤 깨끗한 체크아웃의 CI에서 도구 설치·프론트 검사·백엔드 테스트·빌드를 재현한다.
   개인 설정이나 기존 로컬 DB가 없어도 실행돼야 한다.
3. 어드민 권한·CSRF, 실제 OAuth·FTP·결제 및 전체 인증된 브라우저 업무 흐름은 별도 검증한다.
   현재 남은 lint 29개·큰 번들·Java deprecated/unchecked·Gradle 9 비호환 경고도 유지된다.

이 작업을 이어가는 데 새 채팅·모델 전환이 필요한 근거는 확인하지 못했다.
