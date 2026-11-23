package com.mypetlog.mypetlogadmin.board.service;

import com.mypetlog.common.core.api.PageResponse;
import com.mypetlog.common.core.dto.SearchRequest;
import com.mypetlog.common.core.util.PaginationUtils;
import com.mypetlog.entity.board.Board;
import com.mypetlog.entity.board.BoardCategory;
import com.mypetlog.entity.pet.PetType;
import com.mypetlog.entity.user.Users;
import com.mypetlog.mypetlogadmin.board.dto.BoardDTO;
import com.mypetlog.mypetlogadmin.board.dto.BoardForm;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import java.util.Set;
import com.mypetlog.mypetlogadmin.repository.boardRepository.BoardAdminRepository;
import com.mypetlog.mypetlogadmin.repository.boardRepository.BoardCategoryAdminRepository;
import com.mypetlog.mypetlogadmin.repository.boardRepository.BoardPetTypeAdminRepository;
import com.mypetlog.mypetlogadmin.repository.userRepository.UserAdminRepository;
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
    private final BoardFileService boardFileService;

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
    public BoardDTO createBoard(BoardForm form, String administratorEmail) {
        var author = userAdminRepository.findByEmail(administratorEmail)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.FORBIDDEN));
        Board board = Board.builder().title(form.getTitle()).content(form.getContent())
                .category(category(form.getCategoryId())).petType(petType(form.getPetTypesId()))
                .author(author).viewCount(0L).likeCount(0L).commentCount(0L).build();
        Board saved = boardAdminRepository.save(board);
        return toDTO(saved);
    }

    // 게시판 단건 조회
    public BoardDTO findBoardById(Long id) {
        Board board = boardAdminRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "게시글을 찾을 수 없습니다."));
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
        Pageable pageable = pageable(request);

        Page<BoardDTO> pageData = boardAdminRepository.findByPetTypeOrCategory(petTypeId, categoryId, pageable)
                .map(this::toDTO);

        return PaginationUtils.toPageResponse(pageData, "카테고리 별 게시판 조회 성공");
    }

    // 전체 게시판 조회 (페이징)
    public PageResponse<BoardDTO> findBoardAll(SearchRequest request) {
        Pageable pageable = pageable(request);

        Page<BoardDTO> pageData = boardAdminRepository.findAll(pageable)
                .map(this::toDTO);

        return PaginationUtils.toPageResponse(pageData, "전체 게시판 조회 성공");
    }

    // 게시판 수정
    public BoardDTO updateBoard(Long id, BoardForm form) {
        Board board = boardAdminRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "게시글을 찾을 수 없습니다."));

        var category = category(form.getCategoryId());
        var petType = petType(form.getPetTypesId());
        board.setTitle(form.getTitle()); board.setContent(form.getContent());
        board.setCategory(category); board.setPetType(petType);

        return toDTO(boardAdminRepository.save(board));
    }

    // 게시판 삭제
    public void deleteBoard(Long id) {
        Board board = boardAdminRepository.findForUpdate(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "게시글을 찾을 수 없습니다."));

        boardAdminRepository.delete(board);
        boardAdminRepository.flush();
        // Reject FK constraints before deleting irreversible file bytes.
        boardFileService.deleteFilesByBoardId(id);
    }

    public record Choice(Long id, String name) {}
    public List<Choice> categories() {
        return boardCategoryAdminRepository.findAll(Sort.by("name").and(Sort.by("id")))
                .stream().map(item -> new Choice(item.getId(), item.getName())).toList();
    }
    public List<Choice> petTypes() {
        return boardPetTypeAdminRepository.findAll(Sort.by("name").and(Sort.by("id")))
                .stream().map(item -> new Choice(item.getId(), item.getName())).toList();
    }
    private BoardCategory category(Long id) {
        if (id == null) throw new BoardReferenceException("categoryId", "카테고리를 선택해 주세요.");
        return boardCategoryAdminRepository.findById(id)
                .orElseThrow(() -> new BoardReferenceException("categoryId", "카테고리를 다시 선택해 주세요."));
    }
    private PetType petType(Long id) {
        return id == null ? null : boardPetTypeAdminRepository.findById(id)
                .orElseThrow(() -> new BoardReferenceException("petTypesId", "반려동물 종류를 다시 선택해 주세요."));
    }
    private Pageable pageable(SearchRequest request) {
        var allowed = Set.of("id", "createdAt", "updatedAt", "title", "viewCount", "likeCount", "commentCount");
        if (request.getSortBy() == null || !allowed.contains(request.getSortBy()))
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "지원하지 않는 정렬입니다.");
        var size = request.getSize() == null ? 10 : Math.max(1, Math.min(100, request.getSize()));
        return PaginationUtils.createPageable(request.getPage(), size, request.getSortBy(), Boolean.TRUE.equals(request.getAsc()));
    }
}
