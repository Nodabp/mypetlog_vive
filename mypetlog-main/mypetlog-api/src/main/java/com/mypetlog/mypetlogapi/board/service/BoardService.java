package com.mypetlog.mypetlogapi.board.service;

import com.mypetlog.common.core.api.PageResponse;
import com.mypetlog.common.core.commonDTO.SearchRequest;
import com.mypetlog.common.core.util.PaginationUtils;
import com.mypetlog.entity.board.*;
import com.mypetlog.entity.pet.PetType;
import com.mypetlog.entity.user.Users;

import com.mypetlog.mypetlogapi.board.dto.BoardDTO;
import com.mypetlog.mypetlogapi.board.dto.BoardSearchRequest;
import com.mypetlog.mypetlogapi.repository.boardRepository.*;
import com.mypetlog.mypetlogapi.repository.loginRepository.UserAPIRepository;
import com.querydsl.core.BooleanBuilder;
import com.mypetlog.mypetlogapi.search.SearchSortPolicy;
import com.querydsl.jpa.impl.JPAQuery;
import com.querydsl.jpa.impl.JPAQueryFactory;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.annotation.Isolation;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Transactional(isolation=Isolation.READ_COMMITTED)
public class BoardService {
    @jakarta.persistence.PersistenceContext
    private jakarta.persistence.EntityManager entityManager;
    private Board lockBoard(Long id) {
        com.mypetlog.mypetlogapi.board.security.CommunityOwnership.positive(id);
        Board board=boardAPIRepository.findForUpdate(id).orElseThrow(()->new com.mypetlog.common.core.error.CustomException(com.mypetlog.common.core.error.ErrorCode.BOARD_NOT_FOUND));
        entityManager.refresh(board);
        return board;
    }


    private final BoardAPIRepository boardAPIRepository;
    private final BoardCategoryAPIRepository boardCategoryAPIRepository;
    private final UserAPIRepository userAPIRepository;
    private final BoardPetTypeAPIRepository boardPetTypeAPIRepository;
    private final JPAQueryFactory queryFactory;
    private final BoardCommentAPIRepository boardCommentAPIRepository;
    private final BoardLikeAPIRepository boardLikeAPIRepository;

    private Board toEntity(BoardDTO dto) {
        BoardCategory category = null;
        if (dto.getCategoryId() != null) {
            category = boardCategoryAPIRepository.findById(dto.getCategoryId())
                    .orElseThrow(() -> new com.mypetlog.common.core.error.CustomException(com.mypetlog.common.core.error.ErrorCode.INVALID_INPUT));
        }

        Users author = userAPIRepository.findById(dto.getAuthorId())
                .orElseThrow(() -> new RuntimeException("회원을 찾을 수 없음"));

        PetType petType = null;
        if (dto.getPetTypesId() != null) {
            petType = boardPetTypeAPIRepository.findById(dto.getPetTypesId())
                    .orElseThrow(() -> new com.mypetlog.common.core.error.CustomException(com.mypetlog.common.core.error.ErrorCode.INVALID_INPUT));
        }


        return Board.builder()
                .title(dto.getTitle())
                .content(dto.getContent())
                .category(category)
                .author(author)
                .petType(petType)
                .viewCount(0L)
                .likeCount(0L)
                .commentCount(0L)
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
        if(days<1 || days>365 || limit<1 || limit>50) throw new com.mypetlog.common.core.error.CustomException(com.mypetlog.common.core.error.ErrorCode.INVALID_INPUT);
        LocalDateTime since = LocalDateTime.now().minusDays(days);
        Pageable pageable = PaginationUtils.createPageable(1, limit); // 1-based 처리
        List<Board> boards = boardAPIRepository.findTopPopularBoards(since, pageable);
        return boards.stream().map(this::toDTO).toList();
    }

    // 게시판 생성
    public BoardDTO createBoard(BoardDTO dto) {
        Board board = toEntity(dto);
        Board saved = boardAPIRepository.save(board);
        return toDTO(saved);
    }

    // 게시판 단건 조회
    public BoardDTO findBoardById(Long id) {
        Board board = lockBoard(id);
        board.setViewCount(board.getViewCount() + 1);
        return toDTO(board);
    }

    // 전체 게시판 조회 (비페이징)
    public List<BoardDTO> findBoardAll() {
        return boardAPIRepository.findAll()
                .stream()
                .map(this::toDTO)
                .collect(Collectors.toList());
    }

    // petType 또는 category 기준 게시글 조회 ( 아래에 서치 기능을 추가한 메서드 존재 )
    public PageResponse<BoardDTO> findBoards(Long petTypeId, Long categoryId, SearchRequest request) {
        Pageable pageable = SearchSortPolicy.BOARD.pageable(request);

        Page<BoardDTO> pageData = boardAPIRepository.findByPetTypeOrCategory(petTypeId, categoryId, pageable)
                .map(this::toDTO);

        return PaginationUtils.toPageResponse(pageData, "카테고리 별 게시판 조회 성공");
    }

    public PageResponse<BoardDTO> searchBoards(Long petTypeId, Long categoryId, BoardSearchRequest request) {

        Pageable pageable = SearchSortPolicy.BOARD.pageable(request);

        // Q클래스 로딩 및 BooleanBuilder 선언.
        QBoard board = QBoard.board;
        BooleanBuilder builder = new BooleanBuilder();

        // petType 또는 category 조건
        if (petTypeId != null) {
            builder.and(board.petType.id.eq(petTypeId));
        }
        if (categoryId != null) {
            builder.and(board.category.id.eq(categoryId));
        }

        // 키워드 조건 (title 또는 content)
        if (StringUtils.hasText(request.getKeyword())) {
            builder.and(board.title.containsIgnoreCase(request.getKeyword())
                    .or(board.content.containsIgnoreCase(request.getKeyword())));
        }

        // 생성일 조건
        if (request.getStartCreatedAt() != null) {
            builder.and(board.createdAt.goe(request.getStartCreatedAt()));
        }
        if (request.getEndCreatedAt() != null) {
            builder.and(board.createdAt.loe(request.getEndCreatedAt()));
        }

        // 업데이트 일시 조건
        if (request.getStartUpdatedAt() != null) {
            builder.and(board.updatedAt.goe(request.getStartUpdatedAt()));
        }
        if (request.getEndUpdatedAt() != null) {
            builder.and(board.updatedAt.loe(request.getEndUpdatedAt()));
        }

        // 쿼리 실행
        JPAQuery<Board> query = queryFactory
                .selectFrom(board)
                .where(builder)
                .offset(pageable.getOffset())
                .limit(pageable.getPageSize());

        // 정렬 처리
        SearchSortPolicy.BOARD.apply(query, pageable.getSort());

        List<BoardDTO> content = query.fetch().stream()
                .map(this::toDTO)
                .toList();

        long total = Optional.ofNullable(
                queryFactory.select(board.count())
                        .from(board)
                        .where(builder)
                        .fetchOne()
        ).orElse(0L);

        return PaginationUtils.toPageResponse(content, pageable, total, "게시글 검색 성공");
    }

    // 전체 게시판 조회 (페이징)
    public PageResponse<BoardDTO> findBoardAll(SearchRequest request) {
        Pageable pageable = SearchSortPolicy.BOARD.pageable(request);
        Page<BoardDTO> pageData = boardAPIRepository.findAll(pageable)
                .map(this::toDTO);

        return PaginationUtils.toPageResponse(pageData, "전체 게시판 조회 성공");
    }

    // 게시판 수정
    public BoardDTO updateBoard(Long id, BoardDTO dto) {
        Board board = lockBoard(id);

        board.setTitle(dto.getTitle());
        board.setContent(dto.getContent());


        if (dto.getCategoryId() != null) {
            BoardCategory category = boardCategoryAPIRepository.findById(dto.getCategoryId())
                    .orElseThrow(() -> new com.mypetlog.common.core.error.CustomException(com.mypetlog.common.core.error.ErrorCode.INVALID_INPUT));
            board.setCategory(category);
        }

        return toDTO(boardAPIRepository.save(board));
    }

    // 게시판 삭제
    public void deleteBoard(Long id) {
        Board board = lockBoard(id);
        boardCommentAPIRepository.detachParents(id);
        boardCommentAPIRepository.deleteForBoard(id);
        boardLikeAPIRepository.deleteForBoard(id);

        boardAPIRepository.delete(board);
    }

    // 내가 작성한 게시글 조회 (페이징 + 검색)
    public PageResponse<BoardDTO> searchMyBoards(Long userId, BoardSearchRequest request) {
        Pageable pageable = SearchSortPolicy.BOARD.pageable(request);

        // QueryDSL Q클래스
        QBoard board = QBoard.board;
        BooleanBuilder builder = new BooleanBuilder();

        // 작성자 조건
        builder.and(board.author.id.eq(userId));

        // 키워드 검색 (title 또는 content)
        if (StringUtils.hasText(request.getKeyword())) {
            builder.and(board.title.containsIgnoreCase(request.getKeyword())
                    .or(board.content.containsIgnoreCase(request.getKeyword())));
        }

        // 카테고리 조건
        if (request.getCategoryId() != null) {
            builder.and(board.category.id.eq(request.getCategoryId().longValue()));
        }

        // 펫 타입 조건
        if (request.getPetTypeId() != null) {
            builder.and(board.petType.id.eq(request.getPetTypeId().longValue()));
        }

        // 생성일 조건
        if (request.getStartCreatedAt() != null) {
            builder.and(board.createdAt.goe(request.getStartCreatedAt()));
        }
        if (request.getEndCreatedAt() != null) {
            builder.and(board.createdAt.loe(request.getEndCreatedAt()));
        }

        // 업데이트일 조건
        if (request.getStartUpdatedAt() != null) {
            builder.and(board.updatedAt.goe(request.getStartUpdatedAt()));
        }
        if (request.getEndUpdatedAt() != null) {
            builder.and(board.updatedAt.loe(request.getEndUpdatedAt()));
        }

        // 쿼리 실행
        JPAQuery<Board> query = queryFactory
                .selectFrom(board)
                .where(builder)
                .offset(pageable.getOffset())
                .limit(pageable.getPageSize());

        // 정렬 처리
        SearchSortPolicy.BOARD.apply(query, pageable.getSort());

        List<BoardDTO> content = query.fetch().stream()
                .map(this::toDTO)
                .toList();

        long total = Optional.ofNullable(
                queryFactory.select(board.count())
                        .from(board)
                        .where(builder)
                        .fetchOne()
        ).orElse(0L);

        return PaginationUtils.toPageResponse(content, pageable, total, "내 게시글 검색 성공");
    }
}