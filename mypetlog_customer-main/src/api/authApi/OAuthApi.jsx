import axios from "axios";
import {API_SERVER_HOST} from "../apiSource.js";
import {getAccessToken} from "../../hooks/store/tokenStore.jsx";

const prefix = `${API_SERVER_HOST}/api/oauth`

export const getKakao = async () => {
    const res = await axios.get(`${prefix}/kakao`,{
        headers: {
            "Content-Type": "application/json",
        },
        withCredentials: true,
    })
    return res.data
}

export const getGoogle = async () => {
    const res = await axios.get(`${prefix}/google`,{
        headers: {
            "Content-Type": "application/json",
        },
        withCredentials: true,
    })
    return res.data
}