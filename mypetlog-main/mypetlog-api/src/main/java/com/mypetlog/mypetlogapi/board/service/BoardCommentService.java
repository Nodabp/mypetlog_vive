package com.mypetlog.mypetlogapi.board.service;

import com.mypetlog.common.core.api.PageResponse;
import com.mypetlog.common.core.commonDTO.SearchRequest;
import com.mypetlog.common.core.error.CustomException;
import com.mypetlog.common.core.error.ErrorCode;
import com.mypetlog.common.core.util.PaginationUtils;
import com.mypetlog.entity.board.Board;
import com.mypetlog.entity.board.BoardComment;
import com.mypetlog.entity.user.Users;
import com.mypetlog.mypetlogapi.board.dto.BoardCommentDTO;
import com.mypetlog.mypetlogapi.repository.boardRepository.BoardAPIRepository;
import com.mypetlog.mypetlogapi.repository.boardRepository.BoardCommentAPIRepository;
import com.mypetlog.mypetlogapi.repository.loginRepository.UserAPIRepository;
import jakarta.transaction.Transactional;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.util.List;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Transactional
public class BoardCommentService {
    private final BoardCommentAPIRepository boardCommentAPIRepository;
    private final BoardAPIRepository boardAPIRepository;
    private final UserAPIRepository userAPIRepository;

    private BoardComment toEntity(BoardCommentDTO dto) {
        Board board = boardAPIRepository.findById(dto.getBoardId())
                .orElseThrow(() -> new CustomException(ErrorCode.BOARD_NOT_FOUND));
        Users author = userAPIRepository.findById(dto.getAuthorId())
                .orElseThrow(() -> new CustomException(ErrorCode.USER_NOT_FOUND));

        BoardComment parent = null;
        if (dto.getParentId() != null) {
            parent = boardCommentAPIRepository.findById(dto.getParentId())
                    .orElseThrow(() -> new CustomException(ErrorCode.COMMENT_NOT_FOUND));
        }

        return BoardComment.builder()
                .board(board)
                .author(author)
                .parent(parent)
                .content(dto.getContent())
                .build();
    }

    private BoardCommentDTO toDTO(BoardComment comment) {
        return BoardCommentDTO.builder()
                .id(comment.getId())
                .boardId(comment.getBoard().getId())
                .authorId(comment.getAuthor().getId())
                .authorNickname(comment.getAuthor().getNickname())
                .parentId(comment.getParent() != null ? comment.getParent().getId() : null)
                .content(comment.getContent())
                .createdAt(comment.getCreatedAt())
                .updatedAt(comment.getUpdatedAt())
                .build();
    }
    // 특정 게시글 댓글 조회 (페이징 + 유틸 적용)
    public PageResponse<BoardCommentDTO> findCommentsByBoardId(Long boardId, SearchRequest request) {
        Pageable pageable = PaginationUtils.createPageable(
                request.getPage(), request.getSize(), request.getSortBy(), request.getAsc()
        );

        Page<BoardCommentDTO> pageData = boardCommentAPIRepository.findByBoardId(boardId, pageable)
                .map(this::toDTO);

        return PaginationUtils.toPageResponse(pageData, "게시글 댓글 조회 성공");
    }

    // 특정 게시글 댓글 조회 (비페이징)
    public List<BoardCommentDTO> findCommentsByBoardId(Long boardId) {
        return boardCommentAPIRepository.findByBoardId(boardId)
                .stream()
                .map(this::toDTO)
                .collect(Collectors.toList());
    }

    // 댓글 작성
    public BoardCommentDTO createComment(BoardCommentDTO dto) {
        BoardComment comment = toEntity(dto);
        BoardComment saved = boardCommentAPIRepository.save(comment);

        boardCommentAPIRepository.incrementCommentCount(dto.getBoardId());

        return toDTO(saved);
    }

//    // 댓글 단건 조회(필요하면 사용)
//    public List<BoardCommentDTO> findBoardCommentById(Long boardId) {
//        return boardCommentAPIRepository.findByBoardId(boardId)
//                .stream()
//                .map(this::toDTO)
//                .collect(Collectors.toList());
//    }

    // 댓글 수정
    public BoardCommentDTO updateComment(Long id, BoardCommentDTO dto) {
        BoardComment comment = boardCommentAPIRepository.findById(id)
                .orElseThrow(() -> new CustomException(ErrorCode.COMMENT_NOT_FOUND));
        comment.setContent(dto.getContent());
        return toDTO(boardCommentAPIRepository.save(comment));
    }

    // 댓글 삭제
    public void deleteComment(Long id) {
        BoardComment comment = boardCommentAPIRepository.findById(id)
                .orElseThrow(() -> new CustomException(ErrorCode.COMMENT_NOT_FOUND));

        boardCommentAPIRepository.deleteById(id);

        boardCommentAPIRepository.decrementCommentCount(comment.getBoard().getId());
    }


    // 내 댓글 조회 (페이징 + 검색)
    public PageResponse<BoardCommentDTO> searchMyComments(Long userId, SearchRequest request, String keyword) {
        Pageable pageable = PaginationUtils.createPageable(
                request.getPage(), request.getSize(), request.getSortBy(), request.getAsc()
        );

        Page<BoardCommentDTO> pageData;

        if (StringUtils.hasText(keyword)) {
            // 키워드 검색 적용
            pageData = boardCommentAPIRepository.findByAuthorIdAndContentContainingIgnoreCase(userId, keyword, pageable)
                    .map(this::toDTO);
        } else {
            // 키워드 없으면 전체 내 댓글
            pageData = boardCommentAPIRepository.findByAuthorId(userId, pageable)
                    .map(this::toDTO);
        }

        return PaginationUtils.toPageResponse(pageData, "내 댓글 조회 성공");
    }
}