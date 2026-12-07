package com.mackessels.fittrackbackend.controller;

import com.mackessels.fittrackbackend.dto.CoachTraineeDTO;
import com.mackessels.fittrackbackend.dto.DietPlanResponseDTO;
import com.mackessels.fittrackbackend.dto.FoodEntryResponseDTO;
import com.mackessels.fittrackbackend.service.AuthenticatedUserService;
import com.mackessels.fittrackbackend.service.CoachService;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/coach")
public class CoachController {

    private final CoachService coachService;
    private final AuthenticatedUserService authenticatedUserService;

    public CoachController(
            CoachService coachService,
            AuthenticatedUserService authenticatedUserService
    ) {
        this.coachService = coachService;
        this.authenticatedUserService = authenticatedUserService;
    }

    @GetMapping("/trainees")
    public List<CoachTraineeDTO> getTrainees(@AuthenticationPrincipal Jwt jwt) {
        Long coachId = authenticatedUserService.getUserId(jwt);
        return coachService.getTrainees(coachId);
    }

    @GetMapping("/trainees/{traineeId}/diet-plan")
    public DietPlanResponseDTO getDietPlan(@PathVariable Long traineeId, @AuthenticationPrincipal Jwt jwt
    ) {
        Long coachId = authenticatedUserService.getUserId(jwt);
        return coachService.getTraineeDietPlan(coachId, traineeId);
    }

    @GetMapping("/trainees/{traineeId}/food-entries")
    public List<FoodEntryResponseDTO> getFoodEntries(@PathVariable Long traineeId, @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date, @AuthenticationPrincipal Jwt jwt)
    {
        Long coachId = authenticatedUserService.getUserId(jwt);
        return coachService.getTraineeFoodEntries(coachId, traineeId, date);
    }
}