package com.mypetlog.entity.board;


import com.mypetlog.entity.base.BaseEntity;
import lombok.*;
import jakarta.persistence.*;

@Entity
@Table(name = "board_categories")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class BoardCategory extends BaseEntity {

    @Column(length = 100, nullable = false)
    private String name; // "자유","Q&A","팁"

    @Column(length = 255)
    private String description;
}
