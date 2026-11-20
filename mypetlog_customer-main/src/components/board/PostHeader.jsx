import { FaCircleUser } from "react-icons/fa6";
import { IoHeart } from "react-icons/io5";
import { PiEyesFill } from "react-icons/pi";
import dayjs from "dayjs";

export default function PostHeader({ post, likeCount, loadingLike, LikesSpinner }) {
    return (
        <>
            <div className="py-2 mb-2">
                <span className="px-2 py-1 bg-[var(--pg-primary)] text-white rounded text-xm">
                    {post.petTypesId && post.categoryMap?.[post.petTypesId]}
                </span>
            </div>
            <h1 className="text-3xl pb-8">{post.title}</h1>

            <div className="flex flex-col sm:flex-row sm:justify-between sm:items-center gap-2 pb-4 text-gray-500 text-sm">
                <div className="flex gap-4 items-center">
                    <div className="flex gap-2 items-center">
                        <FaCircleUser className="text-[var(--pg-sub)] text-xl" />
                        {post.authorNickname}
                    </div>
                    <div>{post.createdAt && dayjs(post.createdAt).format("YYYY.MM.DD HH:mm")}</div>
                </div>
                <div className="flex gap-4 items-center">
                    {loadingLike ? (
                        <LikesSpinner />
                    ) : (
                        <>
                            <div className="flex items-center">
                                <IoHeart className="text-red-400 text-xl mr-1" />
                                {likeCount}
                            </div>
                            <div className="flex items-center">
                                <PiEyesFill className="text-gray-500 text-xl mr-1" />
                                {post.viewCount}
                            </div>
                        </>
                    )}
                </div>
            </div>
        </>
    );
}
