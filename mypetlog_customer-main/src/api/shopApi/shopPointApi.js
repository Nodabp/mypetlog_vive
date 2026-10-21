import {API_SERVER_HOST} from "../apiSource.js";
import axios from "axios";
import {getAccessToken} from "../../hooks/store/tokenStore.jsx";

const pointPrefix = `${API_SERVER_HOST}/api/points`

export const getPointHistory = async (userId) => {
    const res = await axios.get(`${pointPrefix}/history`, {
        params: {userId: userId},
        headers: {
            "Content-Type": "application/json",
            Authorization: `Bearer ${getAccessToken()}`,
        },
        withCredentials: true,
    })
    return res.data
}

export const getPointBalance = async (userId) => {
    const res = await axios.get(`${pointPrefix}/balance`, {
        params: {userId: userId},
        headers: {
            "Content-Type": "application/json",
            Authorization: `Bearer ${getAccessToken()}`,
        },
        withCredentials: true,
    })
    return res.data
}