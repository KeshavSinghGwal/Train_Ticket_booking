package com.bookbyown.backend.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "trains")
@Getter @Setter @NoArgsConstructor
public class Train {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 20)
    private String number;

    @Column(nullable = false, length = 120)
    private String name;

    @Column(name = "train_type", length = 40)
    private String trainType = "EXPRESS";

    private boolean active = true;

    @OneToMany(mappedBy = "train", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("stopNumber ASC")
    private List<TrainStop> stops = new ArrayList<>();
}
