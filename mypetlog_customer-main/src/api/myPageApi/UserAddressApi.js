import {API_SERVER_HOST} from "../apiSource.js";
import axios from "axios";
import {getAccessToken} from "../../hooks/store/tokenStore.jsx";
import {data} from "react-router-dom";

const prefix = `${API_SERVER_HOST}/api/user`;

// user주소 받아오는 메서드
export const getUserAddress = async (userId) => {
    const res = await axios.get(`${prefix}/addresses`,
        {
            headers: {
                'Content-Type': 'application/json',
                'Authorization': `Bearer ${getAccessToken()}`,
            },
            params: {userId}  // 여기에 userId 넣기
        });
    return res.data;
};

// 배송지 등록
export const addAddress = async (userId, address) => {
    const res = await axios.post(
        `${prefix}/addresses`,   // POST URL
        address,                 // request body
        {
            headers: {
                'Content-Type': 'application/json',
                'Authorization': `Bearer ${getAccessToken()}`,
            },
            params: {userId},  // query parameter
        }
    );
    return res.data;
};

// 배송지 삭제
export const deleteAddress = async (userId, addressId) => {
    const res = await axios.delete(
        `${prefix}/addresses/${addressId}`,
        {
            headers: {
                'Content-Type': 'application/json',
                'Authorization': `Bearer ${getAccessToken()}`,
            },
            params: { userId }, // 여기 같이 넣기
        }
    );
    return res.data;
};

// 기본 배송지로 설정
export const setDefaultAddress = async (userId, addressId) => {
    const res = await axios.patch(
        `${prefix}/addresses/${addressId}/default`, // URL
        null, // PATCH 바디가 없으면 null
        {
            headers: {
                "Content-Type": "application/json",
                "Authorization": `Bearer ${getAccessToken()}`,
            },
            params: { userId }, // 쿼리 파라미터
        }
    );
    return res.data;
};
