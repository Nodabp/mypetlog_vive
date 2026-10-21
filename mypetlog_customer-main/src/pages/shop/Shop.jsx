import {useEffect, useState} from "react";
import {useNavigate, useSearchParams} from "react-router-dom";
import {CircleStar} from "lucide-react";
import {FaSearch} from "react-icons/fa";
import {getProductsByParents} from "../../api/shopApi/shopProductApi.js";
import categoryUI from "../../data/shopData.jsx";
import CategorySelector from "../../components/shop/CategorySelector.jsx";
import ProductCard from "../../components/shop/ProductCard.jsx";
import ShopPagination from "../../components/shop/ShopPagination.jsx";

const Shop = () => {
    const [activeCat, setActiveCat] = useState("전체"); // label 기준
    const [products, setProducts] = useState([]);
    const [pageInfo, setPageInfo] = useState({
        page: 0,
        size: 8,
        totalPages: 1,
        hasPrev: false,
        hasNext: false,
        keyword: "",
        minAmount: 0,
        maxAmount: 1000000,
    });
    const [loading, setLoading] = useState(false);
    const [keyword, setKeyword] = useState("");
    const [searchParams] = useSearchParams();
    const navigate = useNavigate();

    const fetchProducts = async (label = activeCat, page = 0) => {
        if (label !== activeCat) setActiveCat(label);

        navigate(
            /* 파라미터 추가 */
            `/shop?category=${label}&page=${page}&keyword=${keyword}&minAmount=${pageInfo.minAmount}&maxAmount=${pageInfo.maxAmount}`
        );

        setLoading(true);

        const selected = categoryUI.find((cat) => cat.label === label);
        const parentId = selected?.id ?? null;

        const res = await getProductsByParents(parentId, {
            page,
            size: pageInfo.size,
            sortBy: "createdAt",
            asc: false,
            keyword: keyword,
            minAmount: pageInfo.minAmount,
            maxAmount: pageInfo.maxAmount,
        });

        if (res.success) {
            setProducts(res.data.content);
            setPageInfo((prev) => ({
                ...prev,
                page: res.data.page,
                size: res.data.size,
                totalPages: res.data.totalPages,
                hasPrev: res.data.hasPrev,
                hasNext: res.data.hasNext,
            }));
        }


        setLoading(false);
    };

    useEffect(() => {
        /* url 파리미터에서 값 갱신 */
        const category = searchParams.get("category") ?? "전체";
        const page = parseInt(searchParams.get("page") ?? "0");
        const keywordParam = searchParams.get("keyword") ?? "";
        const minAmount = parseInt(searchParams.get("minAmount") ?? "0");
        const maxAmount = parseInt(searchParams.get("maxAmount") ?? "1000000");

        setKeyword(keywordParam);
        setPageInfo({
            page,
            size: 9,
            totalPages: 1,
            hasPrev: false,
            hasNext: false,
            keyword: keywordParam,
            minAmount,
            maxAmount,
        });

        fetchProducts(category, page);
    }, []);

    const handleSearch = () => {
        /* 검색 */
        fetchProducts(activeCat, 0);
    };

    useEffect(() => {
        /* 엔터 */
        const handleEnter = (e) => {
            if (e.key === "Enter") handleSearch();
        };
        window.addEventListener("keydown", handleEnter);
        return () => window.removeEventListener("keydown", handleEnter);
    }, [keyword]);


    {/* 베스트 상품 부분 */}
    const [bestItems, setBestItems] = useState([]);

    useEffect(() => {
        // BEST ITEM: 전체 상품 중 3개 랜덤
        const fetchBestItems = async () => {
            const res = await getProductsByParents(null, {
                page: 0,
                size: 100, // 충분히 많이 가져오기 (예: 100개)
                sortBy: "createdAt",
                asc: false,
            });
            if (res.success) {
                const activeProducts = res.data.content.filter((p) => p.active);
                const randomThree = activeProducts
                    .sort(() => Math.random() - 0.5)
                    .slice(0, 3);
                setBestItems(randomThree);
            }
        };

        fetchBestItems();
    }, []);



    return (
        <div className="container mx-auto px-4 sm:px-6 md:px-10 lg:px-20 mb-10 mt-6">
            {/* 배너 */}
            <div
                className="relative bg-center bg-cover h-[400px] text-white rounded-lg overflow-hidden"
                style={{backgroundImage: "url('/1755074646711.png')"}}
            >
                <div className="absolute inset-0 bg-black/40 flex flex-col p-8">
                    <h1 className="text-4xl md:text-5xl font-bold">MYPETLOG SHOP</h1>
                    <p className="mt-4 text-lg md:text-xl">당신의 반려동물을 위한 특별한 상품</p>
                </div>
            </div>

            {/* BEST ITEM */}
            <h1 className="text-center pt-12 text-2xl font-extrabold flex items-center justify-center gap-2">
                <CircleStar className="text-yellow-400 text-4xl" /> BEST ITEM
            </h1>

            <div className="flex flex-wrap justify-evenly gap-6 mt-8">
                {bestItems.length === 0 ? (
                    <p className="text-gray-500">추천 상품을 불러오는 중입니다...</p>
                ) : (
                    bestItems.map((p, index) => (
                        <ProductCard key={p.id ?? index} product={p} params={pageInfo} />
                    ))
                )}
            </div>


            {/* 검색 */}
            <div className="flex w-full mb-4 relative mt-8">
                <input
                    type="text"
                    placeholder="검색어를 입력하세요"
                    value={keyword}
                    onChange={(e) => setKeyword(e.target.value)}
                    onKeyDown={(e) => e.key === "Enter" && fetchProducts(activeCat, 0)}
                    className="flex-1 py-2 pl-4 pr-4 border border-gray-300 rounded-l-lg focus:outline-none focus:ring-2 focus:ring-blue-500 focus:border-blue-500"
                />
                <button
                    onClick={() => fetchProducts(activeCat, 0)}
                    className="bg-indigo-500 hover:bg-indigo-600 text-white px-4 rounded-r-lg flex items-center justify-center"
                >
                    <FaSearch />
                </button>
            </div>


            {/* 카테고리 */}
            <div className="p-4 pb-10">
                <h1 className="font-extrabold text-2xl mb-12 text-center">카테고리</h1>
                <CategorySelector categories={categoryUI} activeCat={activeCat} onSelect={fetchProducts}/>
            </div>

            <hr className="border border-gray-300"/>

            {/* 상품 목록 */}
            <div className="flex flex-wrap justify-center md:justify-evenly gap-x-6 gap-y-8 pt-12 pb-16">
                {loading ? (
                    <p className="text-center text-gray-500">상품을 불러오는 중입니다...</p>
                ) : products.length === 0 ? (
                    <p className="text-center text-gray-500">해당 카테고리에 상품이 없습니다.</p>
                ) : (
                    products.filter(p => p.active).map((p, index) =>
                            <ProductCard key={index} product={p} params={pageInfo}/>
                    )
                )}
            </div>

            {/* 페이징  */}
            <ShopPagination pageInfo={pageInfo} onPageChange={(page) => fetchProducts(activeCat, page)}/>
        </div>
    );
};

export default Shop;