package com.mypetlog.entity.embed;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import lombok.*;

@Embeddable
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class GeoPoint { // WGS84

    @Column(nullable = true)
    private Double latitude;

    @Column(nullable = true)
    private Double longitude;
}

