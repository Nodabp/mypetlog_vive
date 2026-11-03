import axios from "axios";
import {API_SERVER_HOST} from "../apiSource.js";
import {getAccessToken} from "../../hooks/store/tokenStore.jsx";

const prefix = `${API_SERVER_HOST}/api/pets/profile/files`

// pet 이미지 파일 업로드
export const uploadPetImage = async (petId, fileData) => {
    const res = await axios.post(`${prefix}/upload`, fileData, {
        params: { petId: petId }, // query로 petId 전달
        headers: {
            'Content-Type': 'multipart/form-data',
            'Authorization': `Bearer ${getAccessToken()}`,
        },
        withCredentials: true,
    });
    if(!res.data?.success)throw new Error('반려동물 이미지 업로드 실패');
    return res.data;
};

// pet 이미지 파일 삭제
export const deletePetImage = async (petId) => {
    const res = await axios.delete(`${prefix}/delete`, {
        params: { petId },
        headers: {
            'Content-Type': 'application/json',
            'Authorization': `Bearer ${getAccessToken()}`,
        },
        withCredentials: true,
    });
    if(!res.data?.success)throw new Error('반려동물 이미지 삭제 실패');
    return res.data;
};
