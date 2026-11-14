import {useEffect, useState} from "react";
import {useSearchParams} from "react-router-dom";
import {CircleStar} from "lucide-react";
import {FaSearch} from "react-icons/fa";
import {getProductsByParents} from "../../api/shopApi/shopProductApi.js";
import categoryUI from "../../data/shopData.jsx";
import CategorySelector from "../../components/shop/CategorySelector.jsx";
import ProductCard from "../../components/shop/ProductCard.jsx";
import ShopPagination from "../../components/shop/ShopPagination.jsx";
import {useBestItems} from "../../hooks/useBestItems.js";

const Shop = () => {
    const [searchParams, setSearchParams] = useSearchParams();
    const activeCat = categoryUI.some(cat => cat.label === searchParams.get('category'))
        ? searchParams.get('category') : '전체';
    const [products, setProducts] = useState([]);
    const [pageInfo, setPageInfo] = useState({
        page: 0,
        size: 9,
        totalPages: 1,
        hasPrev: false,
        hasNext: false,
        keyword: "",
        minAmount: 0,
        maxAmount: 1000000,
    });
    const [loading, setLoading] = useState(false);
    const [loadError, setLoadError] = useState(false);
    const [keyword, setKeyword] = useState(() => searchParams.get('keyword') ?? '');

    useEffect(() => {
        let active = true;
        const readNumber = (key, fallback, minimum) => {
            const value = Number(searchParams.get(key) ?? fallback);
            return Number.isSafeInteger(value) && value >= minimum ? value : fallback;
        };
        const page = readNumber('page', 1, 1);
        const minAmount = readNumber('minAmount', 0, 0);
        const maxAmount = readNumber('maxAmount', 1000000, minAmount);
        const queryKeyword = searchParams.get('keyword') ?? '';
        setKeyword(queryKeyword);
        setLoading(true);
        setLoadError(false);
        const selected = categoryUI.find(cat => cat.label === activeCat);
        const parentId = selected?.id ?? null;
        getProductsByParents(parentId, {
                page,
                size: 9,
                sortBy: "createdAt",
                asc: false,
                keyword: queryKeyword,
                minAmount,
                maxAmount,
            }).then(res => {
            if (!res.success || !Array.isArray(res.data?.content)) throw new Error('Invalid product response');
            if (!active) return;
            setProducts(res.data.content);
            setPageInfo((prev) => ({
                ...prev,
                page: res.data.page,
                size: res.data.size,
                totalPages: res.data.totalPages,
                hasPrev: res.data.hasPrev,
                hasNext: res.data.hasNext,
            }));
        }).catch(() => {
            if (!active) return;
            setLoadError(true);
            setProducts([]);
        }).finally(() => { if (active) setLoading(false); });
        return () => { active = false; };
    }, [searchParams, activeCat]);

    const fetchProducts = (label = activeCat, page = 1, queryKeyword = keyword) => {
        const next = new URLSearchParams(searchParams);
        next.set('category', label);
        next.set('page', String(page));
        next.set('keyword', queryKeyword);
        setSearchParams(next);
    };


    {/* 베스트 상품 부분 */}
    const {items: bestItems, status: bestStatus} = useBestItems();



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
                {bestStatus === 'loading' ? (
                    <p role="status" className="text-gray-500">추천 상품을 불러오는 중입니다...</p>
                ) : bestStatus === 'error' ? (
                    <p role="alert" className="text-gray-500">추천 상품을 불러오지 못했습니다. 잠시 후 다시 시도해 주세요.</p>
                ) : bestItems.length === 0 ? (
                    <p className="text-gray-500">아직 추천 상품이 없습니다.</p>
                ) : (
                    bestItems.map((p, index) => (
                        <ProductCard key={p.id ?? index} product={p} params={pageInfo} />
                    ))
                )}
            </div>


            {/* 검색 */}
            <form onSubmit={event => { event.preventDefault(); fetchProducts(activeCat, 1); }} className="flex w-full mb-4 relative mt-8">
                <input
                    type="text"
                    placeholder="검색어를 입력하세요"
                    value={keyword}
                    onChange={(e) => setKeyword(e.target.value)}
                    className="flex-1 py-2 pl-4 pr-4 border border-gray-300 rounded-l-lg focus:outline-none focus:ring-2 focus:ring-blue-500 focus:border-blue-500"
                />
                <button
                    type="submit"
                    aria-label="상품 검색"
                    className="bg-indigo-500 hover:bg-indigo-600 text-white px-4 rounded-r-lg flex items-center justify-center"
                >
                    <FaSearch />
                </button>
            </form>


            {/* 카테고리 */}
            <div className="p-4 pb-10">
                <h1 className="font-extrabold text-2xl mb-12 text-center">카테고리</h1>
                <CategorySelector categories={categoryUI} activeCat={activeCat} onSelect={label => fetchProducts(label, 1)}/>
            </div>

            <hr className="border border-gray-300"/>

            {/* 상품 목록 */}
            <div className="flex flex-wrap justify-center md:justify-evenly gap-x-6 gap-y-8 pt-12 pb-16">
                {loading ? (
                    <p className="text-center text-gray-500">상품을 불러오는 중입니다...</p>
                ) : loadError ? (
                    <p role="alert" className="text-center text-gray-500">상품을 불러오지 못했습니다. 잠시 후 다시 시도해 주세요.</p>
                ) : products.filter(p => p.active).length === 0 ? (
                    <p className="text-center text-gray-500">해당 카테고리에 상품이 없습니다.</p>
                ) : (
                    products.filter(p => p.active).map((p, index) =>
                            <ProductCard key={index} product={p} params={pageInfo}/>
                    )
                )}
            </div>

            {/* 페이징  */}
            {!loadError && !loading && <ShopPagination pageInfo={pageInfo} onPageChange={page => fetchProducts(activeCat, page, searchParams.get('keyword') ?? '')}/>}
        </div>
    );
};

export default Shop;
