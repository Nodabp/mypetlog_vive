import {API_SERVER_HOST} from "../apiSource.js";
import axios from "axios";
import {getAccessToken} from "../../hooks/store/tokenStore.jsx";

const prefix = `${API_SERVER_HOST}/api`;

export const getMyBoard = async (data) => {
    const res = await axios.get(`${prefix}/boards/my`, {
        params: data,
        headers: {
            'Content-Type': 'application/json',
            'Authorization': `Bearer ${getAccessToken()}`,
        },
        withCredentials: true,
        }
    );
    return res.data;
}
export const getMyComment = async (page,size,sortBy,asc,keyword) => {
    const res = await axios.get(`${prefix}/boards/comments/my`, {
            params: {
                page: page,
                size: size,
                sortBy: sortBy,
                asc: asc,
                keyword : keyword,
            },

            headers: {
                'Content-Type': 'application/json',
                'Authorization': `Bearer ${getAccessToken()}`,
            },
            withCredentials: true,
        }
    );
    return res.data;
}









// 회원 탈퇴
// export const unRegisterUser = async ({ userId, currentPassword }) => {
//     const res = await axios.delete(`${prefix}`, {
//         data: { userId, currentPassword }
//     });
//     return res.data;
// };