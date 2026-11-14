import {ImageSlider} from "../../components/home/ImageSlider.jsx";
import {Link} from "react-router-dom";
import {FaComments} from "react-icons/fa";
import PopularPosts from "../../components/community/PopularPosts.jsx";
import {CATEGORY_MAP} from "../../data/CommunityData.jsx";
import {useEffect, useState} from "react";
import {getPopularList} from "../../api/communityApi/boardApi.jsx";
import {useBestItems} from "../../hooks/useBestItems.js";
import {ShoppingBag} from "lucide-react";
import ProductCard from "../../components/shop/ProductCard.jsx";

export default function Home() {
    const [popularPosts, setPopularPosts] = useState([]);
    const [popularStatus, setPopularStatus] = useState('loading');

    useEffect(() => {
        let active = true;
        getPopularList().then((res) => {
            if (!res.success || !Array.isArray(res.data)) throw new Error('Invalid popular response');
            if (active) { setPopularPosts(res.data); setPopularStatus('ready'); }
        }).catch(() => { if (active) setPopularStatus('error'); });
        return () => { active = false; };
    },[])

    {/* 베스트 상품 부분 */}
    const {items: bestItems, status: bestStatus} = useBestItems();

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
                    loading={popularStatus === 'loading'}
                    error={popularStatus === 'error'}
                />
                </div>


                {/* BEST ITEM */}
                <h1 className="text-center pt-12 text-2xl font-extrabold flex items-center justify-start gap-2">
                    <ShoppingBag/>
                    BEST ITEM
                </h1>

                <div className="flex flex-wrap justify-between gap-6 mt-8">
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
            </div>
        </div>
    );
}
