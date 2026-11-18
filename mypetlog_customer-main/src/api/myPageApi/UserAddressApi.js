import {API_SERVER_HOST} from "../apiSource.js";
import axios from "axios";
import {getAccessToken} from "../../hooks/store/tokenStore.jsx";

const prefix = `${API_SERVER_HOST}/api/user`;

function checked(response) {
    if (response.data?.success === false) throw new Error(response.data.message || '배송지 요청 실패');
    return response.data;
}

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
    const rows = checked(res);
    if (!Array.isArray(rows)) throw new Error('배송지 응답 형식 오류');
    return rows;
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
    return checked(res);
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
    return checked(res);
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
    return checked(res);
};
