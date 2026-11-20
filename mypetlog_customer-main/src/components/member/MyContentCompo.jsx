export function MyContentCompo({ contents , name , icon , total }) {
    const isFew = contents.length < 5;

    return (
        <div
            className={`flex flex-col items-start ${
                isFew ? "justify-start" : "justify-between"
            } gap-2 border border-[var(--pg-line)] p-4 rounded-xl w-full md:w-1/3 shadow-none min-h-[200px]`}
        >
            {/* 헤더 */}
            <div className="flex justify-between items-center w-full">
                <div className="flex items-center gap-2">
                    {icon}
                    <span className="font-semibold text-lg text-[var(--pg-primary)]">{name}</span>
                </div>
                <span className="text-md font-semibold text-gray-500">총 {total}개</span>
            </div>

            <hr className="w-full border-dashed border-[var(--pg-line)]" />

            {/* 콘텐츠 */}
            {contents.length === 0 ? (
                <p className="text-[var(--pg-sub)] text-sm mt-2">작성한 글이 없습니다.</p>
            ) : (
                <ul className="list-none pl-0 w-full">
                    {contents.map((post) => (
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