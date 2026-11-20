export default function PageComponent({ serverData, movePage }) {
    if (!serverData) return null; // 데이터 없으면 렌더링 안함

    return (
        <div className="m-4 sm:m-6 flex flex-wrap justify-center gap-1 sm:gap-2">
            {/* 이전 버튼 */}
            {serverData.hasPrev && (
                <button type="button"
                    className="px-2 py-1 sm:px-3 sm:py-2 border rounded disabled:opacity-50 cursor-pointer hover:bg-gray-200 text-sm sm:text-base"
                    onClick={() => movePage(serverData.current - 1)}
                >
                    Prev
                </button>
            )}

            {/* 페이지 번호 */}
            {serverData.pageNumList.map((pageNum) => (
                <button type="button"
                    key={pageNum}
                    aria-label={`${pageNum} 페이지`}
                    aria-current={serverData.current === pageNum ? "page" : undefined}
                    className={`px-2 py-1 sm:px-3 sm:py-2 border rounded cursor-pointer text-sm sm:text-base
                    ${serverData.current === pageNum ? "bg-[var(--pg-primary)] text-white" : "bg-white text-gray-700"}
                    hover:bg-[var(--pg-soft)]`}
                    onClick={() => movePage(pageNum)}
                >
                    {pageNum}
                </button>
            ))}

            {/* 다음 버튼 */}
            {serverData.hasNext && (
                <button type="button"
                    className="px-2 py-1 sm:px-3 sm:py-2 border rounded disabled:opacity-50 cursor-pointer hover:bg-gray-200 text-sm sm:text-base"
                    onClick={() => movePage(serverData.current + 1)}
                >
                    Next
                </button>
            )}
        </div>
    );
}