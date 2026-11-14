import axios from "axios";
import {API_SERVER_HOST} from "../apiSource.js";
import {getAccessToken} from "../../hooks/store/tokenStore.jsx";

const prefix = `${API_SERVER_HOST}/api/boards`

export const replaceBoardImages = async (boardId, files) => {
    const form = new FormData();
    files.forEach(file => form.append('files', file));
    const response = await axios.put(`${prefix}/${boardId}/files`, form, {
        headers: {Authorization: `Bearer ${getAccessToken()}`}, withCredentials: true,
    });
    return response.data;
};

export const getOne = async (id) => {
    const res = await axios.get(`${prefix}/${id}`, {
        headers: {
            'Content-Type': 'application/json',
            'Authorization': `Bearer ${getAccessToken()}`,
        },
        withCredentials: true,
    })
    return res.data
}

export const getList = async (pageParam) => {
    console.log(prefix)

    const {page, size, sortBy, asc} = pageParam
    const res = await axios.get(`${prefix}`, {
        params: {page: page, size: size, sortBy: sortBy, asc: asc},
        headers: {
            'Content-Type': 'application/json',
            'Authorization': `Bearer ${getAccessToken()}`,
        },
        withCredentials: true,

    })
    return res.data
}

export const getPopularList = async () => {
    const res = await axios.get(`${prefix}/popular`, {
        headers: {
            'Content-Type': 'application/json',
            'Authorization': `Bearer ${getAccessToken()}`,
        },
        withCredentials: true,
    })
    return res.data
}

// 게시글 단건 조회
export const getBoardById = async (id) => {
    const res = await axios.get(`${prefix}/${id}`, {
        headers: {
            'Content-Type': 'application/json',
            'Authorization': `Bearer ${getAccessToken()}`,
        },
        withCredentials: true,
    })
    return res.data
}


export const getListByPetTypeId = async (petTypeId, categoryId, pageParam) => {
    const {page = 1, size = 10, sortBy = "id", asc = true, keyword = ""} = pageParam || {};
    const res = await axios.get(`${prefix}/list`, {
        params: {
            petTypeId,
            categoryId,
            page,
            size,
            sortBy,
            asc,
            keyword,
        },
        headers: {
            'Content-Type': 'application/json',
            'Authorization': `Bearer ${getAccessToken()}`,
        },
        withCredentials: true,

    });
    return res.data;
}

// boardId로 이미지 받아오기
export const getBoardImage = async (boardId) => {
    const res = await axios.get(`${prefix}/${boardId}/files`, {
        headers: {
            'Content-Type': 'application/json',
            'Authorization': `Bearer ${getAccessToken()}`,
        },
        withCredentials: true,
    });
    return res.data;
}

// 게시글 생성
export const addBoard = async (board) => {
    const res = await axios.post(`${prefix}`, board, {
        headers: {
            'Content-Type': 'application/json',
            'Authorization': `Bearer ${getAccessToken()}`,
        },
        withCredentials: true,
    })
    return res.data
}

// 게시글 수정
export const modifyBoardById = async (id, board) => {
    const res = await axios.put(`${prefix}/${id}`, board, {
        headers: {
            'Content-Type': 'application/json',
            'Authorization': `Bearer ${getAccessToken()}`,
        },
        withCredentials: true,
    })
    return res.data
}

// 게시글 삭제
export const deleteBoardById = async (id) => {
    const res = await axios.delete(`${prefix}/${id}`, {
        headers: {
            'Content-Type': 'application/json',
            'Authorization': `Bearer ${getAccessToken()}`,
        },
        withCredentials: true,
    })
    return res.data
}

// 이미지 삭제
export const deleteImageById = async (boardId) => {
    const res = await axios.delete(`${prefix}/${boardId}/files`, {
        headers: {
            'Content-Type': 'application/json',
            'Authorization': `Bearer ${getAccessToken()}`,
        },
        withCredentials: true,
    })
    return res.data
}
