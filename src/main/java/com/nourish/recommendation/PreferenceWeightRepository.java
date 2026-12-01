package com.nourish.recommendation;

import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;

public interface PreferenceWeightRepository extends JpaRepository<PreferenceWeight, Long> {
    List<PreferenceWeight> findByProfileId(Long profileId);
    Optional<PreferenceWeight> findByProfileIdAndAttributeKey(Long profileId, String attributeKey);
}
