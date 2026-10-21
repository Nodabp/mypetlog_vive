import axios from "axios";
import {API_SERVER_HOST} from "../apiSource.js";
import {getAccessToken} from "../../hooks/store/tokenStore.jsx";

const prefix = `${API_SERVER_HOST}/api/user/pets`

// userId로 등록된 모든 pet 반환
export const getPetByUserId = async (userId) => {
    const res = await axios.get(`${prefix}/user/${userId}`, {
        headers: {
            'Content-Type': 'application/json',
            'Authorization': `Bearer ${getAccessToken()}`,
        },
    })
    return res.data
}

// petId로 펫 정보 반환
export const getPetByPetId = async (petId) => {
    const res = await axios.get(`${prefix}/${petId}`, {
        headers: {
            'Content-Type': 'application/json',
            'Authorization': `Bearer ${getAccessToken()}`,
            withCredentials: true,
        },
    })
    return res.data;
}

// pet 등록
export const addPet = async (userId, petData) => {
    const res = await axios.post(`${prefix}/${userId}`, petData, {
        headers: {
            'Content-Type': 'application/json',
            'Authorization': `Bearer ${getAccessToken()}`,
            withCredentials: true,
        }
    })
    return res.data;
}

// petId 기준으로 수정
export const updatePetById = async (petId, petData) => {
    const res = await axios.put(`${prefix}/${petId}`, petData, {
        headers: {
            'Content-Type': 'application/json',
            'Authorization': `Bearer ${getAccessToken()}`,
            withCredentials: true,
        },
    });
    return res.data;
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
    return res.data;
}
