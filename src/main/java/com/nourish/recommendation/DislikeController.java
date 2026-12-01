package com.nourish.recommendation;

import com.nourish.planning.DayService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api")
public class DislikeController {
    private final DislikeService service;
    private final DayService dayService;

    public DislikeController(DislikeService service, DayService dayService) {
        this.service = service;
        this.dayService = dayService;
    }

    public record DislikeRequest(@NotNull DislikeType type, @NotBlank String value) {}
    public record DislikeResponse(Long id, DislikeType type, String value) {}

    @PostMapping("/profiles/{profileId}/dislikes")
    @ResponseStatus(HttpStatus.CREATED)
    public DislikeResponse add(@PathVariable("profileId") Long profileId,
                               @Valid @RequestBody DislikeRequest body) {
        FoodDislike d = service.add(profileId, body.type(), body.value());
        dayService.recomputeUpcoming(profileId);
        return toResponse(d);
    }

    @GetMapping("/profiles/{profileId}/dislikes")
    public List<DislikeResponse> list(@PathVariable("profileId") Long profileId) {
        return service.list(profileId).stream().map(this::toResponse).toList();
    }

    @DeleteMapping("/dislikes/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void remove(@PathVariable("id") Long id) {
        service.remove(id);
    }

    private DislikeResponse toResponse(FoodDislike d) {
        return new DislikeResponse(d.getId(), d.getDislikeType(), d.getDislikeValue());
    }
}
