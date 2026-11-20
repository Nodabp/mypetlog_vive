import PhotoPicker from '../../components/common/PhotoPicker.jsx';
import { useState, useEffect, useRef } from "react";
import {
    deleteBoardById,
    getBoardById,
    modifyBoardById,
    getBoardImage,
    replaceBoardImages,
} from "../../api/communityApi/boardApi.jsx";
import { useParams, useNavigate } from "react-router-dom";
import {useUserStore} from "../../hooks/store/useUserStore.js";
import {toast} from "react-toastify";
import Modal from "../../components/community/Modal.jsx";


export default function EditPage() {
    const [isLoading, setIsLoading] = useState(true);
    const [posts, setPosts] = useState({
        authorId: "",
        authorNickname: "",
        title: "",
        content: "",
    });

    const [files, setFiles] = useState([]); // 새로 업로드할 파일
    const [saving, setSaving] = useState(false);
    const savingRef = useRef(false);
    const [existingImages, setExistingImages] = useState([]); // 기존 이미지 URL

    const [modalMessage, setModalMessage] = useState("");
    const [modalOpen, setModalOpen] = useState(false);
    const [confirmOpen, setConfirmOpen] = useState(false);
    const [onConfirmAction, setOnConfirmAction] = useState(null);

    const navigate = useNavigate();
    const { id } = useParams();
    const maxFiles = 5;

    const showModal = (message) => {
        setModalMessage(message);
        setModalOpen(true);
    };

    const showConfirmModal = (message, onConfirm) => {
        setModalMessage(message);
        setOnConfirmAction(() => onConfirm);
        setConfirmOpen(true);
    };

    // 게시글 + 이미지 불러오기 (한 번만)
    useEffect(() => {
        const fetchData = async () => {
            try {
                const postRes = await getBoardById(id);
                setPosts({
                    ...postRes.data,
                    authorId: postRes.data.authorId,
                });

                const imageObjs = await getBoardImage(id);
                const imageUrls = imageObjs.map((img) => img.publicUrl);
                setExistingImages(imageUrls);
            } catch (err) {
                console.error("데이터 로딩 실패:", err);
                showModal("게시글 데이터를 불러오는데 실패했습니다.");
            } finally {
                setIsLoading(false);
            }
        };
        fetchData();

    }, [id]);

    // user 정보가 일치하지 않으면 못들어가게함
    const user = useUserStore((state) => state.user);

    useEffect(() => {
        if (!isLoading && posts.authorId && user?.id) {
            if (Number(user.id) !== Number(posts.authorId)) {
                toast.error("작성자가 아닙니다!");
                navigate("/community");
            }
        }
    }, [isLoading, posts.authorId, user?.id]);


    // 글 수정
    const handleSubmit = (e) => {
        e.preventDefault();
        if (savingRef.current) return;

        showConfirmModal("글을 수정하시겠습니까?", async () => {
            if (savingRef.current) return;
            savingRef.current = true; setSaving(true);
            const boardData = {
                categoryId: posts.categoryId,
                authorId: posts.authorId,
                authorNickname: posts.authorNickname,
                title: posts.title,
                content: posts.content,
                viewCount: posts.viewCount,
            };

            try {
                await modifyBoardById(id, boardData);

                if (files.length > 0) {
                    await replaceBoardImages(id, files);
                    setExistingImages([]);
                }

                showModal("글이 수정되었습니다!");
                setTimeout(() => navigate(`/community/board/${id}`), 500);
            } catch (err) {
                console.error("글 수정 실패:", err);
                showModal("저장 중 오류가 발생했습니다. 사진 선택을 유지하고 다시 시도해 주세요.");
            } finally {
                savingRef.current = false; setSaving(false);
            }
        });
    };

    // 글 삭제
    const handleDelete = (e) => {
        e.preventDefault();
        if (savingRef.current) return;

        showConfirmModal("정말로 글을 삭제하시겠습니까?", async () => {
            if (savingRef.current) return;
            savingRef.current = true; setSaving(true);
            try {

                await deleteBoardById(id);

                showModal("글이 삭제되었습니다!");
                setTimeout(() => navigate("/community"), 500);
            } catch (err) {
                console.error("글 삭제 실패:", err);
                showModal("글 삭제 중 오류가 발생했습니다.");
            } finally {
                savingRef.current = false; setSaving(false);
            }
        });
    };
    if(isLoading){
        return <>로딩중.....</>
    }else {
    return (
        <div className="pg-page pg-form-page">
            <h1 className="text-3xl font-bold mb-8">글 수정</h1>

            <form onSubmit={handleSubmit} encType="multipart/form-data">
                <input type="hidden" name="authorId" value={posts.authorId} />

                <div>
                    <div className="text-xl font-bold">작성자</div>
                    <input
                        type="text"
                        className="border-2 border-gray-300 rounded-md w-full h-12 p-1 mt-4 shadow-none"
                        value={posts.authorNickname || ""}
                        aria-label="작성자"
                        readOnly
                    />
                </div>

                <div className="pt-8">
                    <div className="text-xl font-bold">글 제목</div>
                    <input aria-label="제목을 입력해주세요."
                        type="text"
                        className="border-2 border-gray-300 rounded-md w-full h-12 p-1 mt-4 shadow-none"
                        placeholder="제목을 입력해주세요."
                        value={posts.title || ""}
                        onChange={(e) =>
                            setPosts((prev) => ({ ...prev, title: e.target.value }))
                        }
                        required
                    />
                </div>

                <div className="pt-8">
                    <div className="text-xl font-bold">글 내용</div>
                    <textarea aria-label="글 내용을 입력해주세요."
                        className="border-2 border-gray-300 rounded-md w-full h-64 p-2 shadow-none mt-4"
                        placeholder="글 내용을 입력해주세요."
                        value={posts.content || ""}
                        onChange={(e) =>
                            setPosts((prev) => ({ ...prev, content: e.target.value }))
                        }
                        required
                    />
                </div>

                <div className="pt-8"><PhotoPicker files={files} onChange={setFiles} maxCount={maxFiles} disabled={saving}/>
                    <p className="mt-2 text-sm text-gray-500">새 사진을 선택하면 기존 사진을 교체합니다.</p>
                    {existingImages.length > 0 && files.length === 0 && <div className="mt-4 grid grid-cols-2 gap-3 sm:grid-cols-3">{existingImages.map((url, index) => <img key={url} src={url} alt={'기존 사진 ' + (index + 1)} className="aspect-square w-full rounded-xl object-cover"/>)}</div>}
                </div>

                {/* 버튼 */}
                <div className="flex justify-end mt-6 gap-2">
                    <button
                        type="submit"
                        disabled={saving}
                        className="bg-[var(--pg-primary)] rounded-md px-4 py-2 text-white shadow-none hover:bg-[var(--pg-primary)] transition"
                    >
                        {saving ? '저장 중…' : '글 수정'}
                    </button>
                    <button
                        type="button"
                        disabled={saving}
                        className="bg-red-500 rounded-md px-4 py-2 text-white shadow-none hover:bg-red-600 transition"
                        onClick={handleDelete}
                    >
                        글 삭제
                    </button>
                </div>
            </form>

            {/* 모달 */}
            <Modal
                isOpen={modalOpen}
                message={modalMessage}
                onClose={() => setModalOpen(false)}
            />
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
}
