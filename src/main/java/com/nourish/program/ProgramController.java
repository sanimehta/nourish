package com.nourish.program;

import com.nourish.program.dto.*;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api")
public class ProgramController {
    private final ProgramService service;

    public ProgramController(ProgramService service) {
        this.service = service;
    }

    @PostMapping("/profiles/{profileId}/programs")
    @ResponseStatus(HttpStatus.CREATED)
    public ProgramResponse create(@PathVariable("profileId") Long profileId,
                                  @Valid @RequestBody CreateProgramRequest request) {
        return service.create(profileId, request);
    }

    @GetMapping("/profiles/{profileId}/programs/active")
    public ProgramResponse active(@PathVariable("profileId") Long profileId) {
        return service.active(profileId);
    }

    @GetMapping("/programs/{programId}")
    public ProgramResponse get(@PathVariable("programId") Long programId) {
        return service.get(programId);
    }

    @PostMapping("/programs/{programId}/cancel")
    public ProgramResponse cancel(@PathVariable("programId") Long programId) {
        return service.cancel(programId);
    }
}
