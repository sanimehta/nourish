package com.nourish.importer;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

@Component
public class TheMealDbClient {
    public record MealsResponse(List<Map<String, String>> meals) {}

    private final RestClient http;

    public TheMealDbClient(
            @Value("${app.themealdb.base-url:https://www.themealdb.com/api/json/v1/1}") String baseUrl) {
        this.http = RestClient.builder().baseUrl(baseUrl).build();
    }

    /** The filter endpoint returns only id, name and picture for each meal in a category. */
    public List<String> idsByCategory(String category) {
        MealsResponse r = http.get()
                .uri(u -> u.path("/filter.php").queryParam("c", category).build())
                .retrieve().body(MealsResponse.class);
        if (r == null || r.meals() == null) return List.of();
        return r.meals().stream().map(m -> m.get("idMeal")).filter(Objects::nonNull).toList();
    }

    /** The lookup endpoint returns the full recipe, or a null list when the id does not exist. */
    public Optional<Map<String, String>> lookup(String id) {
        MealsResponse r = http.get()
                .uri(u -> u.path("/lookup.php").queryParam("i", id).build())
                .retrieve().body(MealsResponse.class);
        if (r == null || r.meals() == null || r.meals().isEmpty()) return Optional.empty();
        return Optional.of(r.meals().get(0));
    }
}
