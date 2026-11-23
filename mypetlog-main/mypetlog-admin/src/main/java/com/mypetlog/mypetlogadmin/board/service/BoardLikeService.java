package com.mypetlog.mypetlogadmin.board.service;

import com.mypetlog.entity.board.Board;
import com.mypetlog.entity.board.BoardLike;
import com.mypetlog.entity.user.Users;
import com.mypetlog.mypetlogadmin.board.dto.BoardLikeDTO;
import com.mypetlog.mypetlogadmin.repository.boardRepository.BoardAdminRepository;
import com.mypetlog.mypetlogadmin.repository.boardRepository.BoardLikeAdminRepository;
import com.mypetlog.mypetlogadmin.repository.userRepository.UserAdminRepository;
import jakarta.transaction.Transactional;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
@Transactional
public class BoardLikeService {

    private final BoardLikeAdminRepository boardLikeAdminRepository;
    private final BoardAdminRepository boardAdminRepository;
    private final UserAdminRepository userAdminRepository;

    private BoardLike toEntity(BoardLikeDTO dto) {
        Board board = boardAdminRepository.findById(dto.getBoardId())
                .orElseThrow(() -> new RuntimeException("게시물을 찾을 수 없습니다"));
        Users user = userAdminRepository.findById(dto.getUserId())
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
        if (boardLikeAdminRepository.findByBoardIdAndUsersId(dto.getBoardId(), dto.getUserId()).isPresent()) {
            throw new RuntimeException("이미 좋아요를 눌렀습니다");
        }

        BoardLike savedLike = boardLikeAdminRepository.save(toEntity(dto));

        // likeCount 증가
        Board board = savedLike.getBoard();
        board.setLikeCount(board.getLikeCount() + 1);
        boardAdminRepository.save(board);

        return toDTO(savedLike);
    }

    public boolean hasUserLiked(Long boardId, Long userId) {
        return boardLikeAdminRepository.existsByBoardIdAndUsersId(boardId, userId);
    }


    // 좋아요 취소
    public void unlike(Long boardId, Long userId) {
        BoardLike like = boardLikeAdminRepository.findByBoardIdAndUsersId(boardId, userId)
                .orElseThrow(() -> new RuntimeException("좋아요를 누른 기록이 없습니다"));

        boardLikeAdminRepository.delete(like);

        Board board = like.getBoard();
        board.setLikeCount(Math.max(0, board.getLikeCount() - 1));
        boardAdminRepository.save(board);
    }

    // 게시글 좋아요 수
    public Long countLikes(Long boardId) {
        return boardLikeAdminRepository.countByBoardId(boardId);
    }
}

