import { useEffect, useState } from "react";
import { getProductById } from "../../api/shopApi/shopProductApi.js";

export function useProduct(productId) {
    const [product, setProduct] = useState({
        id: 0,
        name: "",
        description: "",
        price: 0,
        stock: 0,
        thumbnailUrl: "",
        active: false,
        categoryId: 0,
        categoryName: "",
        options: [],
        imageUrls: [],
    });

    useEffect(() => {
        (async () => {
            try {
                const p = await getProductById(productId);
                setProduct(p.data);
            } catch (e) {
                console.error("상품 정보 로드 실패:", e);
            }
        })();
    }, [productId]);

    return { product };
}