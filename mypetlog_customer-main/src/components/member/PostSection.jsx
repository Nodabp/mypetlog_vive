import { FaPen } from "react-icons/fa";

export function PostSection({ posts }) {
    const isFewPosts = posts.length < 5;

    return (
        <div
            className={`flex flex-col items-start ${
                isFewPosts ? "justify-start" : "justify-between"
            } gap-2 border border-[var(--pg-line)] p-4 rounded-xl w-full md:w-1/3 shadow-none min-h-[200px]`}
        >
            {/* 헤더 */}
            <div className="flex justify-between items-center w-full">
                <div className="flex items-center gap-2">
                    <FaPen className="text-2xl text-[var(--pg-primary)]" />
                    <span className="font-semibold text-lg text-[var(--pg-primary)]">내가 작성한 글</span>
                </div>
                <span className="text-md font-semibold text-gray-500">총 {posts.length}개</span>
            </div>

            <hr className="w-full border-dashed border-[var(--pg-line)]" />

            {/* 콘텐츠 */}
            {posts.length === 0 ? (
                <p className="text-[var(--pg-sub)] text-sm mt-2">작성한 글이 없습니다.</p>
            ) : (
                <ul className="list-none pl-0 w-full">
                    {posts.map((post) => (
                        <li
                            key={post.id}
                            className="px-2 py-2 border-b border-[var(--pg-line)] last:border-b-0 hover:bg-[var(--pg-soft)] transition-colors"
                        >
                            <a
                                href={`${window.location.origin}/${post.link}`}
                                className="text-gray-700 hover:text-[var(--pg-primary)] block w-full truncate"
                            >
                                {post.title}
                            </a>
                        </li>
                    ))}
                </ul>
            )}
        </div>
    );
}