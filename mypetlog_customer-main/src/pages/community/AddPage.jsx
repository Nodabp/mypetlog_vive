import PhotoPicker from '../../components/common/PhotoPicker.jsx';
import { useRef, useState } from "react";
import { addBoard, modifyBoardById, replaceBoardImages } from "../../api/communityApi/boardApi.jsx";
import { useNavigate } from "react-router-dom";
import {useUser} from "../../hooks/useUser.jsx";
import {useUserStore} from "../../hooks/store/useUserStore.js";

// 🔹 공용 Alert/Confirm 모달 컴포넌트
function Modal({ isOpen, message, onClose, onConfirm, confirmMode = false }) {
    if (!isOpen) return null;

    return (
        <div className="fixed inset-0 bg-black/50 flex items-center justify-center z-50" onClick={onClose}>
            <div className="bg-white p-6 rounded-lg shadow-lg w-80" onClick={(e) => e.stopPropagation()}>
                <p className="text-gray-700 mb-4">{message}</p>
                <div className="flex justify-end gap-2">
                    {confirmMode ? (
                        <>
                            <button
                                onClick={onClose}
                                className="px-4 py-2 border rounded hover:bg-gray-100"
                            >
                                취소
                            </button>
                            <button
                                onClick={() => {
                                    onConfirm?.();
                                    onClose();
                                }}
                                className="px-4 py-2 bg-indigo-500 text-white rounded hover:bg-indigo-600"
                            >
                                확인
                            </button>
                        </>
                    ) : (
                        <button
                            onClick={onClose}
                            className="px-4 py-2 bg-indigo-500 text-white rounded hover:bg-indigo-600"
                        >
                            확인
                        </button>
                    )}
                </div>
            </div>
        </div>
    );
}

export default function AddPage() {
    const [category, setCategory] = useState(0);
    const [title, setTitle] = useState("");
    const [content, setContent] = useState("");
    const [files, setFiles] = useState([]);
    const [savedBoardId, setSavedBoardId] = useState(null);
    const [saving, setSaving] = useState(false);
    const savingRef = useRef(false);

    const [modalMessage, setModalMessage] = useState("");
    const [modalOpen, setModalOpen] = useState(false);
    const [confirmOpen, setConfirmOpen] = useState(false);
    const [onConfirmAction, setOnConfirmAction] = useState(null);

    const navigate = useNavigate();
    const maxFiles = 5;
    const user = useUserStore((state) => state.user);


    const petTypes = {
        1: "강아지",
        2: "고양이",
        3: "조류",
        4: "파충류",
        5: "어류",
        6: "기타"
    };


    // 🔹 모달 표시
    const showModal = (message) => {
        setModalMessage(message);
        setModalOpen(true);
    };

    // 🔹 Confirm 모달 표시
    const showConfirmModal = (message, onConfirm) => {
        setModalMessage(message);
        setOnConfirmAction(() => onConfirm);
        setConfirmOpen(true);
    };

    const handleSubmit = async (e) => {
        e.preventDefault();
        if (savingRef.current) return;

        if (category === 0) {
            return showModal("카테고리를 선택해주세요.");
        }

        // Confirm 모달 띄우기
        showConfirmModal("글을 등록하시겠습니까?", async () => {
            if (savingRef.current) return;
            savingRef.current = true; setSaving(true);
            const board = {
                categoryId: 1,
                title,
                content,
                authorId: user.id,
                authorNickname: user.nickname,
                petTypesId: category
            };

            try {
                const res = savedBoardId ? await modifyBoardById(savedBoardId, board) : await addBoard(board);
                const boardId = savedBoardId || res.data.id;
                if (!boardId) throw new Error('저장 결과를 확인할 수 없습니다.');
                setSavedBoardId(boardId);

                if (files.length > 0 && boardId) {
                    await replaceBoardImages(boardId, files);
                }

                showModal("글이 등록되었습니다!");
                setTimeout(() => navigate(`/community`), 500);

                setCategory(0);
                setTitle("");
                setContent("");
                setFiles([]);
            } catch (err) {
                console.error("글 등록 실패:", err);
                showModal("저장 중 오류가 발생했습니다. 사진 선택을 유지하고 다시 시도해 주세요. 이미 저장된 글은 중복 등록하지 않습니다.");
            } finally {
                savingRef.current = false; setSaving(false);
            }
        });
    };

    return (
        <div className="container mx-auto px-4 sm:px-6 lg:px-20 mb-10 pt-4">
            <h1 className="text-3xl font-bold mb-8">글 등록</h1>
            {savedBoardId && <p role="status" className="mb-5 rounded-lg bg-indigo-50 p-4 text-indigo-900">글은 저장되었습니다. 다시 등록하면 같은 글의 내용과 사진을 반영합니다.</p>}

            <form onSubmit={handleSubmit} encType="multipart/form-data">
                {/* 작성자 */}
                <div>
                    <div className="text-xl font-bold">작성자</div>
                    <input
                        type="text"
                        className="border-2 border-gray-300 rounded-md w-full h-12 p-1 mt-4 shadow-md mb-4"
                        value={user?.nickname || ""}
                        readOnly
                    />
                </div>

                {/* 카테고리 선택 */}
                <div>
                    <div className="pb-4 text-xl font-bold">카테고리</div>
                    <div className="flex flex-wrap gap-4">
                        {Object.entries(petTypes).map(([id, name]) => (
                            <label key={id} className="relative cursor-pointer select-none">
                                <input
                                    type="radio"
                                    name="category"
                                    className="peer hidden"
                                    checked={category === parseInt(id)}
                                    onChange={() => setCategory(parseInt(id))}
                                />
                                <div className="px-3 py-1 rounded-md bg-indigo-400 text-white transition-transform transform scale-100 peer-checked:scale-110 peer-checked:bg-indigo-600">
                                    {name}
                                </div>
                            </label>
                        ))}
                    </div>
                </div>

                {/* 글 제목 */}
                <div className="pt-8">
                    <div className="text-xl font-bold">글 제목</div>
                    <input
                        type="text"
                        className="border-2 border-gray-300 rounded-md w-full h-12 p-1 mt-4 shadow-md"
                        placeholder="제목을 입력해주세요."
                        value={title}
                        onChange={(e) => setTitle(e.target.value)}
                        required
                    />
                </div>

                {/* 글 내용 */}
                <div className="pt-8">
                    <div className="text-xl font-bold">글 내용</div>
                    <textarea
                        className="border-2 border-gray-300 rounded-md w-full h-64 p-2 shadow-md mt-4"
                        placeholder="글 내용을 입력해주세요."
                        value={content}
                        onChange={(e) => setContent(e.target.value)}
                        required
                    />
                </div>

                <div className="pt-8"><PhotoPicker files={files} onChange={setFiles} maxCount={maxFiles} disabled={saving}/>
                </div>

                {/* 글 등록 버튼 */}
                <div className="flex justify-end mt-6">
                    <button
                        type="submit"
                        disabled={saving}
                        className="bg-indigo-500 rounded-md p-3 px-6 text-white shadow-md hover:bg-indigo-600 transition"
                    >
                        {saving ? '저장 중…' : savedBoardId ? '저장 다시 시도' : '글 등록'}
                    </button>
                </div>
            </form>

            {/* 모달 */}
            <Modal
                isOpen={modalOpen}
                message={modalMessage}
                onClose={() => setModalOpen(false)}
            />
            {/* Confirm 모달 */}
            <Modal
                isOpen={confirmOpen}
                message={modalMessage}
                onClose={() => setConfirmOpen(false)}
                onConfirm={onConfirmAction}
                confirmMode
            />
        </div>
    );
}
