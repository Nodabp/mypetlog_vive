import axios from 'axios';
import {API_SERVER_HOST} from '../apiSource.js';
import {getAccessToken} from '../../hooks/store/tokenStore.jsx';

async function request(method, path, data, params) {
    const token = getAccessToken();
    const response = await axios.request({method, url: API_SERVER_HOST + '/api/market' + path,
        data, params, withCredentials: true, headers: {...(token ? {Authorization: 'Bearer ' + token} : {}), ...(typeof data === 'string' ? {'Content-Type': 'text/plain; charset=utf-8'} : {})}});
    if (response.status === 204) return null;
    if (response.data?.success !== true) throw new Error(response.data?.message || '요청을 처리하지 못했습니다.');
    return response.data.data;
}
export async function listMarket(mode, params) {
    const paths = {all: params.keyword ? '/products/search' : '/products/all', mine: '/products/my-products',
        favorites: '/favorites/my', buying: '/transactions/my', selling: '/transactions/selling'};
    if (!paths[mode]) throw new Error('알 수 없는 목록입니다.');
    const result = await request('get', paths[mode], undefined, params);
    if (!Array.isArray(result?.content) || !Number.isInteger(result.totalPages)) throw new Error('목록 응답을 확인할 수 없습니다.');
    return result;
}
function entity(result, key = 'id') {
    if (!result?.[key]) throw new Error('저장 결과를 확인할 수 없습니다.');
    return result;
}
export const getMarketProduct = id => request('get', '/products/' + id);
export const saveMarketProduct = async (id, data) => entity(await request(id ? 'put' : 'post', '/products' + (id ? '/' + id : ''), data));
export const deleteMarketProduct = id => request('delete', '/products/' + id);
export const getMarketImages = id => request('get', '/files/' + id);
export const getMarketComments = (id, page = 1) => request('get', '/comments/' + id, undefined, {page, size: 20, sortBy: 'createdAt', asc: true});
export const addMarketComment = async (id, content) => entity(await request('post', '/comments/' + id, content));
export const getMarketFavorite = id => request('get', '/favorites/' + id + '/status');
export const setMarketFavorite = (id, enabled) => request(enabled ? 'post' : 'delete', '/favorites/' + id);
export const requestMarketTrade = async (id, note) => entity(await request('post', '/transactions/' + id, note || undefined), 'transactionId');
export const changeMarketTrade = async (id, status) => entity(await request('patch', '/transactions/' + id + '/status', undefined, {status}), 'transactionId');
export async function uploadMarketImages(id, files) {
    if (!Array.isArray(files) || !files.length || files.length > 5) throw new Error('사진은 한 번에 1~5개 선택해 주세요.');
    const form = new FormData();
    files.forEach(file => form.append('files', file));
    const results = await request('post', '/files/' + id, form);
    if (!Array.isArray(results) || results.length !== files.length) throw new Error('사진 등록 결과를 확인할 수 없습니다.');
    return results;
}
export const deleteMarketImages = id => request('delete', '/files/' + id);
export const marketError = error => error.response?.data?.message ||
    (error.code === 'ERR_NETWORK' || error.message === 'Network Error'
        ? '서버에 연결하지 못했습니다. 잠시 후 다시 시도해 주세요.'
        : error.message || '잠시 후 다시 시도해 주세요.');

export const editMarketComment = (id, content) => request('put', '/comments/' + id, content);
export const deleteMarketComment = id => request('delete', '/comments/' + id);
