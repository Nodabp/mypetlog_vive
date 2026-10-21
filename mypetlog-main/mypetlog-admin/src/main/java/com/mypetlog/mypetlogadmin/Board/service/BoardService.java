package com.mypetlog.mypetlogadmin.Board.service;

import com.mypetlog.common.core.api.PageResponse;
import com.mypetlog.common.core.commonDTO.SearchRequest;
import com.mypetlog.common.core.util.PaginationUtils;
import com.mypetlog.entity.board.Board;
import com.mypetlog.entity.board.BoardCategory;
import com.mypetlog.entity.pet.PetType;
import com.mypetlog.entity.user.Users;
import com.mypetlog.mypetlogadmin.Board.dto.BoardDTO;
import com.mypetlog.mypetlogadmin.repository.boardRepository.BoardAdminRepository;
import com.mypetlog.mypetlogadmin.repository.boardRepository.BoardCategoryAdminRepository;
import com.mypetlog.mypetlogadmin.repository.boardRepository.BoardPetTypeAdminRepository;
import com.mypetlog.mypetlogadmin.repository.user.UserAdminRepository;
import jakarta.transaction.Transactional;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Transactional
public class BoardService {

    private final BoardAdminRepository boardAdminRepository;
    private final BoardCategoryAdminRepository boardCategoryAdminRepository;
    private final UserAdminRepository userAdminRepository;
    private final BoardPetTypeAdminRepository boardPetTypeAdminRepository;

    private Board toEntity(BoardDTO dto) {
        BoardCategory category = null;
        if (dto.getCategoryId() != null) {
            category = boardCategoryAdminRepository.findById(dto.getCategoryId())
                    .orElseThrow(() -> new RuntimeException("카테고리 못찾음"));
        }

        Users author = userAdminRepository.findById(dto.getAuthorId())
                .orElseThrow(() -> new RuntimeException("회원을 찾을 수 없음"));

        PetType petType = null;
        if (dto.getPetTypesId() != null) {
            petType = boardPetTypeAdminRepository.findById(dto.getPetTypesId())
                    .orElseThrow(() -> new RuntimeException("PetType을 찾을 수 없음"));
        }


        return Board.builder()
                .title(dto.getTitle())
                .content(dto.getContent())
                .category(category)
                .author(author)
                .petType(petType)
                .viewCount(dto.getViewCount() != null ? dto.getViewCount() : 0L)
                .likeCount(dto.getLikeCount() != null ? dto.getLikeCount() : 0L)
                .commentCount(dto.getCommentCount() != null ? dto.getCommentCount() : 0L)
                .build();
    }


    private BoardDTO toDTO(Board board) {
        return BoardDTO.builder()
                .id(board.getId())
                .title(board.getTitle())
                .content(board.getContent())
                .categoryId(board.getCategory() != null ? board.getCategory().getId() : null)
                .authorId(board.getAuthor().getId())
                .authorNickname(board.getAuthor().getNickname())
                .viewCount(board.getViewCount())
                .likeCount(board.getLikeCount())
                .commentCount(board.getCommentCount())
                .petTypesId(board.getPetType() != null ? board.getPetType().getId() : null)
                .createdAt(board.getCreatedAt())
                .updatedAt(board.getUpdatedAt())
                .build();
    }

    // 인기글 조회
    public List<BoardDTO> getPopularBoards(int days, int limit) {
        LocalDateTime since = LocalDateTime.now().minusDays(days);
        Pageable pageable = PaginationUtils.createPageable(1, limit); // 1-based 처리
        List<Board> boards = boardAdminRepository.findTopPopularBoards(since, pageable);
        return boards.stream().map(this::toDTO).toList();
    }

    // 게시판 생성
    public BoardDTO createBoard(BoardDTO dto) {
        Board board = toEntity(dto);
        Board saved = boardAdminRepository.save(board);
        return toDTO(saved);
    }

    // 게시판 단건 조회
    public BoardDTO findBoardById(Long id) {
        Board board = boardAdminRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("게시판을 찾을 수 없음"));
        return toDTO(board);
    }

    // 전체 게시판 조회 (비페이징)
    public List<BoardDTO> findBoardAll() {
        return boardAdminRepository.findAll()
                .stream()
                .map(this::toDTO)
                .collect(Collectors.toList());
    }

    // petType 또는 category 기준 게시글 조회
    public PageResponse<BoardDTO> findBoards(Long petTypeId, Long categoryId, SearchRequest request) {
        Pageable pageable = PaginationUtils.createPageable(
                request.getPage(), request.getSize(), request.getSortBy(), request.getAsc());

        Page<BoardDTO> pageData = boardAdminRepository.findByPetTypeOrCategory(petTypeId, categoryId, pageable)
                .map(this::toDTO);

        return PaginationUtils.toPageResponse(pageData, "카테고리 별 게시판 조회 성공");
    }

    // 전체 게시판 조회 (페이징)
    public PageResponse<BoardDTO> findBoardAll(SearchRequest request) {
        Pageable pageable = PaginationUtils.createPageable(
                request.getPage(), request.getSize(), request.getSortBy(), request.getAsc()
        );

        Page<BoardDTO> pageData = boardAdminRepository.findAll(pageable)
                .map(this::toDTO);

        return PaginationUtils.toPageResponse(pageData, "전체 게시판 조회 성공");
    }

    // 게시판 수정
    public BoardDTO updateBoard(Long id, BoardDTO dto) {
        Board board = boardAdminRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("게시판을 찾을 수 없음"));

        board.setTitle(dto.getTitle());
        board.setContent(dto.getContent());

        if (dto.getCategoryId() != null) {
            BoardCategory category = boardCategoryAdminRepository.findById(dto.getCategoryId())
                    .orElseThrow(() -> new RuntimeException("카테고리를 찾을 수 없음"));
            board.setCategory(category);
        }

        return toDTO(boardAdminRepository.save(board));
    }

    // 게시판 삭제
    public void deleteBoard(Long id, Long currentUserId) {
        Board board = boardAdminRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("게시글을 찾을 수 없습니다."));

        boardAdminRepository.delete(board);
    }
}