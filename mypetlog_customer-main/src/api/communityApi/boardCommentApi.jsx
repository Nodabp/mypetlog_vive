import axios from "axios";
import {API_SERVER_HOST} from "../apiSource.js";
import {getAccessToken} from "../../hooks/store/tokenStore.jsx";

const prefix = `${API_SERVER_HOST}/api/boards/comments`

// 해당 boardId의 전체 댓글 불러오기
export const getCommentByBoardId = async (boardId, pageParam) => {
    const { page, size, sortBy, asc } = pageParam;
    const res = await axios.get(`${prefix}/board/${boardId}`, {
        params: { page, size, sortBy, asc },
            headers: {
            'Content-Type': 'application/json',
                'Authorization': `Bearer ${getAccessToken()}`,
        },
        withCredentials: true,

    });
    return res.data;
};

// 댓글 등록
export const addComment = async (board) => {
    const res = await axios.post(`${prefix}`, board, {
        headers: {
            'Content-Type': 'application/json',
            'Authorization': `Bearer ${getAccessToken()}`,
        },
        withCredentials: true,
    }
    );
    return res.data;
}

// 댓글 수정
export const modifyCommentById = async (id, comment) => {
    const res = await axios.put(`${prefix}/${id}`, comment, {
        headers: {
            'Content-Type': 'application/json',
            'Authorization': `Bearer ${getAccessToken()}`,
        },
        withCredentials: true,
    })
    return res.data
}

// 댓글 삭제
export const deleteCommentById = async (id) => {
    const res = await axios.delete(`${prefix}/${id}`, {
        headers: {
            'Content-Type': 'application/json',
            'Authorization': `Bearer ${getAccessToken()}`,
        },
        withCredentials: true,
    })
    return res.data
}