// 단일 게시글 조회
import { Link } from "react-router-dom";
import { FaCircleUser, FaCommentDots } from "react-icons/fa6";
import { IoHeart } from "react-icons/io5";
import dayjs from "dayjs";

export default function PostItem({ post, postImages, categoryMap }) {
    return (
        <div className="flex flex-col md:flex-row justify-between items-start gap-4 border-b border-gray-300 pb-4">
            {/* 게시글 내용 */}
            <div className="flex-1 flex flex-col justify-between gap-2">
                <div className="flex flex-wrap md:flex-row md:items-center gap-2">
                    <Link to={`/community/board/${post.id}`} className="hover:text-indigo-400">
                        <div className="font-bold text-2xl">
                            {post.title.length > 8 ? post.title.slice(0, 8) + "..." : post.title}
                        </div>
                    </Link>
                    <div className="flex flex-wrap md:flex-nowrap items-center gap-2">
                        <div className="inline-block bg-indigo-500 text-gray-100 rounded px-1 py-0.5 text-xs flex-shrink-0">
                            {categoryMap[post.petTypesId]}
                        </div>
                    </div>
                </div>
                <div className="mt-2 text-sm md:text-base">
                    {post.content.length > 14 ? post.content.slice(0, 14) + "..." : post.content}
                </div>
                <div className="flex flex-wrap justify-start items-center text-gray-500 gap-4 text-sm mt-2">
                    <div className="flex gap-2 items-center">
                        <FaCircleUser className="text-gray-400 text-xl" /> {post.authorNickname}
                    </div>
                    <div className="flex items-center gap-2">
                        <IoHeart className="text-red-400 text-xl" /> {post.likeCount}
                    </div>
                    <div className="flex items-center gap-2">
                        <FaCommentDots className="text-gray-400 text-xl" /> {post.commentCount}
                    </div>
                    <div className="items-center">{dayjs(post.createdAt).format("YYYY.MM.DD HH:mm")}</div>
                </div>
            </div>

            {/* 이미지 */}
            <div className="w-full md:w-40 max-w-[160px] aspect-square flex-shrink-0 flex items-center justify-center bg-indigo-500 text-white rounded-3xl overflow-hidden">
                {postImages[post.id] ? (
                    <img src={postImages[post.id]} alt="게시글 이미지" className="w-full h-full object-cover" />
                ) : (
                    <span className="text-white">이미지 없음</span>
                )}
            </div>
        </div>
    );
}
