package com.nourish.program;

import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;

public interface DietProgramRepository extends JpaRepository<DietProgram, Long> {
    Optional<DietProgram> findByProfileIdAndStatus(Long profileId, ProgramStatus status);
}
