import {useCallback, useEffect, useRef, useState} from 'react';
import {getMarketChatMessages, getMarketChatRoom, markMarketChatRead} from '../../api/marketApi/marketChatApi.js';
import {createMarketChatTransport} from '../../api/marketApi/marketChatTransport.js';
import {chatContent, chatErrorMessage, firstServerId, lastServerId, mergeMessages, newClientMessageId} from '../../pages/market/chatModel.js';

const INITIAL_SIZE = 30;
const OLDER_SIZE = 30;

/**
 * 채팅방 하나의 상태. 방이 바뀌면 호출하는 쪽에서 key로 다시 마운트한다.
 * 수신·전송은 marketChatTransport에 위임해 폴링 ↔ STOMP 교체 시 이 훅은 그대로 둔다.
 */
export function useMarketChatRoom(roomCode) {
    const [room, setRoom] = useState(null);
    const [messages, setMessages] = useState([]);
    const [hasOlder, setHasOlder] = useState(false);
    const [status, setStatus] = useState('loading');
    const [error, setError] = useState(null);
    const [olderLoading, setOlderLoading] = useState(false);
    const [olderError, setOlderError] = useState('');
    const [liveError, setLiveError] = useState('');
    const [sendError, setSendError] = useState('');
    const [revision, setRevision] = useState(0);
    const messagesRef = useRef([]);
    const transportRef = useRef(null);
    const reading = useRef(false);
    const olderLock = useRef(false);

    const apply = useCallback(incoming => {
        messagesRef.current = mergeMessages(messagesRef.current, incoming);
        setMessages(messagesRef.current);
    }, []);

    const markRead = useCallback(() => {
        if (reading.current) return;
        reading.current = true;
        markMarketChatRead(roomCode).catch(() => {}).finally(() => { reading.current = false; });
    }, [roomCode]);

    useEffect(() => {
        let active = true;
        let transport = null;
        Promise.all([getMarketChatRoom(roomCode), getMarketChatMessages(roomCode, {size: INITIAL_SIZE})])
            .then(([found, slice]) => {
                if (!active) return;
                setRoom(found);
                messagesRef.current = mergeMessages([], slice.messages);
                setMessages(messagesRef.current);
                setHasOlder(slice.hasMore);
                setStatus('ready'); setError(null);
                markRead();
                transport = createMarketChatTransport(roomCode, {
                    getLastId: () => lastServerId(messagesRef.current),
                    needsReadSync: () => messagesRef.current.some(message => message.mine && message.id != null && !message.readAt),
                    onMessages: incoming => {
                        setLiveError('');
                        const known = new Set(messagesRef.current.map(message => message.id));
                        apply(incoming);
                        if (incoming.some(message => !message.mine && !known.has(message.id))) markRead();
                    },
                    onError: reason => setLiveError(chatErrorMessage(reason, 'room')),
                });
                transportRef.current = transport;
                transport.start();
            })
            .catch(reason => {
                if (!active) return;
                setStatus('error');
                setError({status: reason?.response?.status, message: chatErrorMessage(reason, 'room')});
            });
        return () => {
            active = false;
            transport?.stop();
            if (transportRef.current === transport) transportRef.current = null;
        };
    }, [roomCode, revision, apply, markRead]);

    const reload = useCallback(() => { setStatus('loading'); setError(null); setRevision(value => value + 1); }, []);

    const loadOlder = useCallback(async () => {
        const before = firstServerId(messagesRef.current);
        if (olderLock.current || before == null) return false;
        olderLock.current = true;
        setOlderLoading(true); setOlderError('');
        try {
            const slice = await getMarketChatMessages(roomCode, {before, size: OLDER_SIZE});
            apply(slice.messages);
            setHasOlder(slice.hasMore);
            return slice.messages.length > 0;
        } catch (reason) {
            setOlderError(chatErrorMessage(reason, 'room'));
            return false;
        } finally {
            olderLock.current = false;
            setOlderLoading(false);
        }
    }, [roomCode, apply]);

    const deliver = useCallback(async pending => {
        const update = patch => {
            messagesRef.current = messagesRef.current.map(message =>
                message.id == null && message.clientMessageId === pending.clientMessageId ? {...message, ...patch} : message);
            setMessages(messagesRef.current);
        };
        update({status: 'sending'});
        setSendError('');
        try {
            const saved = await (transportRef.current?.send ?? (() => Promise.reject(new Error('채팅 연결이 준비되지 않았습니다.'))))(pending.clientMessageId, pending.content);
            apply([saved]);
            return true;
        } catch (reason) {
            update({status: 'failed'});
            setSendError(chatErrorMessage(reason, 'send'));
            return false;
        }
    }, [apply]);

    /** 성공적으로 큐에 올리면 true(입력창 비우기용). */
    const send = useCallback(text => {
        const content = chatContent(text);
        if (!content) { setSendError('메시지는 1~1000자로 입력해 주세요.'); return false; }
        const pending = {id: null, clientMessageId: newClientMessageId(), content, mine: true, type: 'TEXT',
            createdAt: new Date().toISOString(), readAt: null, status: 'sending'};
        messagesRef.current = [...messagesRef.current, pending];
        setMessages(messagesRef.current);
        deliver(pending);
        return true;
    }, [deliver]);

    /** 실패한 메시지를 같은 clientMessageId로 다시 보낸다(서버가 중복 저장하지 않음). */
    const retry = useCallback(clientMessageId => {
        const pending = messagesRef.current.find(message => message.id == null && message.clientMessageId === clientMessageId);
        if (pending && pending.status !== 'sending') deliver(pending);
    }, [deliver]);

    const discard = useCallback(clientMessageId => {
        messagesRef.current = messagesRef.current.filter(message => !(message.id == null && message.clientMessageId === clientMessageId));
        setMessages(messagesRef.current);
    }, []);

    return {room, messages, hasOlder, status, error, olderLoading, olderError, liveError, sendError,
        reload, loadOlder, send, retry, discard};
}
