package com.nourish.importer;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

@Component
public class UsdaClient {
    public record UsdaSearchResponse(List<UsdaFood> foods) {}

    // USDA formats differ: some use nutrientName and value, others name and amount
    public record UsdaNutrient(String nutrientName, String name, Double value, Double amount,
                               String unitName) {
        String label() { return nutrientName != null ? nutrientName : name; }
        Double quantity() { return value != null ? value : amount; }
    }

    public record UsdaFood(Long fdcId, String description, String dataType,
                           List<UsdaNutrient> foodNutrients) {
        public FoodMatcher.Candidate toCandidate() {
            return new FoodMatcher.Candidate(fdcId, description, dataType,
                    find("energy", "kcal"), find("protein", "g"),
                    find("carbohydrate", "g"), find("total lipid", "g"));
        }

        // picks a nutrient by name and unit, so it works for Foundation and SR Legacy alike
        private Double find(String namePrefix, String unit) {
            if (foodNutrients == null) return null;
            return foodNutrients.stream()
                    .filter(n -> n.label() != null
                            && n.label().toLowerCase(Locale.ROOT).startsWith(namePrefix))
                    .filter(n -> n.unitName() != null && n.unitName().equalsIgnoreCase(unit))
                    .map(UsdaNutrient::quantity).filter(Objects::nonNull)
                    .findFirst().orElse(null);
        }
    }

    private final RestClient http;
    private final String apiKey;

    public UsdaClient(
            @Value("${app.usda.base-url:https://api.nal.usda.gov/fdc/v1}") String baseUrl,
            @Value("${app.usda.api-key:}") String apiKey) {
        this.http = RestClient.builder().baseUrl(baseUrl).build();
        this.apiKey = apiKey;
    }

    public void requireKey() {
        if (apiKey == null || apiKey.isBlank()) {
            throw new IllegalStateException("USDA_API_KEY is not set");
        }
    }

    public List<UsdaFood> search(String term) {
        requireKey();
        UsdaSearchResponse r = http.post()
                .uri(u -> u.path("/foods/search").queryParam("api_key", apiKey).build())
                .contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("query", term,
                        "dataType", List.of("Foundation", "SR Legacy"),
                        "pageSize", 15))
                .retrieve().body(UsdaSearchResponse.class);
        return r == null || r.foods() == null ? List.of() : r.foods();
    }

    public Optional<UsdaFood> food(long fdcId) {
        requireKey();
        UsdaFood f = http.get()
                .uri(u -> u.path("/food/{id}").queryParam("api_key", apiKey)
                        .queryParam("format", "abridged").build(fdcId))
                .retrieve().body(UsdaFood.class);
        return Optional.ofNullable(f);
    }
}

