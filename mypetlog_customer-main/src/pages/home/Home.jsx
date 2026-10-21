import {ImageSlider} from "../../components/home/ImageSlider.jsx";
import {Link} from "react-router-dom";
import {FaComments} from "react-icons/fa";
import PopularPosts from "../../components/community/PopularPosts.jsx";
import {CATEGORY_MAP} from "../../data/CommunityData.jsx";
import {useEffect, useState} from "react";
import {getPopularList} from "../../api/communityApi/boardApi.jsx";
import {getProductsByParents} from "../../api/shopApi/shopProductApi.js";
import {CircleStar} from "lucide-react";
import {ShoppingBag} from "lucide-react";
import ProductCard from "../../components/shop/ProductCard.jsx";

export default function Home() {
    const [popularPosts, setPopularPosts] = useState([]);

    useEffect(() => {
        getPopularList().then((res) => {
            setPopularPosts(res.data);
        })
    },[])

    {/* 베스트 상품 부분 */}
    const [bestItems, setBestItems] = useState([]);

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

        <div className="flex justify-center min-h-screen bg-white">
            <div data-aos="fade-up" className="container mx-auto px-4 sm:px-6 lg:px-20 mb-10 pt-4">
                <ImageSlider />
                <h1 data-aos="fade-up" data-aos-delay="300" className="text-3xl font-bold text-gray-800 text-center items-center pt-4">
                    당신을 반려동물을 위한 선택<br/>MYPETLOG!
                </h1>

                {/* 인기글 홈로딩 */}
                <h1 data-aos="fade-up"  data-aos-delay="500" className="font-extrabold text-2xl flex items-center gap-2 mt-14">
                    <Link to="/community" className="flex items-center gap-2 hover:text-gray-600">
                        <FaComments />
                        커뮤니티
                    </Link>
                </h1>
                <div className="py-4"></div>

                {/* 인기글 */}
                <div data-aos="fade-up"  data-aos-delay="600" >
                <PopularPosts
                    popularPosts={popularPosts}
                    categoryMap={CATEGORY_MAP}
                />
                </div>


                {/* BEST ITEM */}
                <h1 className="text-center pt-12 text-2xl font-extrabold flex items-center justify-start gap-2">
                    <ShoppingBag/>
                    BEST ITEM
                </h1>

                <div className="flex flex-wrap justify-between gap-6 mt-8">
                    {bestItems.length === 0 ? (
                        <p className="text-gray-500">추천 상품을 불러오는 중입니다...</p>
                    ) : (
                        bestItems.map((p, index) => (
                            <ProductCard key={p.id ?? index} product={p} params={pageInfo} />
                        ))
                    )}
                </div>
            </div>
        </div>
    );
}