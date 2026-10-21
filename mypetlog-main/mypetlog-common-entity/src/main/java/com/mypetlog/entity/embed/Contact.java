package com.mypetlog.entity.embed;

import jakarta.persistence.*;
import lombok.*;

@Embeddable
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Contact {

    @Column(length = 100)
    private String email;

    @Column(length = 30)
    private String phone;
}
