import axios from "axios";
import {API_SERVER_HOST} from "../apiSource.js";
import {getAccessToken} from "../../hooks/store/tokenStore.jsx";

const prefix = `${API_SERVER_HOST}/api/pet-types`

// 펫 타입 / 품종 조회
export const getPetTypeBreed = async () => {
    const res = await axios.get(`${prefix}`, {
        headers: {
            'Content-Type': 'application/json',
            'Authorization': `Bearer ${getAccessToken()}`,
        },
        withCredentials: true,
    })
    return res.data
}