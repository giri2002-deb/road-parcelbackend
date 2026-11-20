package com.rodie.parcel.entity;

import jakarta.persistence.*;
import lombok.*;

@Entity
@Table(name = "regions")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Region {

    @Id
    @Column(length = 50, nullable = false)
    private String id;

    @Column(nullable = false)
    private String name;
}
