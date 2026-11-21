import dayjs from "dayjs";
import {FaCircleUser} from "react-icons/fa6";

function Comment({
                     authorId,
                     authorNickname,
                     content,
                     createdAt,
                     isEditing,
                     editContent,
                     onEditChange,
                     onEditSave,
                     onEditCancel,
                     onEditStart,
                     onDeleteClick,
                     user
                 }) {

    return (
        <div className="border-b py-2 text-gray-700">
            <div className="flex items-center gap-2"><FaCircleUser/>{authorNickname}</div>
            <div className="pt-2">
                {isEditing
                    ? <textarea aria-label="수정할 댓글" value={editContent} onChange={(e) => onEditChange(e.target.value)}
                                className="w-full border border-gray-300 p-2 rounded-md text-sm" rows="3"/>
                    : content
                }
            </div>
            <div className="flex justify-between pt-2 text-gray-500 text-sm">
                <div>{dayjs(createdAt).format("YYYY.MM.DD HH:mm")}</div>
                <div className="flex gap-2">
                    {user?.id === authorId && (
                        isEditing ? (
                            <>
                                <button onClick={onEditSave}
                                        className="bg-[var(--pg-primary)] px-2 py-1 text-white text-sm rounded-md hover:bg-[var(--pg-primary)]">저장
                                </button>
                                <button onClick={onEditCancel}
                                        className="bg-gray-400 px-2 py-1 text-white text-sm rounded-md hover:bg-gray-500">취소
                                </button>
                            </>
                        ) : (
                            <>
                                <button onClick={onEditStart}
                                        className="bg-[var(--pg-soft)] px-2 py-1 text-gray-500 text-sm rounded-md hover:bg-[var(--pg-primary)] hover:text-gray-900">수정
                                </button>
                                <button onClick={onDeleteClick}
                                        className="bg-red-200 px-2 py-1 text-gray-500 text-sm rounded-md hover:bg-red-400 hover:text-gray-900">삭제
                                </button>
                            </>
                        )
                    )}
                </div>
            </div>
        </div>
    );
}

export default Comment;
