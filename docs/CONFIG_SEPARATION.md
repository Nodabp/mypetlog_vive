# Git 제외 규칙 및 비밀 설정 분리 결과

이 문서는 최초 분리 단계의 기록입니다. 이후 프로필·주입 통합이 적용되었으므로
현재 설정 방식은 CONFIGURATION.md와 루트 README.md를 기준으로 합니다.

## 변경

- 저장소 루트에 .gitignore 추가. 하위 프로젝트의 빌드 결과, 캐시, 로그, 개인 IDE 설정과 실제 설정 제외.
- 실제 프론트 .env는 보존하고 추적에서 제외. .env.example은 추적 가능.
- 공통 백엔드 설정에 직접 적혀 있던 외부 설정 16개를 루트 config/local.properties로 보존.
- 기존에 없던 DB 사용자명·비밀번호는 빈 항목으로 추가. 기존 NAS 접속 대상은 변경하지 않음.
- 추적할 공통 설정은 환경변수 참조와 공개 기본값만 포함.
- API·어드민·공통 코어의 classpath users.properties import를 외부 로컬 파일 import로 대체.
- Gradle bootRun의 작업 디렉터리를 저장소 루트로 통일.
- 개인 설정 파일이 리소스에 들어가지 않도록 API·어드민·공통 코어에 리소스 제외 규칙 추가.
- 설정 예제와 루트/백엔드 README 갱신. 기존 users.properties.sample은 사용 중단 안내만 남김.
- FTP 업로드 테스트에 중복 기재돼 있던 실제 접속 설정을 제거하고 FtpConfig 주입으로 대체.

## 설정 위치와 로딩

| 파일 | Git 추적 | JAR 포함 |
|---|---|---|
| config/local.properties | 제외 | 제외 |
| config/local.properties.example | 포함 가능 | 제외 |
| mypetlog-main/config/application-common.properties | 포함 가능 | 포함 |
| mypetlog_customer-main/.env 및 .env.local | 제외 | 백엔드와 무관 |
| mypetlog_customer-main/.env.example | 포함 가능 | 백엔드와 무관 |

API·어드민은 공통 설정 뒤 외부 로컬 파일을 읽는다.
기본 로컬 파일은 작업 디렉터리 기준 ./config/local.properties이다.
다른 디렉터리에서 실행할 때 MYPETLOG_LOCAL_CONFIG로 파일 절대 경로를 지정한다.
로컬 파일은 optional import이므로 배포 환경에서 해당 파일 없이 환경변수로 구성할 수 있다.
optional은 필수 비밀값 없이 서비스를 실행해도 된다는 뜻이 아니다.

로컬 파일이 해당 프로퍼티를 직접 설정하면 공통 설정의 환경변수 별칭 참조를 덮어쓴다.
파일과 별칭 환경변수를 동시에 제공할 때의 우선순위를 혼동하지 않도록 배포에는 로컬 파일을 포함하지 않는다.

## 검증 결과

- Git 저장소를 초기화하지 않고 ignore 규칙 호환 라이브러리로 추적/제외 17개 사례 검증.
- rg의 --no-require-git 옵션으로 저장소 초기화 전에도 .gitignore를 적용해 후보를 확인.
- 개인 설정 제외 및 문서·예제·잠금 파일·Gradle Wrapper 포함 확인.
- 비밀값 원문을 출력하지 않고 이전 설정값의 로컬 보존 여부 비교.
- 18개 외부 설정 키에 대해 공통 환경변수 참조 및 로컬 항목 존재 확인.
- 추적 후보에 대한 공급자 비밀키 형식 검사 통과. 이것은 모든 비밀값 부재의 완전한 보장은 아님.
- 보존한 비밀값과 추적 후보 텍스트를 직접 대조해 동일한 값이 남지 않았는지 추가 확인.
- API·어드민 bootJar 및 전체 테스트 소스 컴파일 성공.
- 두 실행 JAR 및 내부 공통 모듈 JAR에 개인 설정 파일과 보존한 비밀값 미포함 확인.
- Spring ConfigData 로딩 검증: 기본 경로, 지정 절대 경로, 외부 파일 부재 시 환경변수 별칭,
  직접 프로퍼티 덮어쓰기 모두 API·어드민에서 통과.
- 검증 코드는 Git 제외 대상인 mypetlog-main/build/verification에만 작성.
- 애플리케이션 서버 실행, NAS 접속, DB 변경, Git 초기화·커밋·푸시는 수행하지 않음.

## 분리 단계 이후 작업 상태

- DB 계정은 아직 설정되지 않았으며 Docker DB 전환은 별도 단계.
- 이후 단계에서 @ConfigurationProperties 통합, 공통 모듈의 application.properties 제거, 프로필 분리 구현.
- 결제 설정 키 명칭과 주입 오타 및 필수값 검증도 통합 구현에 포함.
- Git 초기화·최초 커밋과 비공개 원격 저장소 최초 푸시는 완료. 현재 통합 구현 변경은 별도 검토 대상.
