package com.fundtrack.repo;

import com.fundtrack.domain.Program;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ProgramRepository extends JpaRepository<Program, Long> {
    List<Program> findAllByOrderByNameAsc();
}
