import {API_SERVER_HOST} from "../apiSource.js";
import axios from "axios";

const prefix = `${API_SERVER_HOST}/api`

export const postSignUp = async (user) => {
    const res = await axios.post(`${prefix}/signup`, user,{
        headers: {
            'Content-Type': 'application/json',
        },
        withCredentials: true,
    })

    return res.data
}