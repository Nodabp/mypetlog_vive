# 기능 단위 커밋·푸시 계획 (2026-11-14)

## 확인한 Git 상태

- 프로젝트: `C:/lbm/Project/mypetlog_vive`
- 현재 브랜치: `codex/verification-pipeline`
- HEAD: `795c6c1` — Persist approval holds and reconcile uncertain payments without recharging
- origin: `https://github.com/Nodabp/mypetlog_vive.git`
- 추적 브랜치: `origin/codex/verification-pipeline`. 로컬에 저장된 원격 참조 기준 앞섬·뒤처짐 없음. 이번 작업에서 fetch를 수행하지 않아 실제 최신 원격과의 일치 여부는 미확인이다.
- 작업 시작 상태: 수정 107개, 삭제 150개, 미추적 파일 44개. 스테이징된 변경 없음. 미추적 디렉터리를 파일별로 펼쳐 집계했다.
- 추적 파일 diff: 257개, 추가 1,769줄·삭제 51,633줄. 이 수치는 이번 규칙 추가 전이며 미추적 파일은 제외한다.
- `AGENTS.md`에 기존 미커밋 규칙 변경이 있었으며 보존했다. 기능 단위 커밋·푸시 규칙은 없어 추가했다.

## 커밋 구성안과 순서

아래는 파일 목록·일부 diff·기존 검증 문서에 근거한 후보이며, 각 파일의 전체 변경 구간을 분류한 최종 스테이징 목록은 아니다. 실행 단계에서 현재 diff를 다시 확인해야 한다.

| 순서 | 기능과 커밋 메시지 후보 | 포함할 변경과 확인 사항 |
|---|---|---|
| 1 | `docs: define feature-level commit and push workflow` | 기존 모델·채팅 규칙 변경을 포함한 AGENTS.md와 이 계획. 기존 변경의 포함 여부를 최종 diff에서 확인한다. |
| 2 | `fix: enforce social linking and product image access boundaries` | ApiSecurityConfig, SocialLinkController, ShopOwnership, 상품 이미지 권한, LocalSecurityBoundaryIntegrationTest와 API_SECURITY_BOUNDARY 문서. 다른 기능의 권한 구간과 분리한다. |
| 3 | `fix: secure community access and list behavior` | board 컨트롤러·서비스·저장소·권한·테스트, 고객 커뮤니티 API·화면, COMMUNITY_ACCESS 문서. 실제 FTP 관련 구간은 후속 파일 기능과 의존성을 확인한다. |
| 4 | `feat: integrate marketplace access and customer screens` | market API·권한·페이징·테스트, 고객 marketApi·pages/market·Header·router 연결, MARKET_ACCESS 및 MARKET_BROWSER 문서. |
| 5 | `fix: secure review and point access` | 포인트·리뷰 API·소유권·배송 완료 조건, 리뷰 API·폼·훅과 테스트, SHOP_POINT_REVIEW_ACCESS 문서. 사진 처리와 공유하는 구간은 후속 기능과 분리 가능 여부를 확인한다. |
| 6 | `fix: make photo storage and profile deletion consistent` | FtpUtils·공통/API 업로더·메타데이터 저장소·실제 FTP 테스트, PhotoPicker·photoPolicy·프로필·펫·커뮤니티·리뷰 사진 처리. FTP_STORAGE, PHOTO_UPLOAD, PROFILE_PHOTO, COMMUNITY_REVIEW_PHOTO, NONPAYMENT_BROWSER 문서. PetService의 삭제 후 파일 정리도 포함한다. 규모보다 선행 공통 저장소 의존성을 기준으로 하위 기능 분리 가능 여부를 판단한다. |
| 7 | `fix: reconcile admin board FTP operations and assets` | 관리자 FTP·게시판 삭제·템플릿·admin.css/js/svg·테스트와 ADMIN_FTP 문서. 공통 FTP 변경 이후 배치한다. 삭제 150개는 정적 자산 149개와 임시 템플릿 1개이며 참조·대체 자산을 확인한 뒤 포함한다. |
| 8 | `fix: handle empty lists and align search sorting` | useBestItems·Home·Shop·PopularPosts의 로딩/빈 결과 처리, SearchSortPolicy와 관련 테스트, APP_VERIFICATION 문서. 앞선 커뮤니티·마켓 화면 변경과 겹치는 구간을 확인한다. |
| 보류 | `fix: apply coupon discounts before point deductions` | PaymentModal·paymentOptions·DiscountCalculator·쿠폰 API/저장소/테스트·SHOP_COUPON 문서 및 취소 테스트 변경. 최신 NONPAYMENT_BROWSER 문서에 결제 관련 작업 보류 지시가 기록되어 있어 이번 계획만으로 실행·검증·푸시하지 않는다. 사용자의 현재 범위 확인 후 진행한다. |

공유 변경: build.gradle, ErrorCode, auth-client.test.mjs, InvokeVerification.ps1, 검증 README는 기능별 필요한 구간을 해당 커밋에 함께 넣는다. 테스트 등록을 마지막에만 몰아 앞선 기능 검증이 누락되지 않게 한다. 안전하게 나눌 수 없는 연결 기능은 하나로 묶고 이유를 보고한다.

`gradlew.bat`은 전체 줄이 변경된 것으로 표시되지만 `git diff --ignore-space-at-eol --quiet` 결과 차이가 없다. 줄 끝 공백·줄바꿈만의 차이로 기능 커밋에서 제외할 후보이며, 기존 파일을 임의로 복원하지 않았다.

## 검증과 푸시 실행 기준

2026-11-14 사용자가 “이슈 없다면 연속진행”을 승인했다. 아래 범위의 검증·커밋·일반 푸시는 같은 단계에서 연속 수행하며, 기능마다 재확인을 요구하지 않는다. origin fetch가 성공했으며 시작 시 HEAD와 최신 origin 작업 브랜치의 앞섬·뒤처짐은 0/0이었다. 결제 보류 범위는 유지한다.

1. 최신 상태를 다시 확인하고, 원격 fetch 후 작업 브랜치의 앞섬·뒤처짐과 충돌 가능성을 확인한다. 비밀 설정과 기존 변경은 보존한다.
2. 기능별 파일·변경 구간과 필요한 선행 커밋을 확정한다. 선택한 커밋 자체가 후속 미커밋 파일 없이 빌드·검증 가능한지 확인한다.
3. 해당 기능의 테스트·필요한 빌드와 staged diff 검사를 수행한다. 실행 환경은 scripts/verification/README.md를 따른다. 결제 보류가 해제되기 전에는 결제 검사가 포함되는 Mode All을 자동 실행하지 않는다.
4. 대상만 선택해 스테이징하고 staged diff·비밀값/산출물 혼입·대량 삭제 의도를 확인한다. 해당 기능을 커밋한 뒤 `origin/codex/verification-pipeline`에 일반 푸시한다.
5. 원격 브랜치 해시 반영을 확인하고, 원격 CI는 실제 실행 여부와 결과를 따로 기록한다. 실패한 기능을 완료로 보고하거나 다음 기능과 섞지 않는다.

## 계획 수립 단계의 검증과 미수행 범위

- 수행: Git 상태·브랜치·원격 설정·HEAD·스테이징 여부 확인, AGENTS.md 및 관련 문서 검색, 변경 목록과 일부 diff 검토, 추가 문서·규칙의 diff 검사.
- 기본 Git 설정의 `git diff --check`와 AGENTS.md 대상 검사는 통과했다. 새 문서의 공백 오류는 출력되지 않았다. core.autocrlf=false를 강제로 적용한 전체 검사에서는 기존 gradlew.bat의 CRLF를 trailing whitespace로 보고했으므로 기본 설정 검사와 구분한다. 줄바꿈 변환 경고가 있으며 이번에 파일 정규화를 수행하지 않았다.
- 기존 기록: ADMIN_FTP 문서의 458개 전체 통과와 NONPAYMENT_BROWSER 문서의 후속 선택 검사 43개 통과는 과거 결과다. 이번에 재실행한 결과가 아니다. 최신 문서가 전체 Mode All 및 결제 검사를 실행하지 않았다고 명시한다.
- 미수행: 전체 변경의 상세 코드 리뷰·최종 커밋별 파일/구간 확정·애플리케이션 테스트·빌드·비밀값 전수 검사·원격 fetch·커밋·푸시·원격 CI·병합·배포.
- 남은 제약: FTP 영속 복구 큐 등 기존 문서의 미구현 항목은 이 계획으로 해결되지 않는다. 관리자 confirm 취소·실제 OAuth/주소 검색·운영 FTP 검증도 완료로 간주하지 않는다.

## 연속 실행 결과

이후 사용자의 연속 진행 및 대상 저장소·브랜치로의 비결제 소스·테스트·문서 푸시 승인을 받아 기능별 커밋·푸시를 수행했다. 최종 비결제 선택 검사는 일반 124개·전용 DB 182개·프런트 24개, 합계 330개 통과다. 계획 수립 당시의 미수행 항목과 구분한다. 커밋별 결과, 결제 대역 검사 8개가 의도와 달리 실행된 경위, 남겨 둔 변경 및 미확인 범위는 [실행 기록](GIT_COMMIT_PUSH_RESULT_2026-11-14.md)을 따른다.
