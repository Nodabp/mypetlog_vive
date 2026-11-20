export default function CommentPagination({
                                              commentPage,
                                              prevBlock,
                                              currentBlock,
                                              movePage,
                                              pageNumbers,
                                              nextBlock,
                                              totalBlocks
                                          }) {
    return (
        <>

            <button
                onClick={prevBlock}
                disabled={currentBlock === 0}
                className="px-2 py-1 sm:px-3 sm:py-1 border rounded disabled:opacity-50 cursor-pointer text-xs sm:text-sm"
            >
                Prev
            </button>
            {pageNumbers.map(p => (
                <button
                    key={p}
                    onClick={() => movePage(p)}
                    className={`px-2 py-1 sm:px-3 sm:py-1 border rounded cursor-pointer text-xs sm:text-sm ${p === commentPage ? "bg-[var(--pg-primary)] text-white" : "bg-white text-gray-700"}`}
                >
                    {p + 1}
                </button>
            ))}
            <button
                onClick={nextBlock}
                disabled={currentBlock >= totalBlocks - 1}
                className="px-2 py-1 sm:px-3 sm:py-1 border rounded cursor-pointer disabled:opacity-50 text-xs sm:text-sm"
            >
                Next
            </button>
        </>
    )
}