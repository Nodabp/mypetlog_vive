import axios from "axios";
import {API_SERVER_HOST} from "../apiSource.js";
import {getAccessToken} from "../../hooks/store/tokenStore.jsx";

const prefix = `${API_SERVER_HOST}/api/boards`

// 게시글 좋아요 등록
export const postLikeCount = async (boardId, userId) => {
    try {
        const res = await axios.post(
            `${prefix}/${boardId}/likes`,
            null, // POST body 없으니까 null
            {
                params: {userId} // query string으로 전달
                ,
                headers: {
                    'Content-Type': 'application/json',
                    'Authorization': `Bearer ${getAccessToken()}`,
                },
                withCredentials: true,
            }
        );
        return res.data;
    } catch (error) {
        console.error("좋아요 등록 중 오류 발생:", error);
        throw error;
    }
};


// 게시글 좋아요 취소
export const deleteLikeCount = async (boardId, userId) => {
    try {
        const res = await axios.delete(
            `${prefix}/${boardId}/likes/${userId}`, {
                headers: {
                    'Content-Type': 'application/json',
                    'Authorization': `Bearer ${getAccessToken()}`,
                },
                withCredentials: true,
            }
        );
        return res.data;
    } catch (error) {
        console.error("좋아요 등록 중 오류 발생:", error);
        throw error;
    }
};

// 게시글 id별 좋아요 수 조회
export const getLikeCount = async (boardId) => {
    try {
        const res = await axios.get(`${prefix}/${boardId}/likes/count`, {
            headers: {
                'Content-Type': 'application/json',
                'Authorization': `Bearer ${getAccessToken()}`,
            },
            withCredentials: true,
        });
        return res.data;
    } catch (error) {
        console.error("좋아요 등록 중 오류 발생:", error);
    }
}

// 사용자별 게시글 좋아요 여부 조회 -- true, false --
export const isLikeDone = async (boardId, userId) => {
    try {
        const res = await axios.get(`${prefix}/${boardId}/likes/check`, {
            params: {
                userId: userId
            },
            headers: {
                'Content-Type': 'application/json',
                'Authorization': `Bearer ${getAccessToken()}`,
            },
            withCredentials: true,

        });
        return res.data;
    } catch (error) {
        console.error("좋아요를 이미 등록하셨습니다.", error);
    }
}