package com.nourish.recommendation;

import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;

public interface FoodDislikeRepository extends JpaRepository<FoodDislike, Long> {
    List<FoodDislike> findByProfileId(Long profileId);
    Optional<FoodDislike> findByProfileIdAndDislikeTypeAndDislikeValue(
            Long profileId, DislikeType type, String value);
}
