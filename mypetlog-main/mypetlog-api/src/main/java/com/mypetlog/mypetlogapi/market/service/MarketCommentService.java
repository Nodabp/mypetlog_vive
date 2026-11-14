package com.mypetlog.mypetlogapi.market.service;

import com.mypetlog.common.core.api.PageResponse;
import com.mypetlog.common.core.commonDTO.SearchRequest;
import com.mypetlog.common.core.error.CustomException;
import com.mypetlog.common.core.error.ErrorCode;
import com.mypetlog.entity.market.MarketComment;
import com.mypetlog.entity.market.MarketProduct;
import com.mypetlog.entity.user.Users;
import com.mypetlog.mypetlogapi.market.dto.MarketCommentDTO;
import com.mypetlog.common.core.util.PaginationUtils;
import com.mypetlog.mypetlogapi.repository.marketRepository.MarketCommentAPIRepository;
import com.mypetlog.mypetlogapi.repository.marketRepository.MarketProductAPIRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional
public class MarketCommentService {

    private final MarketCommentAPIRepository commentAPIRepository;
    private final MarketProductAPIRepository productAPIRepository;

    // 댓글 등록
    public MarketCommentDTO createComment(Long productId, Users author, String content) {
        validateContent(content);
        MarketProduct product = productAPIRepository.findById(productId)
                .orElseThrow(() -> new CustomException(ErrorCode.PRODUCT_NOT_FOUND));

        MarketComment comment = MarketComment.builder()
                .product(product)
                .author(author)
                .content(content)
                .build();

        MarketComment saved = commentAPIRepository.save(comment);
        return toDTO(saved);
    }

    // 댓글 조회 (상품별, 페이징)
    @Transactional(readOnly = true)
    public PageResponse<MarketCommentDTO> getCommentsByProduct(Long productId, SearchRequest request) {
        MarketProduct product = productAPIRepository.findById(productId)
                .orElseThrow(() -> new CustomException(ErrorCode.PRODUCT_NOT_FOUND));

        Pageable pageable = MarketPaging.COMMENT.pageable(request);

        Page<MarketCommentDTO> pageData = commentAPIRepository.findByProduct(product, pageable)
                .map(this::toDTO);

        return PaginationUtils.toPageResponse(pageData, "상품 댓글 조회 성공");
    }

    // 댓글 수정
    public MarketCommentDTO updateComment(Long commentId, Users author, String content) {
        MarketComment comment = commentAPIRepository.findById(commentId)
                .orElseThrow(() -> new CustomException(ErrorCode.COMMENT_NOT_FOUND));

        if (!comment.getAuthor().getId().equals(author.getId())) {
            throw new CustomException(ErrorCode.NO_PERMISSION);
        }

        validateContent(content);
        comment.setContent(content);
        MarketComment updated = commentAPIRepository.save(comment);
        return toDTO(updated);
    }

    // 댓글 삭제
    public void deleteComment(Long commentId, Users author) {
        MarketComment comment = commentAPIRepository.findById(commentId)
                .orElseThrow(() -> new CustomException(ErrorCode.COMMENT_NOT_FOUND));

        if (!comment.getAuthor().getId().equals(author.getId())) {
            throw new CustomException(ErrorCode.NO_PERMISSION);
        }

        commentAPIRepository.delete(comment);
    }

    private void validateContent(String content) {
        if(content==null || content.isBlank() || content.length()>1000) throw new CustomException(ErrorCode.INVALID_INPUT);
    }
    private MarketCommentDTO toDTO(MarketComment comment) {
        return MarketCommentDTO.builder()
                .id(comment.getId())
                .productId(comment.getProduct().getId())
                .authorId(comment.getAuthor().getId())
                .authorName(comment.getAuthor().getNickname())
                .content(comment.getContent())
                .createdAt(comment.getCreatedAt())
                .updatedAt(comment.getUpdatedAt())
                .build();
    }
}
