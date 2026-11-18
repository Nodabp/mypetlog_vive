import {API_SERVER_HOST} from "../apiSource.js";
import axios from "axios";
import {getAccessToken} from "../../hooks/store/tokenStore.jsx";

const prefix = `${API_SERVER_HOST}/api/users`;

// 회원 탈퇴
export const unRegisterUser = async ({ userId, currentPassword }) => {
    const res = await axios.delete(`${prefix}`, {
        data: { userId, currentPassword },
        headers: {
            "Content-Type": "application/json",
            Authorization: `Bearer ${getAccessToken()}`,
        },
        withCredentials: true,
    });
    return res.data;
};

// 회원 정보 수정
export const updateUser = async ({user}) => {
    const res = await axios.put(`${prefix}`, user, {
        headers: {
            "Content-Type": "application/json",
            Authorization: `Bearer ${getAccessToken()}`,
        },
        withCredentials: true,
    });
    if (res.data?.success === false) throw new Error(res.data.message || '회원 정보 수정 실패');
    return res.data;
}

// 내가 작성한 게시글 조회
