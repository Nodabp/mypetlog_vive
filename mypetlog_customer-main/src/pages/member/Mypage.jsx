import {FaComments, FaGoogle, FaStar} from "react-icons/fa";
import {SiKakaotalk} from "react-icons/si";
import {UserSection} from "../../components/member/UserSection.jsx";
import {PetSection} from "../../components/member/PetSection.jsx";
import {PostSection} from "../../components/member/PostSection.jsx";
import {useEffect, useState} from "react";
import {getMyBoard, getMyComment} from "../../api/myPageApi/MyContentApi.jsx";
import {MyContentCompo} from "../../components/member/MyContentCompo.jsx";
import {getUserReviews} from "../../api/shopApi/shopReviewApi.js";
import {useUserStore} from "../../hooks/store/useUserStore.js";
import {Link, Navigate} from 'react-router-dom';

export default function MyPage() {

    const [posts, setPosts] = useState([]);
    const [comments, setComments] = useState([]);
    const [reviews, setReviews] = useState([]);
    const [activityError, setActivityError] = useState(false);

    const user = useUserStore((state) => state.user);

    useEffect(() => {
        if (!user?.id) return;
        /* 보드 불러오기 */
        /* todo : 두가지 다 유효한 불러오기임 */
        getMyBoard(
            {
                page: 1,
                size: 5,
                sortBy: "createdAt",
                asc: false,
                categoryId: 1,
            }).then((res) => {
            setPosts(
                res.data.content.map(post => (
                    {
                        id: post.id,
                        title: post.title,
                        link: `community/board/${post.id}`,
                        total: res.data.totalElements,
                    }))
            );
        }).catch(() => setActivityError(true));
        /* 코멘트 불러오기 */
        getMyComment(1, 5, "createdAt", false, null).then((res) => {
            setComments(res.data.content.map(comment => (
                {
                    id: comment.id,
                    title: comment.content,
                    link: `community/board/${comment.boardId}`,
                    total: res.data.totalElements
                }))
            )
        }).catch(() => setActivityError(true));
    }, [user?.id]);
    useEffect(() => {
        /* 샵리뷰 불러오기*/

        if (!user?.id) return

        getUserReviews(user?.id, 1,5, "createdAt",false).then((res) => {
            setReviews(res.data.content.map(review => (
                {
                    id: review.reviewId,
                    title: review.content || "",
                    link: `shop/product/${review.orderItemId}`,
                    total: res.data.totalElements
                }))
            )
        }).catch(() => setActivityError(true));
    }, [user?.id]);



    if (!user) return <Navigate to="/login" replace/>;


    return (
        <div className="container mx-auto px-4 sm:px-6 lg:px-20 pt-4">
            <h1 className="text-2xl font-bold mb-6 hover: cursor-pointer">마이페이지</h1>
            <Link to="/mypage/orders" className="inline-block border rounded px-4 py-2 mb-6">주문 내역</Link>
            {activityError && <p role="alert">일부 활동 정보를 불러오지 못했습니다.</p>}

            {/* USER 섹션 */}
            <UserSection/>

            {/* PET 섹션 */}
            <PetSection/>

            {/* 내가 작성한 글, 댓글, 리뷰 섹션 */}
            <div className="flex-col mb-6">
                <div className="flex items-center gap-1 text-2xl font-bold text-gray-700 mb-4 pl-2">
                    <span>내 활동</span>
                </div>

                <div>
                    <div className="flex flex-col md:flex-row gap-4">

                        {/* 내가 작성한 글 */}
                        <PostSection posts={posts}/>

                        <MyContentCompo
                            icon={<FaComments className="text-2xl text-indigo-500"/>}
                            contents={comments}
                            name={"내가 작성한 댓글"}
                            total={Number(comments[0]?.total ?? 0)}
                        />

                        <MyContentCompo
                            icon={<FaStar className="text-2xl text-indigo-500"/>}
                            contents={reviews}
                            name={"내가 작성한 리뷰"}
                            total={Number(reviews[0]?.total ?? 0)}
                        />

                    </div>
                </div>


            </div>


            {/* 소셜 계정 연동 섹션 */}
            {/*<div className="flex-col mb-6">*/}
            {/*    <div className="flex items-center gap-1 text-2xl font-bold text-gray-700 mb-4 pl-2">*/}
            {/*        <span>소셜 계정 연동</span>*/}
            {/*    </div>*/}

            {/*    <div className="flex flex-col md:flex-row gap-4">*/}
            {/*        <button*/}
            {/*            className="flex items-center justify-center gap-2 border-2 border-gray-300 rounded-md px-4 py-2 hover:bg-gray-100 cursor-pointer w-full md:w-auto">*/}
            {/*            <FaGoogle className="text-red-500"/>*/}
            {/*            <span className="text-sm font-semibold">구글 계정 연동</span>*/}
            {/*        </button>*/}

            {/*        /!* 카카오 연동 버튼 *!/*/}
            {/*        <button*/}
            {/*            className="flex items-center justify-center gap-2 border-2 border-gray-300 rounded-md px-4 py-2 hover:bg-gray-100 cursor-pointer w-full md:w-auto">*/}
            {/*            <SiKakaotalk className="text-yellow-400"/>*/}
            {/*            <span className="text-sm font-semibold">카카오 계정 연동</span>*/}
            {/*        </button>*/}
            {/*    </div>*/}
            {/*</div>*/}
        </div>
    );
}
