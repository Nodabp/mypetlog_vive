package com.mypetlog.entity.board;


import com.mypetlog.entity.base.BaseEntity;
import com.mypetlog.entity.pet.PetType;
import com.mypetlog.entity.user.Users;
import lombok.*;
import jakarta.persistence.*;

@Entity
@Table(name = "boards")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Board extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "category_id", nullable = false)
    private BoardCategory category;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "author_id", nullable = false)
    private Users author;

    @Column(length = 150, nullable = false)
    private String title;
    @Column(length = 8000, nullable = false)
    private String content;

    @Column(nullable = false)
    private Long viewCount;

    @Column(nullable = false)
    private Long likeCount;

    @Column(nullable = false)
    private Long commentCount;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "pet_types_id")
    private PetType petType;
}
