import axios from "axios";
import {API_SERVER_HOST} from "../apiSource.js";
import {getAccessToken} from "../../hooks/store/tokenStore.jsx";

// 다중 파일 업로드
export const uploadFiles = async (files, targetType, targetId) => {
    const formData = new FormData();

    // files 배열의 모든 파일 추가
    files.forEach((file) => formData.append("files", file));

    // targetType, targetId 추가
    formData.append("targetType", targetType);
    formData.append("targetId", targetId);

    const res = await axios.post(
        `${API_SERVER_HOST}/api/files/upload/multiple`,
        formData,
        {
            headers: {
                "Content-Type": "multipart/form-data",
                Authorization: `Bearer ${getAccessToken()}`
            },
            withCredentials: true,
        }
    );

    return res.data;
};

// 파일의 업로드 규칙 -> 썸네일은 동일 폴더 내 thumbs 폴더내 .jpg