import {getMarketChatMessages, sendMarketChatMessage} from './marketChatApi.js';

/*
 * 실시간 수신·전송 계층. 화면(useMarketChatRoom)은 이 인터페이스만 쓴다.
 *   start() / stop()
 *   send(clientMessageId, content) -> Promise<MessageDTO>
 *   콜백 onMessages(messages)  새 메시지 또는 readAt이 바뀐 기존 메시지(오래된순)
 *   콜백 onError(error)        수신 실패(다음 주기에 자동 재시도)
 * 지금은 REST 폴링 구현이다. STOMP로 바꿀 때는 같은 모양의 객체를 돌려주는
 * createStompChatTransport를 만들고 createMarketChatTransport에서 바꿔 끼우면 된다.
 */

const POLL_INTERVAL = 3000;
const AFTER_PAGE_SIZE = 50;
const MAX_AFTER_PAGES = 5;
const READ_SYNC_SIZE = 30;

/**
 * @param {string} roomCode
 * @param {{getLastId: () => number|null, needsReadSync: () => boolean,
 *          onMessages: (messages: object[]) => void, onError?: (error: unknown) => void,
 *          interval?: number}} options
 */
export function createPollingChatTransport(roomCode, options) {
    const interval = options.interval ?? POLL_INTERVAL;
    let timer = null;
    let running = false;
    let inFlight = false;

    const poll = async () => {
        if (!running || inFlight) return;
        inFlight = true;
        try {
            let after = options.getLastId();
            if (after == null) after = 0;
            for (let page = 0; page < MAX_AFTER_PAGES && running; page++) {
                const result = await getMarketChatMessages(roomCode, {after, size: AFTER_PAGE_SIZE});
                if (!running) return;
                if (result.messages.length) options.onMessages(result.messages);
                if (!result.hasMore || !result.messages.length) break;
                after = result.messages[result.messages.length - 1].id;
            }
            // after 조회는 기존 메시지의 readAt 변경을 돌려주지 않으므로, 내 메시지 중 안 읽힌 것이
            // 있을 때만 최근 구간을 다시 받아 '읽음' 표시를 갱신한다. (STOMP에서는 읽음 이벤트로 대체)
            if (running && options.needsReadSync()) {
                const latest = await getMarketChatMessages(roomCode, {size: READ_SYNC_SIZE});
                if (running && latest.messages.length) options.onMessages(latest.messages);
            }
        } catch (error) {
            if (running) options.onError?.(error);
        } finally {
            inFlight = false;
        }
    };

    const schedule = () => {
        clearInterval(timer);
        timer = null;
        if (running && document.visibilityState === 'visible') timer = setInterval(poll, interval);
    };

    const onVisibility = () => {
        schedule();
        if (document.visibilityState === 'visible') poll();
    };

    return {
        start() {
            if (running) return;
            running = true;
            document.addEventListener('visibilitychange', onVisibility);
            schedule();
        },
        stop() {
            running = false;
            clearInterval(timer);
            timer = null;
            document.removeEventListener('visibilitychange', onVisibility);
        },
        /** 즉시 한 번 수신한다(전송 직후 등). */
        refresh: poll,
        send: (clientMessageId, content) => sendMarketChatMessage(roomCode, clientMessageId, content),
    };
}

export const createMarketChatTransport = createPollingChatTransport;
