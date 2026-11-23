package com.mypetlog.mypetlogadmin.board.dto;

import jakarta.validation.constraints.*;
import lombok.Data;

/** Only fields that an administrator can submit, never identity or counters. */
@Data
public class BoardForm {
    @NotBlank(message = "제목을 입력해 주세요.")
    @Size(max = 150, message = "제목은 150자 이내로 입력해 주세요.")
    private String title;
    @NotBlank(message = "내용을 입력해 주세요.")
    @Size(max = 8000, message = "내용은 8000자 이내로 입력해 주세요.")
    private String content;
    @NotNull(message = "카테고리를 선택해 주세요.")
    @Positive(message = "유효한 카테고리를 선택해 주세요.")
    private Long categoryId;
    @Positive(message = "유효한 반려동물 종류를 선택해 주세요.")
    private Long petTypesId;

    public static BoardForm from(BoardDTO board) {
        var form = new BoardForm();
        form.setTitle(board.getTitle()); form.setContent(board.getContent());
        form.setCategoryId(board.getCategoryId()); form.setPetTypesId(board.getPetTypesId());
        return form;
    }
}
