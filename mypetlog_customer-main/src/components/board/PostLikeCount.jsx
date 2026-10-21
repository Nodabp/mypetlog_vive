import {IoHeart} from "react-icons/io5";

export default function PostLikeCount({likeCount, isLike, toggleLike}) {
    return (
        <div className="flex flex-col items-center mt-10">
            <button onClick={toggleLike}
                    className="flex items-center gap-2 px-4 py-4 rounded-xl bg-gray-100 hover:bg-gray-200 transition">
                <IoHeart className={`text-lg ${isLike ? "text-red-500" : "text-gray-400"}`}/><span
                className="text-gray-700 font-medium">{likeCount}</span>
            </button>
        </div>
    )
}
