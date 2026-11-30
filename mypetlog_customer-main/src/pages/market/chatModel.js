// 채팅 화면의 순수 로직. 네트워크·React에 의존하지 않아 node --test로 검증한다.

export const MAX_CHAT_CONTENT = 1000;
export const CLIENT_MESSAGE_ID = /^[A-Za-z0-9_-]{8,80}$/;

export function newClientMessageId() {
    const random = globalThis.crypto?.randomUUID?.() ??
        Array.from({length: 4}, () => Math.random().toString(36).slice(2, 10)).join('-');
    return ('m-' + random).replace(/[^A-Za-z0-9_-]/g, '').slice(0, 80);
}

/** 서버 기준 1~1000자(앞뒤 공백 제외). 통과하면 보낼 문자열, 아니면 null. */
export function chatContent(value) {
    const content = typeof value === 'string' ? value.trim() : '';
    return content && content.length <= MAX_CHAT_CONTENT ? content : null;
}

/**
 * 서버 메시지와 전송 중(pending) 메시지를 합친다.
 * - 같은 id는 새 값으로 덮어쓴다(readAt 갱신 반영).
 * - 서버 메시지와 clientMessageId가 같은 pending은 제거한다.
 * - 서버 메시지는 id 오름차순, pending은 그 뒤에 추가 순서대로 둔다.
 */
export function mergeMessages(current, incoming) {
    const byId = new Map();
    const pending = [];
    for (const message of current) {
        if (message.id == null) pending.push(message); else byId.set(message.id, message);
    }
    for (const message of incoming) {
        if (message?.id == null) continue;
        byId.set(message.id, {...byId.get(message.id), ...message});
    }
    const saved = [...byId.values()].sort((a, b) => a.id - b.id);
    const confirmed = new Set(saved.filter(message => message.mine && message.clientMessageId).map(message => message.clientMessageId));
    return [...saved, ...pending.filter(message => !confirmed.has(message.clientMessageId))];
}

export function lastServerId(messages) {
    for (let index = messages.length - 1; index >= 0; index--) if (messages[index].id != null) return messages[index].id;
    return null;
}

export function firstServerId(messages) {
    return messages.find(message => message.id != null)?.id ?? null;
}

/** 서버 오류를 사용자 문구로 바꾼다. context: open(채팅 시작) | room | send | list */
export function chatErrorMessage(error, context = 'room') {
    const status = error?.response?.status;
    if (!error?.response && (error?.code === 'ERR_NETWORK' || error?.message === 'Network Error'))
        return '서버에 연결하지 못했습니다. 잠시 후 다시 시도해 주세요.';
    if (status === 401) return '로그인이 필요합니다. 다시 로그인해 주세요.';
    if (status === 403) return context === 'open' ? '내가 올린 상품에는 채팅을 시작할 수 없습니다.' : '이 채팅에 접근할 권한이 없습니다.';
    if (status === 404) return context === 'open' ? '상품을 찾을 수 없습니다. 삭제되었거나 숨겨진 상품일 수 있습니다.' : '채팅방을 찾을 수 없습니다. 참여하지 않았거나 삭제된 방입니다.';
    if (status === 409) return '판매가 끝난 상품이라 새 채팅을 시작할 수 없습니다.';
    if (status === 400) return context === 'send' ? `메시지는 1~${MAX_CHAT_CONTENT}자로 입력해 주세요.` : '요청 값을 확인해 주세요.';
    if (status >= 500) return '서버에서 처리하지 못했습니다. 잠시 후 다시 시도해 주세요.';
    return error?.response?.data?.message || error?.message || '잠시 후 다시 시도해 주세요.';
}

export function chatTime(value, now = new Date()) {
    if (!value) return '';
    const date = new Date(value);
    if (Number.isNaN(date.getTime())) return '';
    const sameDay = date.toDateString() === now.toDateString();
    const pad = number => String(number).padStart(2, '0');
    const time = `${pad(date.getHours())}:${pad(date.getMinutes())}`;
    return sameDay ? time : `${date.getMonth() + 1}/${date.getDate()} ${time}`;
}
