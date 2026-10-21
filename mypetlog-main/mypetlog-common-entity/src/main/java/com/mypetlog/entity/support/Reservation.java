package com.mypetlog.entity.support;


import com.mypetlog.entity.base.BaseEntity;
import com.mypetlog.entity.pet.Pet;
import lombok.*;
import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity @Table(name = "reservations")
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class Reservation extends BaseEntity {

    public enum Status {REQUESTED, CONFIRMED, COMPLETED, CANCELED, NO_SHOW}

    @ManyToOne(fetch = FetchType.LAZY) @JoinColumn(name = "pet_id", nullable = false)
    private Pet pet;

    @ManyToOne(fetch = FetchType.LAZY) @JoinColumn(name = "support_id", nullable = false)
    private Support support;

    @ManyToOne(fetch = FetchType.LAZY) @JoinColumn(name = "vendor_id", nullable = false)
    private Vendor vendor;

    @Column(nullable = false) private LocalDateTime startAt;
    @Column(nullable = false) private LocalDateTime endAt;

    @Enumerated(EnumType.STRING) @Column(length = 20, nullable = false)
    private Status status;

    @Column(length = 600) private String memo;
}
