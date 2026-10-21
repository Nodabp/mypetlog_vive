package com.mypetlog.entity.support;


import com.mypetlog.entity.base.BaseEntity;
import com.mypetlog.entity.embed.Address;
import com.mypetlog.entity.embed.Contact;
import com.mypetlog.entity.embed.GeoPoint;
import lombok.*;
import jakarta.persistence.*;

@Entity
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@Table(name = "vendor")
public class Vendor extends BaseEntity {
    @Column(length = 150, nullable = false)
    private String name;

    @Embedded
    private Address address;

    @Embedded
    private GeoPoint location;

    @Embedded
    private Contact contact;

    @Column(length = 50, nullable = false)
    private String type; // "HOSPITAL","SALON","HOTEL","SHOP"

    @Column(length = 255)
    private String homepageUrl;

    @Column(length = 4000)
    private String description;

    @Column(nullable = false)
    private Boolean approved; // Admin 승인 여부
}
