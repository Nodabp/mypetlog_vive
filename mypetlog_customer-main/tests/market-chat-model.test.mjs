import test from 'node:test';
import assert from 'node:assert/strict';
import {chatContent, chatErrorMessage, CLIENT_MESSAGE_ID, firstServerId, lastServerId, mergeMessages, newClientMessageId} from '../src/pages/market/chatModel.js';

const msg = (id, extra = {}) => ({id, clientMessageId: 'cid-' + id + '-xxxx', mine: false, content: 'm' + id, readAt: null, ...extra});

test('client message ids match the server pattern and are unique', () => {
    const ids = new Set(Array.from({length: 50}, newClientMessageId));
    assert.equal(ids.size, 50);
    for (const id of ids) assert.match(id, CLIENT_MESSAGE_ID);
});

test('content is trimmed and limited to 1..1000 characters', () => {
    assert.equal(chatContent('  hi  '), 'hi');
    assert.equal(chatContent('   '), null);
    assert.equal(chatContent('a'.repeat(1000)).length, 1000);
    assert.equal(chatContent('a'.repeat(1001)), null);
});

test('merge sorts by id, dedupes, and updates readAt of existing messages', () => {
    const merged = mergeMessages([msg(3), msg(1)], [msg(2), msg(3, {readAt: '2026-11-30T10:00:00'})]);
    assert.deepEqual(merged.map(m => m.id), [1, 2, 3]);
    assert.equal(merged[2].readAt, '2026-11-30T10:00:00');
});

test('server echo replaces the pending message with the same clientMessageId', () => {
    const pending = {id: null, clientMessageId: 'pending-0001', mine: true, content: 'hello', status: 'sending'};
    const other = {id: null, clientMessageId: 'pending-0002', mine: true, content: 'second', status: 'failed'};
    const merged = mergeMessages([msg(1), pending, other], [{...msg(5), mine: true, clientMessageId: 'pending-0001'}]);
    assert.deepEqual(merged.map(m => m.id ?? m.clientMessageId), [1, 5, 'pending-0002']);
    assert.equal(lastServerId(merged), 5);
    assert.equal(firstServerId(merged), 1);
    assert.equal(lastServerId([other]), null);
});

test('error statuses map to user-facing messages', () => {
    const err = status => ({response: {status, data: {message: 'server'}}});
    assert.match(chatErrorMessage(err(404), 'room'), /채팅방을 찾을 수 없습니다/);
    assert.match(chatErrorMessage(err(404), 'open'), /상품을 찾을 수 없습니다/);
    assert.match(chatErrorMessage(err(403), 'open'), /내가 올린 상품/);
    assert.match(chatErrorMessage(err(409), 'open'), /판매가 끝난/);
    assert.match(chatErrorMessage(err(400), 'send'), /1~1000자/);
    assert.match(chatErrorMessage({code: 'ERR_NETWORK', message: 'Network Error'}), /서버에 연결하지 못했습니다/);
});
