import axios from "axios";
import {API_SERVER_HOST} from "../apiSource.js";
import {getAccessToken} from "../../hooks/store/tokenStore.jsx";

const prefix = `${API_SERVER_HOST}/api/user/pets`

function checked(response) {
    if(response.data?.success===false) throw new Error(response.data.message || '반려동물 요청 실패');
    return response.data;
}

// userId로 등록된 모든 pet 반환
export const getPetByUserId = async (userId) => {
    const res = await axios.get(`${prefix}/user/${userId}`, {
        headers: {
            'Content-Type': 'application/json',
            'Authorization': `Bearer ${getAccessToken()}`,
        },
    })
    const rows=checked(res);if(!Array.isArray(rows))throw new Error('반려동물 목록 형식 오류');return rows;
}

// petId로 펫 정보 반환
export const getPetByPetId = async (petId) => {
    const res = await axios.get(`${prefix}/${petId}`, {
        headers: {
            'Content-Type': 'application/json',
            'Authorization': `Bearer ${getAccessToken()}`,
        },
        withCredentials: true,
    })
    return checked(res);
}

// pet 등록
export const addPet = async (userId, petData) => {
    const res = await axios.post(`${prefix}/${userId}`, petData, {
        headers: {
            'Content-Type': 'application/json',
            'Authorization': `Bearer ${getAccessToken()}`,
        },
        withCredentials: true,
    })
    return checked(res);
}

// petId 기준으로 수정
export const updatePetById = async (petId, petData) => {
    const res = await axios.put(`${prefix}/${petId}`, petData, {
        headers: {
            'Content-Type': 'application/json',
            'Authorization': `Bearer ${getAccessToken()}`,
        },
        withCredentials: true,
    });
    return checked(res);
};

// petId 기준으로 삭제
export const deletePetById = async (petId) => {
    const res = await axios.delete(`${prefix}/${petId}`, {
        headers: {
            'Content-Type': 'application/json',
            'Authorization': `Bearer ${getAccessToken()}`,
        },
        withCredentials: true,
    });
    return checked(res);
}
