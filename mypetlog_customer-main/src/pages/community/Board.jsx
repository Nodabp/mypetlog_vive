import { Link, useParams } from "react-router-dom";
import { useEffect, useState } from "react";
import { FaComments, FaCommentDots } from "react-icons/fa";
import { useLoading } from "../../hooks/useLoading.jsx";
import { useModalAlert } from "../../hooks/useModalAlert.jsx";

import PostHeader from "../../components/board/PostHeader.jsx";
import PostImages from "../../components/board/PostImages.jsx";
import PostLikeCount from "../../components/board/PostLikeCount.jsx";
import CommentInput from "../../components/board/CommentInput.jsx";
import Comment from "../../components/community/Comment.jsx";
import CommentPagination from "../../components/board/CommentPagination.jsx";
import ConfirmModal from "../../components/common/ConfirmModal.jsx";

import {
    getBoardById,
    getBoardImage,
} from "../../api/communityApi/boardApi.jsx";
import {
    getLikeCount,
    isLikeDone,
    postLikeCount,
    deleteLikeCount,
} from "../../api/communityApi/BoardLikeApi.jsx";
import {
    getCommentByBoardId,
    addComment,
    modifyCommentById,
    deleteCommentById,
} from "../../api/communityApi/boardCommentApi.jsx";

import { COMMUNITY_CATEGORY } from "../../data/CommunityData.jsx";
import {useUserStore} from "../../hooks/store/useUserStore.js";

export default function Board() {
    const { id } = useParams();
    const user = useUserStore((state) => state.user);

    const pageSize = 5;
    const pageBlockSize = 5;

    // 🔹 상태
    const [post, setPost] = useState({});
    const [images, setImages] = useState([]);
    const [comments, setComments] = useState([]);
    const [commentPage, setCommentPage] = useState(null);
    const [commentTotalPages, setCommentTotalPages] = useState(0);
    const [currentBlock, setCurrentBlock] = useState(0);
    const [newComment, setNewComment] = useState("");
    const [editingCommentId, setEditingCommentId] = useState(null);
    const [editContent, setEditContent] = useState("");
    const [likeCount, setLikeCount] = useState(0);
    const [isLike, setIsLike] = useState(false);

    const [modalConfig, setModalConfig] = useState({
        isOpen: false,
        title: "",
        message: "",
        confirmText: "확인",
        onConfirm: null,
    });

    const { showAlert, AlertModal } = useModalAlert();

    // 🔹 로딩 & 에러
    const {
        loading: loadingPost,
        Spinner: PostSpinner,
        setLoading: setLoadingPost,
    } = useLoading(true);
    const {
        loading: loadingImages,
        Spinner: ImagesSpinner,
        setLoading: setLoadingImages,
    } = useLoading(true);
    const {
        loading: loadingComments,
        Spinner: CommentsSpinner,
        setLoading: setLoadingComments,
    } = useLoading(true);
    const {
        loading: loadingLike,
        Spinner: LikesSpinner,
        setLoading: setLoadingLike,
    } = useLoading(true);

    const [errorPost, setErrorPost] = useState(false);
    const [errorImages, setErrorImages] = useState(false);
    const [errorComments, setErrorComments] = useState(false);

    // 🔹 데이터 불러오기
    useEffect(() => {
        fetchPost();
        fetchImages();
        fetchLikeInfo();
    }, [id]);

    // 🔹 게시글
    const fetchPost = async () => {
        setLoadingPost(true);
        setErrorPost(false);
        try {
            const res = await getBoardById(id);
            const board = res.data;
            setPost(board);
        } catch {
            setErrorPost(true);
        } finally {
            setLoadingPost(false);
        }
    };

    // 🔹 이미지
    const fetchImages = async () => {
        setLoadingImages(true);
        setErrorImages(false);
        try {
            const res = await getBoardImage(id);
            setImages(res);
        } catch {
            setErrorImages(true);
        } finally {
            setLoadingImages(false);
        }
    };

    // 🔹 좋아요
    const fetchLikeInfo = async () => {
        setLoadingLike(true);
        try {
            const res = await getLikeCount(id);
            setLikeCount(res.data);

            if (user?.id) {
                const likeRes = await isLikeDone(id, user.id);
                setIsLike(likeRes.data);
            }
        } catch {
            console.error("좋아요 조회 실패");
        } finally {
            setLoadingLike(false);
        }
    };

    // 🔹 댓글
    const fetchComments = async (page) => {
        setLoadingComments(true);
        setErrorComments(false);
        try {
            const res = await getCommentByBoardId(id, {
                page: page + 1,
                size: pageSize,
                sortBy: "createdAt",
                asc: true,
            });
            if (res.data.totalPages > 0 && page >= res.data.totalPages) {
                setCommentPage(res.data.totalPages - 1);
                return;
            }
            setPost(prev => ({ ...prev, commentCount: res.data.totalElements }));
            setComments(res.data.content);
            setCommentTotalPages(res.data.totalPages);
        } catch {
            setErrorComments(true);
        } finally {
            setLoadingComments(false);
        }
    };

    useEffect(() => {
        if (commentPage === null) {
            const latestPage = commentTotalPages > 0 ? commentTotalPages - 1 : 0;
            setCommentPage(latestPage);
            setCurrentBlock(Math.floor(latestPage / pageBlockSize));
            fetchComments(latestPage);
        } else {
            fetchComments(commentPage);
        }
    }, [commentPage, commentTotalPages, id]);

    // 🔹 댓글 등록
    const handleAddComment = () => {
        if (!newComment.trim()) return showAlert("댓글을 입력해주세요.");

        setModalConfig({
            isOpen: true,
            title: "댓글 등록",
            message: "댓글을 등록하시겠습니까?",
            confirmText: "등록",
            onConfirm: async () => {
                try {
                    await addComment({
                        boardId: parseInt(id),
                        authorId: user?.id || 0,
                        parentId: null,
                        content: newComment,
                        authorNickname: user?.nickname || "익명",
                    });
                    setNewComment("");
                    setModalConfig(prev => ({ ...prev, isOpen: false }));
                    const added = Math.floor(Number(post.commentCount || 0) / pageSize);
                    setCommentPage(added);
                    setCurrentBlock(Math.floor(added / pageBlockSize));
                    fetchComments(added);
                } catch {
                    showAlert("댓글 등록 실패. 다시 시도해주세요.");
                    setModalConfig(prev => ({ ...prev, isOpen: false }));
                }
            },
        });
    };

    // 🔹 댓글 수정/삭제
    const handleEditStart = (commentId, content) => {
        setEditingCommentId(commentId);
        setEditContent(content);
    };
    const handleEditCancel = () => {
        setEditingCommentId(null);
        setEditContent("");
    };
    const handleEditSave = (commentId) => {
        setModalConfig({
            isOpen: true,
            title: "댓글 수정",
            message: "정말로 이 댓글을 수정하시겠습니까?",
            confirmText: "수정",
            onConfirm: async () => {
                try {
                    await modifyCommentById(commentId, { content: editContent });
                    setComments(prev =>
                        prev.map(c => (c.id === commentId ? { ...c, content: editContent } : c))
                    );
                    handleEditCancel();
                } catch {
                    showAlert("댓글 수정 실패.");
                } finally {
                    setModalConfig(prev => ({ ...prev, isOpen: false }));
                }
            },
        });
    };
    const handleDeleteComment = (commentId) => {
        setModalConfig({
            isOpen: true,
            title: "댓글 삭제",
            message: "정말로 이 댓글을 삭제하시겠습니까?",
            confirmText: "삭제",
            onConfirm: async () => {
                try {
                    await deleteCommentById(commentId);
                    fetchComments(commentPage);
                } catch (error) {
                    showAlert(error.response?.data?.message || "댓글 삭제 실패.");
                } finally {
                    setModalConfig(prev => ({ ...prev, isOpen: false }));
                }
            },
        });
    };

    // 🔹 좋아요 토글
    const toggleLike = async () => {
        if (!user?.id) return showAlert("로그인이 필요합니다.");
        if (loadingLike) return;
        setLoadingLike(true);
        try {
            if (isLike) {
                await deleteLikeCount(id, user?.id);
                setIsLike(false);
                setLikeCount(prev => prev - 1);
            } else {
                await postLikeCount(id, user?.id);
                setIsLike(true);
                setLikeCount(prev => prev + 1);
            }
        } catch {
            showAlert(isLike ? "좋아요 취소 실패" : "좋아요 등록 실패");
        } finally {
            setLoadingLike(false);
        }
    };

    // 🔹 페이지네이션
    const totalBlocks = Math.ceil(commentTotalPages / pageBlockSize);
    const blockStart = currentBlock * pageBlockSize;
    const blockEnd = Math.min(blockStart + pageBlockSize, commentTotalPages);
    const pageNumbers = Array.from({ length: blockEnd - blockStart }, (_, i) => blockStart + i);

    const movePage = (page) => {
        setCommentPage(page);
        fetchComments(page);
    };
    const prevBlock = () => currentBlock > 0 && setCurrentBlock(currentBlock - 1);
    const nextBlock = () => currentBlock < totalBlocks - 1 && setCurrentBlock(currentBlock + 1);

    // 🔹 렌더링
    return (
        <div className="container mx-auto px-4 sm:px-6 lg:px-20 mb-10 pt-4">
            {loadingPost ? (
                <PostSpinner />
            ) : errorPost ? (
                <div className="text-center py-10 text-gray-500">게시글 불러오기 실패</div>
            ) : (
                <>
                    {/* 상단 네비 */}
                    <h1 className="font-extrabold text-2xl flex items-center gap-2">
                        <Link to="/community" className="flex items-center gap-2 hover:text-gray-600">
                            <FaComments /> 커뮤니티
                        </Link>
                    </h1>
                    <p className="font-medium h-10">"함께 나누는 반려의 이야기"</p>

                    {/* 글 헤더 */}
                    <PostHeader
                        post={{ ...post, categoryMap: COMMUNITY_CATEGORY }}
                        likeCount={likeCount}
                        loadingLike={loadingLike}
                        LikesSpinner={LikesSpinner}
                    />

                    <hr className="text-gray-200 border-t-2" />

                    {/* 이미지 */}
                    {loadingImages ? (
                        <ImagesSpinner />
                    ) : errorImages ? (
                        <div className="text-center py-6 text-gray-500">이미지 불러오기 실패</div>
                    ) : (
                        <PostImages images={images} />
                    )}

                    {/* 내용 */}
                    <div className="pt-6 whitespace-pre-line">{post.content}</div>

                    {/* 좋아요 */}
                    <PostLikeCount likeCount={likeCount} isLike={isLike} toggleLike={toggleLike} />

                    {/* 글 수정 버튼 */}
                    {user?.id === post.authorId && (
                        <div className="flex justify-end pt-10">
                            <Link to={`/community/modifyPage/${post.id}`}>
                                <button className="bg-indigo-500 p-1 rounded-md text-white text-sm hover:bg-indigo-700">
                                    글 수정
                                </button>
                            </Link>
                        </div>
                    )}

                    <hr className="mt-10 text-gray-200 border-t-2" />

                    {/* 댓글 */}
                    <div className="flex items-center gap-2 mt-4 text-xl text-gray-600">
                        <FaCommentDots /> 댓글 {post.commentCount}개
                    </div>

                    {user?.id ? (
                        <CommentInput
                            newComment={newComment}
                            setNewComment={setNewComment}
                            handleAddComment={handleAddComment}
                        />
                    ) : (
                        <div className="text-gray-500 mt-4">로그인이 필요한 서비스입니다...</div>
                    )}

                    <div className="mt-6">
                        {loadingComments ? (
                            <CommentsSpinner />
                        ) : errorComments ? (
                            <div className="text-center py-4 text-red-500">댓글 불러오기 실패</div>
                        ) : (
                            <>
                                {comments.map(c => (
                                    <Comment
                                        key={c.id}
                                        {...c}
                                        isEditing={editingCommentId === c.id}
                                        editContent={editContent}
                                        onEditChange={setEditContent}
                                        onEditStart={() => handleEditStart(c.id, c.content)}
                                        onEditCancel={handleEditCancel}
                                        onEditSave={() => handleEditSave(c.id)}
                                        onDeleteClick={() => handleDeleteComment(c.id)}
                                        user={user}
                                    />
                                ))}

                                {commentTotalPages > 1 && (
                                    <div className="flex justify-center mt-4 gap-1 sm:gap-2">
                                        <CommentPagination
                                            commentPage={commentPage}
                                            prevBlock={prevBlock}
                                            currentBlock={currentBlock}
                                            movePage={movePage}
                                            pageNumbers={pageNumbers}
                                            nextBlock={nextBlock}
                                            totalBlocks={totalBlocks}
                                        />
                                    </div>
                                )}
                            </>
                        )}
                    </div>

                    {/* 모달 */}
                    <ConfirmModal
                        isOpen={modalConfig.isOpen}
                        onClose={() => setModalConfig(prev => ({ ...prev, isOpen: false }))}
                        onConfirm={modalConfig.onConfirm}
                        title={modalConfig.title}
                        message={modalConfig.message}
                        confirmText={modalConfig.confirmText}
                    />
                    <AlertModal />
                </>
            )}
        </div>
    );
}
