import {FaComments, FaStar} from "react-icons/fa";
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

function MyPageContent() {

    const [posts, setPosts] = useState([]);
    const [comments, setComments] = useState([]);
    const [reviews, setReviews] = useState([]);
    const [activityError, setActivityError] = useState(false);
    const [activityLoading, setActivityLoading] = useState(true);
    const [revision, setRevision] = useState(0);

    const user = useUserStore((state) => state.user);

    useEffect(() => {
        if (!user?.id) return;
        let active = true;
        setActivityLoading(true); setActivityError(false);
        const page = {page:1,size:5,sortBy:'createdAt',asc:false,categoryId:1};
        Promise.allSettled([getMyBoard(page), getMyComment(1,5,'createdAt',false,null), getUserReviews(user.id,1,5,'createdAt',false)])
            .then(results => {
                if (!active) return;
                let failed = false;
                const read = (result, map) => {
                    if (result.status !== 'fulfilled' || !Array.isArray(result.value?.data?.content)) {failed = true; return [];}
                    return result.value.data.content.map(item => ({...map(item),total:result.value.data.totalElements}));
                };
                setPosts(read(results[0], post => ({id:post.id,title:post.title,link:'community/board/'+post.id})));
                setComments(read(results[1], comment => ({id:comment.id,title:comment.content,link:'community/board/'+comment.boardId})));
                setReviews(read(results[2], review => ({id:review.reviewId,title:review.content || '작성한 리뷰',link:'mypage/orders'})));
                setActivityError(failed); setActivityLoading(false);
            });
        return () => {active = false;};
    }, [user?.id,revision]);

    if (!user) return <Navigate to="/login" replace/>;


    return (
        <div className="pg-page">
            <h1 className="text-2xl font-bold mb-6 hover: cursor-pointer">내 정보</h1>
            <div className="flex flex-wrap gap-2 mb-6"><Link to="/mypage/orders" className="pg-button">주문 내역</Link><Link to="/market/chats" className="pg-button">동네마켓 채팅</Link></div>
            {activityLoading && <p role="status">활동을 불러오고 있어요.</p>}{activityError && <p role="alert">일부 활동 정보를 불러오지 못했어요. <button onClick={() => setRevision(value => value + 1)}>다시 조회</button></p>}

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
                            icon={<FaComments className="text-2xl text-[var(--pg-primary)]"/>}
                            contents={comments}
                            name={"내가 작성한 댓글"}
                            total={Number(comments[0]?.total ?? 0)}
                        />

                        <MyContentCompo
                            icon={<FaStar className="text-2xl text-[var(--pg-primary)]"/>}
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

export default function MyPage(){const id=useUserStore(state=>state.user?.id);return <MyPageContent key={id ?? "guest"}/>;}
