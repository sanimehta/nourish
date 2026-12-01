package com.nourish.recommendation;

import com.nourish.profile.UserProfileRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.*;

@Service
public class DislikeService {
    private final FoodDislikeRepository repo;
    private final UserProfileRepository profileRepo;

    public DislikeService(FoodDislikeRepository repo, UserProfileRepository profileRepo) {
        this.repo = repo;
        this.profileRepo = profileRepo;
    }

    @Transactional
    public FoodDislike add(Long profileId, DislikeType type, String rawValue) {
        profileRepo.findById(profileId)
                .orElseThrow(() -> new IllegalArgumentException("Profile not found"));
        String value = rawValue.trim().toUpperCase().replace(' ', '_');
        if (type == DislikeType.MEAL) {
            try { Long.parseLong(value); }
            catch (NumberFormatException e) {
                throw new IllegalArgumentException("A MEAL dislike needs a numeric meal id");
            }
        }
        return repo.findByProfileIdAndDislikeTypeAndDislikeValue(profileId, type, value)
                .orElseGet(() -> repo.save(new FoodDislike(profileId, type, value)));
    }

    @Transactional(readOnly = true)
    public List<FoodDislike> list(Long profileId) {
        return repo.findByProfileId(profileId);
    }

    @Transactional
    public void remove(Long id) {
        if (!repo.existsById(id)) throw new IllegalArgumentException("Dislike not found");
        repo.deleteById(id);
    }

    @Transactional(readOnly = true)
    public Dislikes forProfile(Long profileId) {
        Set<Long> meals = new HashSet<>();
        Set<String> ingredients = new HashSet<>();
        Set<String> categories = new HashSet<>();
        for (FoodDislike d : repo.findByProfileId(profileId)) {
            switch (d.getDislikeType()) {
                case MEAL -> meals.add(Long.parseLong(d.getDislikeValue()));
                case INGREDIENT -> ingredients.add(d.getDislikeValue());
                case CATEGORY -> categories.add(d.getDislikeValue());
            }
        }
        return new Dislikes(meals, ingredients, categories);
    }
}
