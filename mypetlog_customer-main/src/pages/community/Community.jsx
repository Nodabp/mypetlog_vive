import { Link, useSearchParams } from "react-router-dom";
import { FaComments } from "react-icons/fa";
import { useState, useEffect } from "react";
import { useUser } from "../../hooks/useUser.jsx";
import { useLoading } from "../../hooks/useLoading.jsx";
import { getListByPetTypeId, getPopularList, getBoardImage } from "../../api/communityApi/boardApi.jsx";
import { toThumbnailUrl } from "../../util/fileUtil.js";

import { CATEGORIES, CATEGORY_MAP } from "../../data/CommunityData.jsx";
import PageComponent from "../../components/community/PageComponent.jsx";
import PopularPosts from "../../components/community/PopularPosts.jsx";
import SearchBar from "../../components/community/SearchBar.jsx";
import CategorySelector from "../../components/community/CategorySelector.jsx";
import PostList from "../../components/community/PostList.jsx";
import {useUserStore} from "../../hooks/store/useUserStore.js";

export default function Community() {
    const [posts, setPosts] = useState([]);
    const [postImages, setPostImages] = useState({});
    const [popularPosts, setPopularPosts] = useState([]);
    const [serverData, setServerData] = useState(null);
    const [selectedCategory, setSelectedCategory] = useState(null);
    const [windowWidth, setWindowWidth] = useState(window.innerWidth);

    const { loading, setLoading, Spinner } = useLoading(true);
    const user = useUserStore((state) => state.user);
    const [searchParams, setSearchParams] = useSearchParams();
    const [keyword, setKeyword] = useState(searchParams.get("keyword") || "");
    const [debouncedKeyword, setDebouncedKeyword] = useState(keyword);

    const pageParam = {
        page: parseInt(searchParams.get("page") || "1"),
        size: parseInt(searchParams.get("size") || "10"),
        sortBy: searchParams.get("sortBy") || "id",
        asc: searchParams.get("asc") === "true",
    };

    const movePage = (newPage) =>
        setSearchParams({
            page: newPage,
            size: pageParam.size,
            sortBy: pageParam.sortBy,
            asc: pageParam.asc,
            keyword: debouncedKeyword,
            category: selectedCategory || "",
        });

    // 브라우저 리사이즈 감지
    useEffect(() => {
        const handleResize = () => setWindowWidth(window.innerWidth);
        window.addEventListener("resize", handleResize);
        return () => window.removeEventListener("resize", handleResize);
    }, []);

    // 검색어 & 카테고리 URL 반영
    useEffect(() => {
        setSearchParams({
            page: 1,
            size: pageParam.size,
            sortBy: pageParam.sortBy,
            asc: pageParam.asc,
            keyword: debouncedKeyword,
            category: selectedCategory || "",
        });
    }, [debouncedKeyword, selectedCategory]);

    // 글 목록 + 인기글 fetch
    useEffect(() => {
        setLoading(true);

        const { page, size, sortBy, asc } = pageParam;

        Promise.all([
            getListByPetTypeId(selectedCategory, 1, { page, size, sortBy, asc, keyword: debouncedKeyword }),
            getPopularList(),
        ])
            .then(([listRes, popularRes]) => {
                setPosts(listRes.data.content);
                setPopularPosts(popularRes.data);

                const pageBlockSize = windowWidth < 640 ? 5 : 10;
                const currentPage = listRes.data.page + 1;
                const startPage = Math.floor((currentPage - 1) / pageBlockSize) * pageBlockSize + 1;
                const endPage = Math.min(startPage + pageBlockSize - 1, listRes.data.totalPages);

                setServerData({
                    hasPrev: startPage > 1,
                    hasNext: endPage < listRes.data.totalPages,
                    current: currentPage,
                    pageNumList: Array.from({ length: endPage - startPage + 1 }, (_, i) => startPage + i),
                });
            })
            .catch(console.error)
            .finally(() => setLoading(false));
    }, [selectedCategory, debouncedKeyword, windowWidth, searchParams.get("page")]);

    // 게시글 이미지 fetch
    useEffect(() => {
        if (!posts.length) return;

        const fetchImages = async () => {
            try {
                const imagesMap = {};
                await Promise.all(
                    posts.map(async (post) => {
                        const res = await getBoardImage(post.id);
                        if (res?.length) imagesMap[post.id] = toThumbnailUrl(res[0].publicUrl);
                    })
                );
                setPostImages(imagesMap);
            } catch (err) {
                console.error("게시글 이미지 로딩 실패", err);
            }
        };

        fetchImages();
    }, [posts]);

    return (
        <div className="container mx-auto px-4 sm:px-6 lg:px-20 mb-10 pt-4">
            {loading ? (
                <Spinner />
            ) : (
                <>
                    {/* 헤더 */}
                    <h1 className="font-extrabold text-2xl flex items-center gap-2">
                        <Link to="/community" className="flex items-center gap-2 hover:text-gray-600">
                            <FaComments />커뮤니티
                        </Link>
                    </h1>
                    <p className="font-medium h-10">“함께 나누는 반려의 이야기”</p>

                    {/* 인기글 */}
                    <PopularPosts popularPosts={popularPosts} categoryMap={CATEGORY_MAP} />

                    {/* 검색 */}
                    <div className="mb-4 mt-8">
                        <SearchBar keyword={keyword} setKeyword={setKeyword} setDebouncedKeyword={setDebouncedKeyword} />
                    </div>

                    {/* 카테고리 */}
                    <div className="p-4 text-center">
                        <div className="pb-4 text-xl font-bold">카테고리</div>
                        <div className="flex justify-center flex-wrap gap-6">
                            <CategorySelector
                                categories={CATEGORIES}
                                selectedCategory={selectedCategory}
                                setSelectedCategory={setSelectedCategory}
                            />
                        </div>
                    </div>

                    {/* 글쓰기 버튼 */}
                    {user?.id && (
                        <div className="pb-4 text-end">
                            <Link to="/community/addpage">
                                <button className="bg-indigo-500 hover:bg-indigo-600 text-white font-semibold px-2 py-1 rounded-lg transition-colors duration-200">
                                    글쓰기
                                </button>
                            </Link>
                        </div>
                    )}

                    <hr className="border border-gray-300" />

                    {/* 게시글 리스트 */}
                    {loading ? (
                        <div className="text-center text-gray-500 py-6">
                            게시글 데이터를 불러오는 중입니다...
                        </div>
                    ) : (
                        <PostList posts={posts} postImages={postImages} categoryMap={CATEGORY_MAP} />
                    )}

                    {/* 페이징 */}
                    {serverData && <PageComponent serverData={serverData} movePage={movePage} />}
                </>
            )}
        </div>
    );
}
