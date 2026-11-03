# 의존성 목록 — 2026-10-27

현재 미커밋 변경을 포함한 로컬 조사 결과다. 최신 버전은 조회 시점 정보이며 자동 적용 목표가 아니다. 실제 업데이트·테스트는 수행하지 않았다.

## 프론트 직접 의존성

| 패키지 | 구분 | 선언 범위 | lockfile 버전 | Wanted | Latest |
|---|---|---|---|---|---|
| @fontsource-variable/noto-sans-kr | dependencies | ^5.2.6 | 5.2.6 | 5.3.1 | 5.3.1 |
| @fontsource/noto-sans-kr | dependencies | ^5.2.6 | 5.2.6 | 5.3.1 | 5.3.1 |
| @tailwindcss/vite | dependencies | ^4.1.12 | 4.1.12 | 4.3.3 | 4.3.3 |
| @tanstack/react-query | dependencies | ^5.85.5 | 5.85.5 | 5.105.0 | 5.105.0 |
| @tosspayments/sdk | dependencies | ^1.3.1 | 1.3.1 | 1.3.1 | 1.3.1 |
| @tosspayments/tosspayments-sdk | dependencies | ^2.3.7 | 2.3.7 | 2.10.0 | 2.10.0 |
| aos | dependencies | ^2.3.4 | 2.3.4 | 2.3.4 | 2.3.4 |
| axios | dependencies | ^1.11.0 | 1.11.0 | 1.21.0 | 1.21.0 |
| dayjs | dependencies | ^1.11.13 | 1.11.13 | 1.11.23 | 1.11.23 |
| framer-motion | dependencies | ^12.23.12 | 12.23.12 | 12.43.0 | 14.7.1 |
| jwt-decode | dependencies | ^4.0.0 | 4.0.0 | 4.0.0 | 4.0.0 |
| lucide-react | dependencies | ^0.541.0 | 0.541.0 | 0.541.0 | 1.62.0 |
| react | dependencies | ^19.1.1 | 19.1.1 | 19.3.1 | 19.3.1 |
| react-dom | dependencies | ^19.1.1 | 19.1.1 | 19.3.1 | 19.3.1 |
| react-icons | dependencies | ^5.5.0 | 5.5.0 | 5.7.0 | 5.7.0 |
| react-router-dom | dependencies | ^7.8.0 | 7.8.2 | 7.18.4 | 7.18.4 |
| react-toastify | dependencies | ^11.0.5 | 11.0.5 | 11.1.0 | 11.1.0 |
| tailwindcss | dependencies | ^4.1.12 | 4.1.12 | 4.3.3 | 4.3.3 |
| zustand | dependencies | ^5.0.8 | 5.0.8 | 5.0.16 | 5.0.16 |
| @eslint/js | devDependencies | ^9.32.0 | 9.34.0 | 9.39.5 | 10.0.1 |
| @types/react | devDependencies | ^19.1.9 | 19.1.11 | 19.3.0 | 19.3.0 |
| @types/react-dom | devDependencies | ^19.1.7 | 19.1.7 | 19.3.0 | 19.3.0 |
| @vitejs/plugin-react | devDependencies | ^4.7.0 | 4.7.0 | 4.7.0 | 6.1.2 |
| eslint | devDependencies | ^9.32.0 | 9.34.0 | 9.39.5 | 10.13.0 |
| eslint-plugin-react-hooks | devDependencies | ^5.2.0 | 5.2.0 | 5.2.0 | 7.1.1 |
| eslint-plugin-react-refresh | devDependencies | ^0.4.20 | 0.4.20 | 0.4.26 | 0.5.7 |
| globals | devDependencies | ^16.3.0 | 16.3.0 | 16.5.0 | 17.13.0 |
| vite | devDependencies | ^7.1.0 | 7.1.3 | 7.3.7 | 8.3.5 |

## npm 감사 패키지별 집계

직접·간접 영향 패키지 집계이며 서로 다른 CVE 수가 아니다. 개발 도구의 일반 dependencies 경로 때문에 dev 플래그만으로 브라우저 사용 여부를 판정할 수 없다.

| 패키지 | 심각도 | 직접 의존성 | 매칭 범위 | 수정 가능 보고 |
|---|---|---|---|---|
| @babel/core | low | 아니오 | <=7.29.0 | true |
| @humanfs/node | moderate | 아니오 | <0.16.8 | true |
| ajv | moderate | 아니오 | <6.14.0 | true |
| axios | high | 예 | 1.0.0 - 1.19.0 | true |
| brace-expansion | high | 아니오 | <=1.1.20 | true |
| browserslist | high | 아니오 | <=4.28.6 | true |
| flatted | high | 아니오 | <=3.4.1 | true |
| follow-redirects | moderate | 아니오 | <=1.15.11 | true |
| form-data | high | 아니오 | 4.0.0 - 4.0.5 | true |
| js-yaml | high | 아니오 | 4.0.0 - 4.3.1 | true |
| minimatch | high | 아니오 | <=3.1.3 | true |
| nanoid | high | 아니오 | <=3.3.17 | true |
| picomatch | high | 아니오 | 4.0.0 - 4.0.3 | true |
| postcss | high | 아니오 | <=8.5.22 | true |
| react-router | high | 아니오 | 6.0.0 - 7.17.0 | true |
| react-router-dom | high | 예 | 7.0.0-pre.0 - 7.11.0 | true |
| rollup | high | 아니오 | 4.0.0 - 4.58.0 | true |
| source-map-js | high | 아니오 | 1.0.0 - 1.2.1 | true |
| tar | critical | 아니오 | <=7.5.20 | true |
| vite | high | 예 | 7.0.0 - 7.3.6 | true |

## 백엔드 실제 선택 좌표

Gradle runtimeClasspath·annotationProcessor의 고유 group:name:version이다. 플랫폼 BOM 및 앱 JAR에 포함되지 않는 개발 도구·annotation processor도 포함한다. 모듈별 런타임·처리기 조합 원본은 build/verification/backend-dependencies-2026-10-27.json에 있다.

| group:artifact | 버전 | 모듈·구성 |
|---|---|---|
| ch.qos.logback:logback-classic | 1.5.18 | :mypetlog-admin/runtimeClasspath, :mypetlog-api/runtimeClasspath, :mypetlog-common-core/runtimeClasspath |
| ch.qos.logback:logback-core | 1.5.18 | :mypetlog-admin/runtimeClasspath, :mypetlog-api/runtimeClasspath, :mypetlog-common-core/runtimeClasspath |
| com.fasterxml:classmate | 1.7.0 | :mypetlog-admin/runtimeClasspath, :mypetlog-api/runtimeClasspath, :mypetlog-common-core/runtimeClasspath |
| com.fasterxml.jackson:jackson-bom | 2.19.2 | :mypetlog-admin/runtimeClasspath, :mypetlog-api/runtimeClasspath, :mypetlog-common-core/runtimeClasspath |
| com.fasterxml.jackson.core:jackson-annotations | 2.19.2 | :mypetlog-admin/runtimeClasspath, :mypetlog-api/runtimeClasspath, :mypetlog-common-core/runtimeClasspath |
| com.fasterxml.jackson.core:jackson-core | 2.19.2 | :mypetlog-admin/runtimeClasspath, :mypetlog-api/runtimeClasspath, :mypetlog-common-core/runtimeClasspath |
| com.fasterxml.jackson.core:jackson-databind | 2.19.2 | :mypetlog-admin/runtimeClasspath, :mypetlog-api/runtimeClasspath, :mypetlog-common-core/runtimeClasspath |
| com.fasterxml.jackson.dataformat:jackson-dataformat-yaml | 2.19.2 | :mypetlog-admin/runtimeClasspath, :mypetlog-api/runtimeClasspath, :mypetlog-common-core/runtimeClasspath |
| com.fasterxml.jackson.datatype:jackson-datatype-jdk8 | 2.19.2 | :mypetlog-admin/runtimeClasspath, :mypetlog-api/runtimeClasspath, :mypetlog-common-core/runtimeClasspath |
| com.fasterxml.jackson.datatype:jackson-datatype-jsr310 | 2.19.2 | :mypetlog-admin/runtimeClasspath, :mypetlog-api/runtimeClasspath, :mypetlog-common-core/runtimeClasspath |
| com.fasterxml.jackson.module:jackson-module-parameter-names | 2.19.2 | :mypetlog-admin/runtimeClasspath, :mypetlog-api/runtimeClasspath, :mypetlog-common-core/runtimeClasspath |
| com.github.stephenc.jcip:jcip-annotations | 1.0-1 | :mypetlog-admin/runtimeClasspath, :mypetlog-api/runtimeClasspath |
| com.google.code.gson:gson | 2.10.1 | :mypetlog-api/runtimeClasspath, :mypetlog-common-core/runtimeClasspath |
| com.google.code.gson:gson | 2.13.1 | :mypetlog-admin/runtimeClasspath |
| com.google.errorprone:error_prone_annotations | 2.38.0 | :mypetlog-admin/runtimeClasspath |
| com.mysema.commons:mysema-commons-lang | 0.2.4 | :mypetlog-admin/runtimeClasspath, :mypetlog-api/runtimeClasspath, :mypetlog-common-entity/runtimeClasspath, :mypetlog-common-entity/annotationProcessor |
| com.mysql:mysql-connector-j | 9.3.0 | :mypetlog-admin/runtimeClasspath, :mypetlog-api/runtimeClasspath |
| com.nimbusds:content-type | 2.2 | :mypetlog-admin/runtimeClasspath, :mypetlog-api/runtimeClasspath |
| com.nimbusds:lang-tag | 1.7 | :mypetlog-admin/runtimeClasspath, :mypetlog-api/runtimeClasspath |
| com.nimbusds:nimbus-jose-jwt | 9.37.3 | :mypetlog-admin/runtimeClasspath, :mypetlog-api/runtimeClasspath |
| com.nimbusds:oauth2-oidc-sdk | 9.43.6 | :mypetlog-admin/runtimeClasspath, :mypetlog-api/runtimeClasspath |
| com.querydsl:codegen-utils | 5.0.0 | :mypetlog-common-entity/annotationProcessor |
| com.querydsl:querydsl-apt | 5.0.0 | :mypetlog-common-entity/annotationProcessor |
| com.querydsl:querydsl-codegen | 5.0.0 | :mypetlog-common-entity/annotationProcessor |
| com.querydsl:querydsl-core | 5.0.0 | :mypetlog-common-entity/runtimeClasspath, :mypetlog-common-entity/annotationProcessor |
| com.querydsl:querydsl-core | 5.1.0 | :mypetlog-admin/runtimeClasspath, :mypetlog-api/runtimeClasspath |
| com.querydsl:querydsl-jpa | 5.0.0 | :mypetlog-api/runtimeClasspath, :mypetlog-common-entity/runtimeClasspath |
| com.querydsl:querydsl-jpa | 5.1.0 | :mypetlog-admin/runtimeClasspath |
| com.sun.istack:istack-commons-runtime | 4.1.2 | :mypetlog-admin/runtimeClasspath, :mypetlog-api/runtimeClasspath |
| com.zaxxer:HikariCP | 6.3.1 | :mypetlog-admin/runtimeClasspath, :mypetlog-api/runtimeClasspath |
| commons-net:commons-net | 3.9.0 | :mypetlog-admin/runtimeClasspath, :mypetlog-api/runtimeClasspath, :mypetlog-common-core/runtimeClasspath |
| io.github.classgraph:classgraph | 4.8.108 | :mypetlog-common-entity/annotationProcessor |
| io.jsonwebtoken:jjwt-api | 0.12.6 | :mypetlog-admin/runtimeClasspath, :mypetlog-api/runtimeClasspath, :mypetlog-common-core/runtimeClasspath |
| io.jsonwebtoken:jjwt-impl | 0.12.6 | :mypetlog-admin/runtimeClasspath, :mypetlog-api/runtimeClasspath, :mypetlog-common-core/runtimeClasspath |
| io.jsonwebtoken:jjwt-jackson | 0.12.6 | :mypetlog-admin/runtimeClasspath, :mypetlog-api/runtimeClasspath, :mypetlog-common-core/runtimeClasspath |
| io.micrometer:micrometer-commons | 1.15.2 | :mypetlog-admin/runtimeClasspath, :mypetlog-api/runtimeClasspath, :mypetlog-common-core/runtimeClasspath |
| io.micrometer:micrometer-observation | 1.15.2 | :mypetlog-admin/runtimeClasspath, :mypetlog-api/runtimeClasspath, :mypetlog-common-core/runtimeClasspath |
| io.netty:netty-buffer | 4.1.123.Final | :mypetlog-api/runtimeClasspath |
| io.netty:netty-codec-dns | 4.1.123.Final | :mypetlog-api/runtimeClasspath |
| io.netty:netty-codec-http | 4.1.123.Final | :mypetlog-api/runtimeClasspath |
| io.netty:netty-codec-http2 | 4.1.123.Final | :mypetlog-api/runtimeClasspath |
| io.netty:netty-codec-socks | 4.1.123.Final | :mypetlog-api/runtimeClasspath |
| io.netty:netty-codec | 4.1.123.Final | :mypetlog-api/runtimeClasspath |
| io.netty:netty-common | 4.1.123.Final | :mypetlog-api/runtimeClasspath |
| io.netty:netty-handler-proxy | 4.1.123.Final | :mypetlog-api/runtimeClasspath |
| io.netty:netty-handler | 4.1.123.Final | :mypetlog-api/runtimeClasspath |
| io.netty:netty-resolver-dns-classes-macos | 4.1.123.Final | :mypetlog-api/runtimeClasspath |
| io.netty:netty-resolver-dns-native-macos | 4.1.123.Final | :mypetlog-api/runtimeClasspath |
| io.netty:netty-resolver-dns | 4.1.123.Final | :mypetlog-api/runtimeClasspath |
| io.netty:netty-resolver | 4.1.123.Final | :mypetlog-api/runtimeClasspath |
| io.netty:netty-transport-classes-epoll | 4.1.123.Final | :mypetlog-api/runtimeClasspath |
| io.netty:netty-transport-native-epoll | 4.1.123.Final | :mypetlog-api/runtimeClasspath |
| io.netty:netty-transport-native-unix-common | 4.1.123.Final | :mypetlog-api/runtimeClasspath |
| io.netty:netty-transport | 4.1.123.Final | :mypetlog-api/runtimeClasspath |
| io.projectreactor:reactor-core | 3.7.8 | :mypetlog-api/runtimeClasspath |
| io.projectreactor.netty:reactor-netty-core | 1.2.8 | :mypetlog-api/runtimeClasspath |
| io.projectreactor.netty:reactor-netty-http | 1.2.8 | :mypetlog-api/runtimeClasspath |
| io.smallrye:jandex | 3.2.0 | :mypetlog-admin/runtimeClasspath, :mypetlog-api/runtimeClasspath |
| io.swagger.core.v3:swagger-annotations-jakarta | 2.2.25 | :mypetlog-admin/runtimeClasspath, :mypetlog-api/runtimeClasspath, :mypetlog-common-core/runtimeClasspath |
| io.swagger.core.v3:swagger-core-jakarta | 2.2.25 | :mypetlog-admin/runtimeClasspath, :mypetlog-api/runtimeClasspath, :mypetlog-common-core/runtimeClasspath |
| io.swagger.core.v3:swagger-models-jakarta | 2.2.25 | :mypetlog-admin/runtimeClasspath, :mypetlog-api/runtimeClasspath, :mypetlog-common-core/runtimeClasspath |
| jakarta.activation:jakarta.activation-api | 2.1.3 | :mypetlog-admin/runtimeClasspath, :mypetlog-api/runtimeClasspath, :mypetlog-common-core/runtimeClasspath |
| jakarta.annotation:jakarta.annotation-api | 2.1.1 | :mypetlog-admin/runtimeClasspath, :mypetlog-api/runtimeClasspath, :mypetlog-common-core/runtimeClasspath, :mypetlog-common-entity/annotationProcessor |
| jakarta.inject:jakarta.inject-api | 2.0.1 | :mypetlog-admin/runtimeClasspath, :mypetlog-api/runtimeClasspath |
| jakarta.persistence:jakarta.persistence-api | 3.1.0 | :mypetlog-admin/runtimeClasspath, :mypetlog-api/runtimeClasspath, :mypetlog-common-entity/runtimeClasspath, :mypetlog-common-entity/annotationProcessor |
| jakarta.transaction:jakarta.transaction-api | 2.0.1 | :mypetlog-admin/runtimeClasspath, :mypetlog-api/runtimeClasspath |
| jakarta.validation:jakarta.validation-api | 3.0.2 | :mypetlog-admin/runtimeClasspath, :mypetlog-api/runtimeClasspath, :mypetlog-common-core/runtimeClasspath |
| jakarta.xml.bind:jakarta.xml.bind-api | 4.0.2 | :mypetlog-admin/runtimeClasspath, :mypetlog-api/runtimeClasspath, :mypetlog-common-core/runtimeClasspath |
| javax.inject:javax.inject | 1 | :mypetlog-common-entity/annotationProcessor |
| net.bytebuddy:byte-buddy | 1.17.6 | :mypetlog-admin/runtimeClasspath, :mypetlog-api/runtimeClasspath |
| net.coobird:thumbnailator | 0.4.20 | :mypetlog-admin/runtimeClasspath, :mypetlog-api/runtimeClasspath, :mypetlog-common-core/runtimeClasspath |
| net.minidev:accessors-smart | 2.5.2 | :mypetlog-admin/runtimeClasspath, :mypetlog-api/runtimeClasspath |
| net.minidev:json-smart | 2.5.2 | :mypetlog-admin/runtimeClasspath, :mypetlog-api/runtimeClasspath |
| nz.net.ultraq.groovy:groovy-extensions | 2.0.0 | :mypetlog-admin/runtimeClasspath |
| nz.net.ultraq.thymeleaf:thymeleaf-expression-processor | 3.1.0 | :mypetlog-admin/runtimeClasspath |
| nz.net.ultraq.thymeleaf:thymeleaf-layout-dialect | 3.1.0 | :mypetlog-admin/runtimeClasspath |
| ognl:ognl | 3.3.4 | :mypetlog-admin/runtimeClasspath |
| org.antlr:antlr4-runtime | 4.13.0 | :mypetlog-admin/runtimeClasspath, :mypetlog-api/runtimeClasspath, :mypetlog-common-core/runtimeClasspath |
| org.apache.commons:commons-lang3 | 3.17.0 | :mypetlog-admin/runtimeClasspath, :mypetlog-api/runtimeClasspath, :mypetlog-common-core/runtimeClasspath |
| org.apache.groovy:groovy-bom | 4.0.28 | :mypetlog-admin/runtimeClasspath |
| org.apache.groovy:groovy | 4.0.28 | :mypetlog-admin/runtimeClasspath |
| org.apache.logging.log4j:log4j-api | 2.24.3 | :mypetlog-admin/runtimeClasspath, :mypetlog-api/runtimeClasspath, :mypetlog-common-core/runtimeClasspath |
| org.apache.logging.log4j:log4j-to-slf4j | 2.24.3 | :mypetlog-admin/runtimeClasspath, :mypetlog-api/runtimeClasspath, :mypetlog-common-core/runtimeClasspath |
| org.apache.tomcat.embed:tomcat-embed-core | 10.1.43 | :mypetlog-admin/runtimeClasspath, :mypetlog-api/runtimeClasspath, :mypetlog-common-core/runtimeClasspath |
| org.apache.tomcat.embed:tomcat-embed-el | 10.1.43 | :mypetlog-admin/runtimeClasspath, :mypetlog-api/runtimeClasspath, :mypetlog-common-core/runtimeClasspath |
| org.apache.tomcat.embed:tomcat-embed-websocket | 10.1.43 | :mypetlog-admin/runtimeClasspath, :mypetlog-api/runtimeClasspath, :mypetlog-common-core/runtimeClasspath |
| org.aspectj:aspectjweaver | 1.9.24 | :mypetlog-admin/runtimeClasspath, :mypetlog-api/runtimeClasspath, :mypetlog-common-core/runtimeClasspath |
| org.attoparser:attoparser | 2.0.7.RELEASE | :mypetlog-admin/runtimeClasspath |
| org.eclipse.angus:angus-activation | 2.0.2 | :mypetlog-admin/runtimeClasspath, :mypetlog-api/runtimeClasspath |
| org.eclipse.jdt:ecj | 3.26.0 | :mypetlog-common-entity/annotationProcessor |
| org.glassfish.jaxb:jaxb-core | 4.0.5 | :mypetlog-admin/runtimeClasspath, :mypetlog-api/runtimeClasspath |
| org.glassfish.jaxb:jaxb-runtime | 4.0.5 | :mypetlog-admin/runtimeClasspath, :mypetlog-api/runtimeClasspath |
| org.glassfish.jaxb:txw2 | 4.0.5 | :mypetlog-admin/runtimeClasspath, :mypetlog-api/runtimeClasspath |
| org.hibernate.common:hibernate-commons-annotations | 7.0.3.Final | :mypetlog-admin/runtimeClasspath, :mypetlog-api/runtimeClasspath |
| org.hibernate.orm:hibernate-core | 6.6.22.Final | :mypetlog-admin/runtimeClasspath, :mypetlog-api/runtimeClasspath |
| org.hibernate.validator:hibernate-validator | 8.0.2.Final | :mypetlog-admin/runtimeClasspath, :mypetlog-api/runtimeClasspath, :mypetlog-common-core/runtimeClasspath |
| org.javassist:javassist | 3.29.0-GA | :mypetlog-admin/runtimeClasspath |
| org.jboss.logging:jboss-logging | 3.6.1.Final | :mypetlog-admin/runtimeClasspath, :mypetlog-api/runtimeClasspath, :mypetlog-common-core/runtimeClasspath |
| org.jetbrains:annotations | 13.0 | :mypetlog-admin/runtimeClasspath, :mypetlog-api/runtimeClasspath, :mypetlog-common-core/runtimeClasspath |
| org.jetbrains.kotlin:kotlin-stdlib | 1.9.25 | :mypetlog-admin/runtimeClasspath, :mypetlog-api/runtimeClasspath |
| org.jetbrains.kotlin:kotlin-stdlib | 2.2.0 | :mypetlog-common-core/runtimeClasspath |
| org.jspecify:jspecify | 1.0.0 | :mypetlog-admin/runtimeClasspath, :mypetlog-api/runtimeClasspath, :mypetlog-common-core/runtimeClasspath |
| org.modelmapper:modelmapper | 3.2.0 | :mypetlog-admin/runtimeClasspath, :mypetlog-api/runtimeClasspath |
| org.mybatis:mybatis-spring | 3.0.5 | :mypetlog-admin/runtimeClasspath, :mypetlog-api/runtimeClasspath |
| org.mybatis:mybatis | 3.5.19 | :mypetlog-admin/runtimeClasspath, :mypetlog-api/runtimeClasspath |
| org.mybatis.spring.boot:mybatis-spring-boot-autoconfigure | 3.0.5 | :mypetlog-admin/runtimeClasspath, :mypetlog-api/runtimeClasspath |
| org.mybatis.spring.boot:mybatis-spring-boot-starter | 3.0.5 | :mypetlog-admin/runtimeClasspath, :mypetlog-api/runtimeClasspath |
| org.ow2.asm:asm | 9.7.1 | :mypetlog-admin/runtimeClasspath, :mypetlog-api/runtimeClasspath |
| org.projectlombok:lombok | 1.18.28 | :/annotationProcessor, :mypetlog-common-entity/annotationProcessor |
| org.projectlombok:lombok | 1.18.38 | :mypetlog-admin/annotationProcessor, :mypetlog-api/annotationProcessor, :mypetlog-common-core/annotationProcessor |
| org.reactivestreams:reactive-streams | 1.0.4 | :mypetlog-api/runtimeClasspath |
| org.slf4j:jul-to-slf4j | 2.0.17 | :mypetlog-admin/runtimeClasspath, :mypetlog-api/runtimeClasspath, :mypetlog-common-core/runtimeClasspath |
| org.slf4j:slf4j-api | 2.0.17 | :mypetlog-admin/runtimeClasspath, :mypetlog-api/runtimeClasspath, :mypetlog-common-core/runtimeClasspath |
| org.springdoc:springdoc-openapi-starter-common | 2.7.0 | :mypetlog-admin/runtimeClasspath, :mypetlog-api/runtimeClasspath, :mypetlog-common-core/runtimeClasspath |
| org.springdoc:springdoc-openapi-starter-webmvc-api | 2.7.0 | :mypetlog-admin/runtimeClasspath, :mypetlog-api/runtimeClasspath, :mypetlog-common-core/runtimeClasspath |
| org.springdoc:springdoc-openapi-starter-webmvc-ui | 2.7.0 | :mypetlog-admin/runtimeClasspath, :mypetlog-api/runtimeClasspath, :mypetlog-common-core/runtimeClasspath |
| org.springframework:spring-aop | 6.2.9 | :mypetlog-admin/runtimeClasspath, :mypetlog-api/runtimeClasspath, :mypetlog-common-core/runtimeClasspath |
| org.springframework:spring-aspects | 6.2.9 | :mypetlog-admin/runtimeClasspath, :mypetlog-api/runtimeClasspath |
| org.springframework:spring-beans | 6.2.9 | :mypetlog-admin/runtimeClasspath, :mypetlog-api/runtimeClasspath, :mypetlog-common-core/runtimeClasspath |
| org.springframework:spring-context | 6.2.9 | :mypetlog-admin/runtimeClasspath, :mypetlog-api/runtimeClasspath, :mypetlog-common-core/runtimeClasspath |
| org.springframework:spring-core | 6.2.9 | :mypetlog-admin/runtimeClasspath, :mypetlog-api/runtimeClasspath, :mypetlog-common-core/runtimeClasspath |
| org.springframework:spring-expression | 6.2.9 | :mypetlog-admin/runtimeClasspath, :mypetlog-api/runtimeClasspath, :mypetlog-common-core/runtimeClasspath |
| org.springframework:spring-jcl | 6.2.9 | :mypetlog-admin/runtimeClasspath, :mypetlog-api/runtimeClasspath, :mypetlog-common-core/runtimeClasspath |
| org.springframework:spring-jdbc | 6.2.9 | :mypetlog-admin/runtimeClasspath, :mypetlog-api/runtimeClasspath, :mypetlog-common-core/runtimeClasspath |
| org.springframework:spring-messaging | 6.2.9 | :mypetlog-api/runtimeClasspath |
| org.springframework:spring-orm | 6.2.9 | :mypetlog-admin/runtimeClasspath, :mypetlog-api/runtimeClasspath, :mypetlog-common-core/runtimeClasspath |
| org.springframework:spring-tx | 6.2.9 | :mypetlog-admin/runtimeClasspath, :mypetlog-api/runtimeClasspath, :mypetlog-common-core/runtimeClasspath |
| org.springframework:spring-web | 6.2.9 | :mypetlog-admin/runtimeClasspath, :mypetlog-api/runtimeClasspath, :mypetlog-common-core/runtimeClasspath |
| org.springframework:spring-webflux | 6.2.9 | :mypetlog-api/runtimeClasspath |
| org.springframework:spring-webmvc | 6.2.9 | :mypetlog-admin/runtimeClasspath, :mypetlog-api/runtimeClasspath, :mypetlog-common-core/runtimeClasspath |
| org.springframework:spring-websocket | 6.2.9 | :mypetlog-api/runtimeClasspath |
| org.springframework.boot:spring-boot-autoconfigure | 3.5.4 | :mypetlog-admin/runtimeClasspath, :mypetlog-api/runtimeClasspath, :mypetlog-common-core/runtimeClasspath |
| org.springframework.boot:spring-boot-configuration-processor | 3.5.4 | :mypetlog-common-core/annotationProcessor |
| org.springframework.boot:spring-boot-devtools | 3.5.4 | :mypetlog-admin/runtimeClasspath, :mypetlog-api/runtimeClasspath |
| org.springframework.boot:spring-boot-starter-aop | 3.5.4 | :mypetlog-admin/runtimeClasspath, :mypetlog-api/runtimeClasspath, :mypetlog-common-core/runtimeClasspath |
| org.springframework.boot:spring-boot-starter-data-jdbc | 3.5.4 | :mypetlog-admin/runtimeClasspath |
| org.springframework.boot:spring-boot-starter-data-jpa | 3.5.4 | :mypetlog-admin/runtimeClasspath, :mypetlog-api/runtimeClasspath |
| org.springframework.boot:spring-boot-starter-jdbc | 3.5.4 | :mypetlog-admin/runtimeClasspath, :mypetlog-api/runtimeClasspath |
| org.springframework.boot:spring-boot-starter-json | 3.5.4 | :mypetlog-admin/runtimeClasspath, :mypetlog-api/runtimeClasspath, :mypetlog-common-core/runtimeClasspath |
| org.springframework.boot:spring-boot-starter-logging | 3.5.4 | :mypetlog-admin/runtimeClasspath, :mypetlog-api/runtimeClasspath, :mypetlog-common-core/runtimeClasspath |
| org.springframework.boot:spring-boot-starter-oauth2-client | 3.5.4 | :mypetlog-admin/runtimeClasspath, :mypetlog-api/runtimeClasspath |
| org.springframework.boot:spring-boot-starter-reactor-netty | 3.5.4 | :mypetlog-api/runtimeClasspath |
| org.springframework.boot:spring-boot-starter-security | 3.5.4 | :mypetlog-admin/runtimeClasspath, :mypetlog-api/runtimeClasspath, :mypetlog-common-core/runtimeClasspath |
| org.springframework.boot:spring-boot-starter-thymeleaf | 3.5.4 | :mypetlog-admin/runtimeClasspath |
| org.springframework.boot:spring-boot-starter-tomcat | 3.5.4 | :mypetlog-admin/runtimeClasspath, :mypetlog-api/runtimeClasspath, :mypetlog-common-core/runtimeClasspath |
| org.springframework.boot:spring-boot-starter-validation | 3.5.4 | :mypetlog-admin/runtimeClasspath, :mypetlog-api/runtimeClasspath, :mypetlog-common-core/runtimeClasspath |
| org.springframework.boot:spring-boot-starter-web | 3.5.4 | :mypetlog-admin/runtimeClasspath, :mypetlog-api/runtimeClasspath, :mypetlog-common-core/runtimeClasspath |
| org.springframework.boot:spring-boot-starter-webflux | 3.5.4 | :mypetlog-api/runtimeClasspath |
| org.springframework.boot:spring-boot-starter-websocket | 3.5.4 | :mypetlog-api/runtimeClasspath |
| org.springframework.boot:spring-boot-starter | 3.5.4 | :mypetlog-admin/runtimeClasspath, :mypetlog-api/runtimeClasspath, :mypetlog-common-core/runtimeClasspath |
| org.springframework.boot:spring-boot | 3.5.4 | :mypetlog-admin/runtimeClasspath, :mypetlog-api/runtimeClasspath, :mypetlog-common-core/runtimeClasspath |
| org.springframework.data:spring-data-commons | 3.5.2 | :mypetlog-admin/runtimeClasspath, :mypetlog-api/runtimeClasspath, :mypetlog-common-core/runtimeClasspath |
| org.springframework.data:spring-data-jdbc | 3.5.2 | :mypetlog-admin/runtimeClasspath |
| org.springframework.data:spring-data-jpa | 3.5.2 | :mypetlog-admin/runtimeClasspath, :mypetlog-api/runtimeClasspath, :mypetlog-common-core/runtimeClasspath |
| org.springframework.data:spring-data-relational | 3.5.2 | :mypetlog-admin/runtimeClasspath |
| org.springframework.security:spring-security-config | 6.5.2 | :mypetlog-admin/runtimeClasspath, :mypetlog-api/runtimeClasspath, :mypetlog-common-core/runtimeClasspath |
| org.springframework.security:spring-security-core | 6.5.2 | :mypetlog-admin/runtimeClasspath, :mypetlog-api/runtimeClasspath, :mypetlog-common-core/runtimeClasspath |
| org.springframework.security:spring-security-crypto | 6.5.2 | :mypetlog-admin/runtimeClasspath, :mypetlog-api/runtimeClasspath, :mypetlog-common-core/runtimeClasspath |
| org.springframework.security:spring-security-oauth2-client | 6.5.2 | :mypetlog-admin/runtimeClasspath, :mypetlog-api/runtimeClasspath |
| org.springframework.security:spring-security-oauth2-core | 6.5.2 | :mypetlog-admin/runtimeClasspath, :mypetlog-api/runtimeClasspath |
| org.springframework.security:spring-security-oauth2-jose | 6.5.2 | :mypetlog-admin/runtimeClasspath, :mypetlog-api/runtimeClasspath |
| org.springframework.security:spring-security-web | 6.5.2 | :mypetlog-admin/runtimeClasspath, :mypetlog-api/runtimeClasspath, :mypetlog-common-core/runtimeClasspath |
| org.thymeleaf:thymeleaf-spring6 | 3.1.3.RELEASE | :mypetlog-admin/runtimeClasspath |
| org.thymeleaf:thymeleaf | 3.1.3.RELEASE | :mypetlog-admin/runtimeClasspath |
| org.thymeleaf.extras:thymeleaf-extras-springsecurity6 | 3.1.3.RELEASE | :mypetlog-admin/runtimeClasspath |
| org.unbescape:unbescape | 1.1.6.RELEASE | :mypetlog-admin/runtimeClasspath |
| org.webjars:swagger-ui | 5.18.2 | :mypetlog-admin/runtimeClasspath, :mypetlog-api/runtimeClasspath, :mypetlog-common-core/runtimeClasspath |
| org.webjars:webjars-locator-lite | 1.1.0 | :mypetlog-admin/runtimeClasspath, :mypetlog-api/runtimeClasspath, :mypetlog-common-core/runtimeClasspath |
| org.yaml:snakeyaml | 2.4 | :mypetlog-admin/runtimeClasspath, :mypetlog-api/runtimeClasspath, :mypetlog-common-core/runtimeClasspath |

## 어드민 헤더 식별 자산의 OSV 조회

헤더로 식별한 npm 이름·버전을 조회했다. 공지 0은 자산의 무결성·지원 상태·보안 보증이 아니다.

| 패키지 | 헤더 버전 | 매칭 공지 수 |
|---|---|---:|
| jquery | 3.6.0 | 0 |
| bootstrap | 5.1.3 | 0 |
| chart.js | 2.9.4 | 0 |
| chartjs-plugin-datalabels | 0.6.0 | 0 |
| select2 | 4.0.13 | 0 |
| typeahead.js | 0.11.1 | 0 |
