package com.nourish.recommendation;

import jakarta.persistence.*;
import static com.nourish.planning.PlanningRules.WEIGHT_LIMIT;

@Entity
@Table(name = "preference_weights")
public class PreferenceWeight {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "profile_id", nullable = false)
    private Long profileId;

    @Column(name = "attribute_key", nullable = false)
    private String attributeKey;

    @Column(nullable = false)
    private double weight;

    protected PreferenceWeight() {}

    public PreferenceWeight(Long profileId, String attributeKey) {
        this.profileId = profileId;
        this.attributeKey = attributeKey;
    }

    public String getAttributeKey() { return attributeKey; }
    public double getWeight() { return weight; }

    public void add(double delta) {
        this.weight = Math.max(-WEIGHT_LIMIT, Math.min(WEIGHT_LIMIT, weight + delta));
    }
}
