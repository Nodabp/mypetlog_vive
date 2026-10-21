import { API_SERVER_HOST } from "../apiSource.js";
import axios from "axios";
import { getAccessToken } from "../../hooks/store/tokenStore.jsx";

const productPrefix = `${API_SERVER_HOST}/api/shop/products`;

export const getAllProducts = async (params) => {
    const res = await axios.get(`${productPrefix}`, {
        headers: {
            "Content-Type": "application/json",
            Authorization: `Bearer ${getAccessToken()}`,
        },
        withCredentials: true,
        params,
    });
    return res.data.data;
};

export const getProductById = async (id) => {
    const res = await axios.get(`${productPrefix}/${id}`, {
        headers: {
            "Content-Type": "application/json",
            Authorization: `Bearer ${getAccessToken()}`,
        },
        withCredentials: true,
    });
    return res.data;
};

export const getProductsByCategory = async (categoryId, params) => {
    const res = await axios.get(`${productPrefix}/category/${categoryId}`, {
        headers: {
            "Content-Type": "application/json",
            Authorization: `Bearer ${getAccessToken()}`,
        },
        withCredentials: true,
        params,
    });
    return res.data;
};

export const getCategories = async () => {
    const res = await axios.get(`${productPrefix}/category/parent/hierarchy`, {
        headers: {
            "Content-Type": "application/json",
            Authorization: `Bearer ${getAccessToken()}`,
        },
        withCredentials: true,
    });
    return res.data;
};

export const getProductsByParents = async (parentId, params) => {
    const url = parentId !== null
        ? `${productPrefix}/category/parent/${parentId}`
        : `${productPrefix}/category/parent`;

    const res = await axios.get(url, {
        headers: {
            "Content-Type": "application/json",
            Authorization: `Bearer ${getAccessToken()}`,
        },
        withCredentials: true,
        params,
    });
    return res.data;
};