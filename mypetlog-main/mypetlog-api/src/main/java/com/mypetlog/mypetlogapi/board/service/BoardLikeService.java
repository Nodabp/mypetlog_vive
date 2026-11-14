package com.mypetlog.mypetlogapi.board.service;

import com.mypetlog.entity.board.Board;
import com.mypetlog.entity.board.BoardLike;
import com.mypetlog.entity.user.Users;
import com.mypetlog.mypetlogapi.board.dto.BoardLikeDTO;
import com.mypetlog.mypetlogapi.repository.boardRepository.BoardAPIRepository;
import com.mypetlog.mypetlogapi.repository.boardRepository.BoardLikeAPIRepository;
import com.mypetlog.mypetlogapi.repository.loginRepository.UserAPIRepository;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.annotation.Isolation;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
@Transactional(isolation=Isolation.READ_COMMITTED)
public class BoardLikeService {
    @jakarta.persistence.PersistenceContext
    private jakarta.persistence.EntityManager entityManager;
    private Board lockBoard(Long id) {
        com.mypetlog.mypetlogapi.board.security.CommunityOwnership.positive(id);
        Board board=boardAPIRepository.findForUpdate(id).orElseThrow(()->new com.mypetlog.common.core.error.CustomException(com.mypetlog.common.core.error.ErrorCode.BOARD_NOT_FOUND));
        entityManager.refresh(board);
        return board;
    }


    private final BoardLikeAPIRepository BoardLikeAPIRepository;
    private final BoardAPIRepository boardAPIRepository;
    private final UserAPIRepository userAPIRepository;

    private BoardLike toEntity(BoardLikeDTO dto) {
        Board board = boardAPIRepository.findById(dto.getBoardId())
                .orElseThrow(() -> new RuntimeException("게시물을 찾을 수 없습니다"));
        Users user = userAPIRepository.findById(dto.getUserId())
                .orElseThrow(() -> new RuntimeException("회원을 찾을 수 없습니다"));

        return BoardLike.builder()
                .board(board)
                .users(user)
                .build();
    }

    private BoardLikeDTO toDTO(BoardLike like) {
        return BoardLikeDTO.builder()
                .id(like.getId())
                .boardId(like.getBoard().getId())
                .userId(like.getUsers().getId())
                .build();
    }


    // 좋아요 달기
    public BoardLikeDTO like(BoardLikeDTO dto) {
        Board board=lockBoard(dto.getBoardId());
        var existing=BoardLikeAPIRepository.findByBoardIdAndUsersId(dto.getBoardId(),dto.getUserId());
        if(existing.isPresent()) return toDTO(existing.get());
        BoardLike savedLike=BoardLikeAPIRepository.saveAndFlush(toEntity(dto));
        board.setLikeCount(BoardLikeAPIRepository.countByBoardId(board.getId()));
        return toDTO(savedLike);
    }

    public boolean hasUserLiked(Long boardId, Long userId) {
        return BoardLikeAPIRepository.existsByBoardIdAndUsersId(boardId, userId);
    }


    // 좋아요 취소
    public void unlike(Long boardId, Long userId) {
        Board board=lockBoard(boardId);
        BoardLikeAPIRepository.findByBoardIdAndUsersId(boardId,userId).ifPresent(BoardLikeAPIRepository::delete);
        BoardLikeAPIRepository.flush();
        board.setLikeCount(BoardLikeAPIRepository.countByBoardId(boardId));
    }

    // 게시글 좋아요 수
    public Long countLikes(Long boardId) {
        return BoardLikeAPIRepository.countByBoardId(boardId);
    }
}

