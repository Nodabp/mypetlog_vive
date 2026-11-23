package com.mypetlog.mypetlogadmin.board.service;

import com.mypetlog.common.core.api.PageResponse;
import com.mypetlog.common.core.dto.SearchRequest;
import com.mypetlog.common.core.util.PaginationUtils;
import com.mypetlog.entity.board.Board;
import com.mypetlog.entity.board.BoardComment;
import com.mypetlog.entity.user.Users;
import com.mypetlog.mypetlogadmin.board.dto.BoardCommentDTO;
import com.mypetlog.mypetlogadmin.repository.boardRepository.BoardAdminRepository;
import com.mypetlog.mypetlogadmin.repository.boardRepository.BoardCommentAdminRepository;
import com.mypetlog.mypetlogadmin.repository.userRepository.UserAdminRepository;
import jakarta.transaction.Transactional;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Transactional
public class BoardCommentService {
    private final BoardCommentAdminRepository boardCommentAdminRepository;
    private final BoardAdminRepository boardAdminRepository;
    private final UserAdminRepository userAdminRepository;

    private BoardComment toEntity(BoardCommentDTO dto) {
        Board board = boardAdminRepository.findById(dto.getBoardId())
                .orElseThrow(() -> new RuntimeException("게시물을 찾을 수 없음"));
        Users author = userAdminRepository.findById(dto.getAuthorId())
                .orElseThrow(() -> new RuntimeException("회원을 찾을 수 없음"));

        BoardComment parent = null;
        if (dto.getParentId() != null) {
            parent = boardCommentAdminRepository.findById(dto.getParentId())
                    .orElseThrow(() -> new RuntimeException("댓글을 찾을 수 없음(대댓글)"));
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

        Page<BoardCommentDTO> pageData = boardCommentAdminRepository.findByBoardId(boardId, pageable)
                .map(this::toDTO);

        return PaginationUtils.toPageResponse(pageData, "게시글 댓글 조회 성공");
    }

    // 특정 게시글 댓글 조회 (비페이징)
    public List<BoardCommentDTO> findCommentsByBoardId(Long boardId) {
        return boardCommentAdminRepository.findByBoardId(boardId)
                .stream()
                .map(this::toDTO)
                .collect(Collectors.toList());
    }

    // 댓글 작성
    public BoardCommentDTO createComment(BoardCommentDTO dto) {
        BoardComment comment = toEntity(dto);
        BoardComment saved = boardCommentAdminRepository.save(comment);

        boardCommentAdminRepository.incrementCommentCount(dto.getBoardId());

        return toDTO(saved);
    }

//    // 댓글 단건 조회(필요하면 사용)
//    public List<BoardCommentDTO> findBoardCommentById(Long boardId) {
//        return boardCommentAdminRepository.findByBoardId(boardId)
//                .stream()
//                .map(this::toDTO)
//                .collect(Collectors.toList());
//    }

    // 댓글 수정
    public BoardCommentDTO updateComment(Long id, BoardCommentDTO dto) {
        BoardComment comment = boardCommentAdminRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("댓글을 찾을 수 없음"));
        comment.setContent(dto.getContent());
        return toDTO(boardCommentAdminRepository.save(comment));
    }

    // 댓글 삭제
    public void deleteComment(Long id) {
        BoardComment comment = boardCommentAdminRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("댓글을 찾을 수 없음"));

        boardCommentAdminRepository.deleteById(id);

        boardCommentAdminRepository.decrementCommentCount(comment.getBoard().getId());
    }
}
