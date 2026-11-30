import axios from 'axios';
import {API_SERVER_HOST} from '../apiSource.js';

// 인증 헤더·토큰 갱신은 config/apiConfig.jsx의 전역 axios 인터셉터가 처리한다.
async function request(method, path, data, params) {
    const response = await axios.request({method, url: API_SERVER_HOST + '/api/chat/market' + path,
        data, params, withCredentials: true});
    if (response.data?.success !== true) throw new Error(response.data?.message || '요청을 처리하지 못했습니다.');
    return response.data.data;
}

function room(result) {
    if (typeof result?.roomCode !== 'string' || !result.roomCode) throw new Error('채팅방 응답을 확인할 수 없습니다.');
    return result;
}

function slice(result) {
    if (!Array.isArray(result?.messages) || typeof result.hasMore !== 'boolean') throw new Error('메시지 응답을 확인할 수 없습니다.');
    return result;
}

export const openMarketChatRoom = async productId => room(await request('post', `/products/${encodeURIComponent(productId)}/room`));

export async function listMarketChatRooms(page = 1, size = 20) {
    const result = await request('get', '/rooms', undefined, {page, size});
    if (!Array.isArray(result?.content) || !Number.isInteger(result.totalPages)) throw new Error('채팅 목록 응답을 확인할 수 없습니다.');
    return result;
}

export const getMarketChatRoom = async roomCode => room(await request('get', `/rooms/${encodeURIComponent(roomCode)}`));

/** before/after 중 하나만 넘긴다. 결과 messages는 항상 오래된순이다. */
export const getMarketChatMessages = async (roomCode, {before, after, size} = {}) =>
    slice(await request('get', `/rooms/${encodeURIComponent(roomCode)}/messages`, undefined, {before, after, size}));

export async function sendMarketChatMessage(roomCode, clientMessageId, content) {
    const result = await request('post', `/rooms/${encodeURIComponent(roomCode)}/messages`, {clientMessageId, content});
    if (!result?.id) throw new Error('전송 결과를 확인할 수 없습니다.');
    return result;
}

export const markMarketChatRead = roomCode => request('post', `/rooms/${encodeURIComponent(roomCode)}/read`);
