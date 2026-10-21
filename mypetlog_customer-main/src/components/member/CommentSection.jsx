import { FaComments } from "react-icons/fa";

export function CommentSection({ comments }) {
    return (
        <div className="flex flex-col items-start justify-between gap-2 border border-indigo-100 p-4 rounded-xl w-full md:w-1/3 mt-4 md:mt-0 shadow-md">
            <div className="flex justify-between items-center w-full">
                <div className="flex items-center gap-2">
                    <FaComments className="text-2xl text-indigo-500" />
                    <span className="font-semibold text-lg text-indigo-500">내가 작성한 댓글</span>
                </div>
                <span className="text-md font-semibold text-gray-500">총 {comments.length}개</span>
            </div>

            <hr className="w-full border-dashed border-indigo-200" />

            <ul className="list-none pl-0 w-full">
                {comments.map((comment) => (
                    <li
                        key={comment.id}
                        className="px-2 py-2 border-b border-indigo-100 last:border-b-0 hover:bg-indigo-50 transition-colors"
                    >
                        <a
                            href={comment.link}
                            className="text-gray-700 hover:text-indigo-600 block w-full truncate"
                        >
                            {comment.text}
                        </a>
                    </li>
                ))}
            </ul>
        </div>
    );
}
