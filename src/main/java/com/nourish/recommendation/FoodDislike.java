package com.nourish.recommendation;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "food_dislikes")
public class FoodDislike {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "profile_id", nullable = false)
    private Long profileId;

    @Enumerated(EnumType.STRING)
    @Column(name = "dislike_type", nullable = false)
    private DislikeType dislikeType;

    @Column(name = "dislike_value", nullable = false)
    private String dislikeValue;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt = LocalDateTime.now();

    protected FoodDislike() {}

    public FoodDislike(Long profileId, DislikeType type, String value) {
        this.profileId = profileId;
        this.dislikeType = type;
        this.dislikeValue = value;
    }

    public Long getId() { return id; }
    public DislikeType getDislikeType() { return dislikeType; }
    public String getDislikeValue() { return dislikeValue; }
}
