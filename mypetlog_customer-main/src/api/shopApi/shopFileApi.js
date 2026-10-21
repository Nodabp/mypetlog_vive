import { API_SERVER_HOST } from "../apiSource.js";
import axios from "axios";
import { getAccessToken } from "../../hooks/store/tokenStore.jsx";

const productFilePrefix = `${API_SERVER_HOST}/api/product-files`;

export const uploadProductImage = async (productId, fileData) => {
    const res = await axios.post(`${productFilePrefix}/${productId}`, fileData, {
        headers: {
            "Content-Type": "multipart/form-data",
            Authorization: `Bearer ${getAccessToken()}`,
        },
        withCredentials: true,
    });
    return res.data;
};

export const deleteProductImage = async (productId, imageUrl) => {
    const res = await axios.delete(`${productFilePrefix}/${productId}`, {
        params: { imageUrl },
        headers: {
            "Content-Type": "application/json",
            Authorization: `Bearer ${getAccessToken()}`,
        },
        withCredentials: true,
    });
    return res.data;
};
