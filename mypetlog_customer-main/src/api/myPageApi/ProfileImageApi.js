import {API_SERVER_HOST} from "../apiSource.js";
import axios from "axios";
import {getAccessToken} from "../../hooks/store/tokenStore.jsx";

const prefix = `${API_SERVER_HOST}/api/members/profile/files`;

// 프로필 이미지 업로드
export const uploadProfileImage = async (userId, file) => {
    const formData = new FormData();
    formData.append("file", file); // body에 file

    const res = await axios.post(`${prefix}/upload`, formData, {
        params: { userId }, // query로 userId
        headers: {
            "Content-Type": "multipart/form-data"
            ,Authorization: `Bearer ${getAccessToken()}`,
        },

        withCredentials: true,
    });

    return res.data;
};


// 프로필 이미지 삭제
export const deleteProfileImage = async (userId) => {
    const res = await axios.delete(`${prefix}/delete`, {
        params: { userId },
        headers: {
            "Content-Type": "application/json",
            Authorization: `Bearer ${getAccessToken()}`,
        },
        withCredentials: true,
    });
    return res.data;
}
