# 마켓 1:1 채팅 실시간 전송 (STOMP) — 클라이언트 계약

작성일: 2026-11-30 · 대상: 고객 프론트(`mypetlog_customer-main`) · 서버: `mypetlog-api`

REST API(`/api/chat/market/**`)가 정식 경로이고, STOMP는 **커밋된 변경을 알려 주는 보조 채널**이다.
메시지 전송·읽음 처리는 계속 REST로 하고, 화면 갱신만 STOMP 이벤트로 한다.
STOMP 연결이 끊겨도 기능은 REST만으로 동작해야 한다.

## 1. 연결

| 항목 | 값 |
|---|---|
| URL | `ws://<API 호스트>/ws/chat` (로컬: `ws://localhost:8081/ws/chat`, HTTPS 배포에서는 `wss://`) |
| 전송 방식 | 순수 WebSocket 위 STOMP 1.2. **SockJS 미지원**(지원 브라우저 모두 WebSocket 사용 가능) |
| Origin | `com.mypetlog.front.url`과 같은 출처만 핸드셰이크 허용. 다른 출처는 403 |
| CONNECT 헤더 | `Authorization: Bearer <accessToken>` (REST와 같은 액세스 토큰) |
| 하트비트 | 서버 10초/10초. 클라이언트도 `heartbeatIncoming/Outgoing = 10000` 권장 |

- 브라우저 WebSocket은 핸드셰이크에 Authorization 헤더를 붙일 수 없으므로 **인증은 CONNECT 프레임 헤더**로만 한다.
  쿼리스트링에 토큰을 넣지 않는다.
- 토큰 검증 기준은 HTTP와 같다: 서명·만료, 서버에 저장된 미폐기 토큰, 활성·미잠금 계정.
- 실패하면 서버가 `ERROR` 프레임(`message: Unauthorized`)을 보내고 연결을 닫는다.
- 인증은 연결 시점에만 확인한다. 액세스 토큰을 재발급하거나 로그아웃하면 **연결을 끊고 새 토큰으로 다시 연결**한다.

예시(`@stomp/stompjs`):

```js
const client = new Client({
  brokerURL: `${API_WS_BASE}/ws/chat`,
  connectHeaders: { Authorization: `Bearer ${accessToken}` },
  heartbeatIncoming: 10000,
  heartbeatOutgoing: 10000,
  reconnectDelay: 0, // 재연결은 아래 6절 절차로 직접 제어(토큰 갱신 반영)
});
```

## 2. 구독 경로

| 경로 | 허용 조건 | 용도 |
|---|---|---|
| `/topic/chat/market/{roomCode}` | 그 방의 참여자(구매자·판매자) | 열린 채팅방의 새 메시지·읽음 |
| `/user/queue/chat` | 로그인 사용자 본인 | 채팅 목록·안 읽은 수 갱신 |

- 그 밖의 구독(다른 방, `*`·`**` 와일드카드, `/user/{다른 사람}/...`)은 `ERROR`(`Forbidden`) 후 연결 종료.
  잘못된 구독 하나로 연결 전체가 닫히므로 **참여 중인 방만 구독**한다.
- 클라이언트 `SEND`는 지원하지 않는다. 보내면 `ERROR` 후 연결 종료. 전송은 REST `POST .../messages`.
- 방을 떠나면 `UNSUBSCRIBE`한다.

## 3. 이벤트 페이로드

모든 본문은 `application/json`, 날짜는 REST 응답과 같은 형식(`LocalDateTime`, 예: `2026-11-30T17:05:12.345678`).
`MessageDTO` 필드는 REST와 같다: `id, clientMessageId, senderId, senderNickname, mine, type, content, createdAt, readAt`.

### 3.1 방 토픽 — 새 메시지

```json
{ "type": "MESSAGE", "roomCode": "MKT-12-34",
  "message": { "id": 101, "clientMessageId": "c-7f3a...", "senderId": 34, "senderNickname": "구매자",
               "mine": false, "type": "TEXT", "content": "안녕하세요", "createdAt": "...", "readAt": null } }
```

- 방 토픽은 두 참여자가 같은 본문을 받으므로 **`message.mine`은 항상 `false`**다.
  내 메시지 여부는 `message.senderId === 내 userId`로 판단한다.
- 내가 REST로 보낸 메시지도 토픽으로 다시 온다. `id`(또는 `clientMessageId`)로 중복 제거한다.
- 같은 `clientMessageId`로 재전송(멱등)하면 새로 저장되지 않으므로 이벤트도 다시 오지 않는다.

### 3.2 방 토픽 — 읽음

```json
{ "type": "READ", "roomCode": "MKT-12-34", "readerId": 12, "count": 3, "readAt": "2026-11-30T17:06:00.1234" }
```

- `readerId`가 상대 메시지 `count`건을 `readAt`에 읽었다는 뜻이다. 실제로 바뀐 건이 있을 때만 발행한다.
- 받은 쪽은 `senderId !== readerId`이고 `readAt == null`인 메시지들의 `readAt`을 이 값으로 채운다.

### 3.3 user 큐 — 채팅 목록 갱신

```json
{ "type": "MESSAGE", "roomCode": "MKT-12-34", "lastMessage": { ...MessageDTO... }, "unreadCount": 2 }
```

- 새 메시지(`MESSAGE`)와 읽음(`READ`) 때 **두 참여자 모두**에게 보낸다(내 다른 탭의 목록도 맞추기 위해).
- `lastMessage.mine`과 `unreadCount`는 **받는 사람 기준**이다. 목록의 해당 방 행을 이 값으로 덮어쓰고 최신순으로 올린다.
- 목록에 없는 `roomCode`(새로 열린 방)를 받으면 `GET /api/chat/market/rooms/{roomCode}`로 방 정보를 가져와 추가한다.

## 4. 전송 시점과 보장

- 이벤트는 DB 커밋 후(`@TransactionalEventListener(AFTER_COMMIT)`)에만 나간다. 롤백된 변경은 알리지 않는다.
- 인메모리 단순 브로커, **최대 한 번 전달**이다. 연결이 끊긴 동안의 이벤트는 다시 보내지 않는다 → 6절로 보충.
- 서버 인스턴스 1대 전제. 여러 대로 늘리면 외부 브로커 릴레이로 바꿔야 한다.

## 5. 권장 화면 흐름

1. 로그인 후 연결 → `/user/queue/chat` 구독(목록 화면 여부와 무관하게 유지 가능).
2. 채팅방 진입: REST `GET .../messages`로 최신 메시지 로드 → 방 토픽 구독 → `POST .../read`.
3. 방에 있는 동안 상대 메시지(`senderId !== 나`)가 오면 화면에 추가하고 `POST .../read`(짧게 묶어 호출 가능).
4. 전송: `clientMessageId`를 만들어 낙관적 표시 → REST `POST .../messages` → 응답의 `id`로 확정.
   실패하면 같은 `clientMessageId`로 재시도한다.

## 6. 재연결과 누락 보충

1. 연결이 끊기면 지수 백오프(예: 1s, 2s, 4s… 최대 30s)로 재연결한다. 토큰이 만료됐으면 먼저 `/api/auth/refresh`.
2. 재연결 후 **구독을 먼저 다시 건 뒤** REST로 보충한다(구독 전 보충하면 그 사이 이벤트를 놓칠 수 있다).
3. 열린 방: 화면에 있는 가장 큰 메시지 `id`를 `after`로
   `GET /api/chat/market/rooms/{roomCode}/messages?after={lastId}&size=100`을 `hasMore=false`까지 반복하고,
   `id`로 중복을 제거해 병합한다. 응답은 항상 `id` 오름차순이다.
   (보충 응답의 `readAt`으로 내 메시지 읽음 표시도 갱신된다. 이미 화면에 있는 오래된 메시지의 읽음은 `GET /rooms/{roomCode}`나 다음 `READ` 이벤트로 맞춘다.)
4. 채팅 목록: `GET /api/chat/market/rooms`를 다시 불러 덮어쓴다.
5. `ERROR` 프레임 `Unauthorized`는 토큰 문제다. 갱신 실패 시 재연결을 멈추고 로그인으로 보낸다.
   `Forbidden`은 잘못된 구독이므로 같은 구독으로 재시도하지 않는다.

## 7. 서버 구현 위치

- 설정: `mypetlog-api/.../chat/realtime/MarketChatWebSocketConfig.java`
- CONNECT 인증·구독 권한·SEND 거부: `.../chat/realtime/MarketChatStompInterceptor.java`
- 커밋 후 발행: `.../chat/realtime/MarketChatRealtimePublisher.java`, 이벤트·페이로드: `MarketChatRealtime.java`
- HTTP 보안: `ApiSecurityConfig`에서 `GET /ws/chat` 핸드셰이크만 허용
- 테스트: `LocalMarketChatRealtimeIntegrationTest` (`scripts/verification/InvokeVerification.ps1` 로컬 DB 묶음에 등록)
