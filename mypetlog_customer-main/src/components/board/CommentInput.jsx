export default function CommentInput({ newComment, setNewComment, handleAddComment }) {
    return (
        <>
            <div className="pt-4">
                                <textarea className="w-full border border-gray-300 p-1 rounded"
                                          placeholder="댓글을 작성해주세요." value={newComment}
                                          onChange={(e) => setNewComment(e.target.value)}/>
                <div className="flex justify-end mt-2">
                    <button onClick={handleAddComment}
                            className="bg-[var(--pg-primary)] rounded-md p-1 text-sm border text-white hover:bg-[var(--pg-primary)]">댓글
                        등록
                    </button>
                </div>
            </div>
        </>
    )
}