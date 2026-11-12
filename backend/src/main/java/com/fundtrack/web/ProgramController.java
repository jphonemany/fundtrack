package com.fundtrack.web;

import com.fundtrack.repo.ProgramRepository;
import com.fundtrack.web.Dtos.ProgramDto;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/programs")
public class ProgramController {

    private final ProgramRepository programs;

    public ProgramController(ProgramRepository programs) {
        this.programs = programs;
    }

    @GetMapping
    public List<ProgramDto> list() {
        return programs.findAllByOrderByNameAsc().stream().map(ProgramDto::of).toList();
    }
}
