export function MyContentCompo({ contents , name , icon , total }) {
    const isFew = contents.length < 5;

    return (
        <div
            className={`flex flex-col items-start ${
                isFew ? "justify-start" : "justify-between"
            } gap-2 border border-indigo-100 p-4 rounded-xl w-full md:w-1/3 shadow-md min-h-[200px]`}
        >
            {/* 헤더 */}
            <div className="flex justify-between items-center w-full">
                <div className="flex items-center gap-2">
                    {icon}
                    <span className="font-semibold text-lg text-indigo-500">{name}</span>
                </div>
                <span className="text-md font-semibold text-gray-500">총 {total}개</span>
            </div>

            <hr className="w-full border-dashed border-indigo-200" />

            {/* 콘텐츠 */}
            {contents.length === 0 ? (
                <p className="text-gray-400 text-sm mt-2">작성한 글이 없습니다.</p>
            ) : (
                <ul className="list-none pl-0 w-full">
                    {contents.map((post) => (
                        <li
                            key={post.id}
                            className="px-2 py-2 border-b border-indigo-100 last:border-b-0 hover:bg-indigo-50 transition-colors"
                        >
                            <a
                                href={`${window.location.origin}/${post.link}`}
                                className="text-gray-700 hover:text-indigo-600 block w-full truncate"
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