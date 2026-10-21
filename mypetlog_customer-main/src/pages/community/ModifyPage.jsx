import { useState, useEffect } from "react";
import {
    deleteBoardById,
    getBoardById,
    modifyBoardById,
    getBoardImage,
    deleteImageById,
} from "../../api/communityApi/boardApi.jsx";
import { useParams, useNavigate } from "react-router-dom";
import { uploadFiles } from "../../api/commonApi/fileApi.jsx";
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

    const handleFileChange = (e) => {
        const selectedFiles = Array.from(e.target.files).slice(0, maxFiles);
        setFiles(selectedFiles);
    };

    const handleFileRemove = (index) => {
        setFiles(files.filter((_, i) => i !== index));
    };

    // 글 수정
    const handleSubmit = (e) => {
        e.preventDefault();

        showConfirmModal("글을 수정하시겠습니까?", async () => {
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
                    if (existingImages.length > 0) {
                        await deleteImageById(id);
                    }
                    await uploadFiles(files, "board", id);
                    setExistingImages([]);
                }

                showModal("글이 수정되었습니다!");
                setTimeout(() => navigate(`/community/board/${id}`), 500);
            } catch (err) {
                console.error("글 수정 실패:", err);
                showModal("글 수정 중 오류가 발생했습니다.");
            }
        });
    };

    // 글 삭제
    const handleDelete = (e) => {
        e.preventDefault();

        showConfirmModal("정말로 글을 삭제하시겠습니까?", async () => {
            try {

                await deleteBoardById(id);

                showModal("글이 삭제되었습니다!");
                setTimeout(() => navigate("/community"), 500);
            } catch (err) {
                console.error("글 삭제 실패:", err);
                showModal("글 삭제 중 오류가 발생했습니다.");
            }
        });
    };
    if(isLoading){
        return <>로딩중.....</>
    }else {
    return (
        <div className="container mx-auto px-4 sm:px-6 lg:px-20 mb-10 pt-4">
            <h1 className="text-3xl font-bold mb-8">글 수정</h1>

            <form onSubmit={handleSubmit} encType="multipart/form-data">
                <input type="hidden" name="authorId" value={posts.authorId} />

                <div>
                    <div className="text-xl font-bold">작성자</div>
                    <input
                        type="text"
                        className="border-2 border-gray-300 rounded-md w-full h-12 p-1 mt-4 shadow-md"
                        value={posts.authorNickname || ""}
                        readOnly
                    />
                </div>

                <div className="pt-8">
                    <div className="text-xl font-bold">글 제목</div>
                    <input
                        type="text"
                        className="border-2 border-gray-300 rounded-md w-full h-12 p-1 mt-4 shadow-md"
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
                    <textarea
                        className="border-2 border-gray-300 rounded-md w-full h-64 p-2 shadow-md mt-4"
                        placeholder="글 내용을 입력해주세요."
                        value={posts.content || ""}
                        onChange={(e) =>
                            setPosts((prev) => ({ ...prev, content: e.target.value }))
                        }
                        required
                    />
                </div>

                {/* 이미지 업로드 */}
                <div className="pt-8">
                    <div className="text-xl font-bold mb-2">
                        사진 업로드 (최대 {maxFiles}장)
                    </div>
                    <div className="flex items-center gap-4">
                        <input
                            type="file"
                            id="fileInput"
                            className="hidden"
                            accept="image/*"
                            multiple
                            onChange={handleFileChange}
                        />
                        <button
                            type="button"
                            className="bg-gray-200 px-4 py-2 rounded-md shadow hover:bg-gray-300 transition"
                            onClick={() => document.getElementById("fileInput").click()}
                        >
                            파일 선택
                        </button>
                        <span className="text-gray-500 text-sm">
                            {files.length > 0
                                ? `${files.length}개 파일 선택됨`
                                : existingImages.length > 0
                                    ? `${existingImages.length}개 기존 이미지`
                                    : "선택된 파일 없음"}
                        </span>
                    </div>

                    {/* 기존 이미지 미리보기 */}
                    {existingImages.length > 0 && files.length === 0 && (
                        <div className="mt-4 flex flex-wrap gap-4">
                            {existingImages.map((url, index) => (
                                <div
                                    key={index}
                                    className="relative w-40 h-40 border border-gray-300 rounded-md overflow-hidden"
                                >
                                    <img
                                        src={url}
                                        alt={`기존 이미지 ${index + 1}`}
                                        className="w-full h-full object-cover"
                                    />
                                </div>
                            ))}
                        </div>
                    )}

                    {/* 새 파일 미리보기 */}
                    {files.length > 0 && (
                        <div className="mt-4 flex flex-wrap gap-4">
                            {files.map((file, index) => (
                                <div
                                    key={index}
                                    className="relative w-40 h-40 border border-gray-300 rounded-md overflow-hidden"
                                >
                                    <img
                                        src={URL.createObjectURL(file)}
                                        alt={`미리보기 ${index + 1}`}
                                        className="w-full h-full object-cover"
                                    />
                                    <button
                                        type="button"
                                        className="absolute top-1 right-1 bg-red-500 text-white rounded-full w-6 h-6 flex items-center justify-center hover:bg-red-600 transition"
                                        onClick={() => handleFileRemove(index)}
                                    >
                                        ×
                                    </button>
                                </div>
                            ))}
                        </div>
                    )}
                </div>

                {/* 버튼 */}
                <div className="flex justify-end mt-6 gap-2">
                    <button
                        type="submit"
                        className="bg-indigo-500 rounded-md px-4 py-2 text-white shadow-md hover:bg-indigo-600 transition"
                    >
                        글 수정
                    </button>
                    <button
                        type="button"
                        className="bg-red-500 rounded-md px-4 py-2 text-white shadow-md hover:bg-red-600 transition"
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