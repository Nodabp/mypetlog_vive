# MyPetLog 백엔드·어드민

Java 17 기반 Gradle 멀티 모듈 프로젝트입니다.

실제 설정은 이 폴더의 classpath가 아니라 저장소 루트 `../config/local.properties`에서 읽습니다.
새 환경은 `../config/local.properties.example`을 복사해 DB 계정과 개발용 외부 서비스 설정을 입력하세요.
기존 로컬 파일을 덮어쓰지 마세요. `config/users.properties`는 더 이상 import하지 않습니다.

API·어드민의 Gradle `bootRun`은 저장소 루트를 작업 디렉터리로 사용합니다.
IDE/JAR 실행 위치가 다르면 `MYPETLOG_LOCAL_CONFIG`에 실제 설정 파일의 절대 경로를 지정합니다.
개인 설정은 Git과 애플리케이션 JAR에 포함하지 않습니다.

실행 명령과 설정 우선순위는 저장소 루트 `../README.md`를 참고하세요.
설정 파일 분리만 완료했으며 DB 서버 전환이나 스키마 변경은 수행하지 않았습니다.
