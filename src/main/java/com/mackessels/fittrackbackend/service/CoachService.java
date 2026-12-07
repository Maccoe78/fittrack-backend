package com.mackessels.fittrackbackend.service;

import com.mackessels.fittrackbackend.dto.CoachTraineeDTO;
import com.mackessels.fittrackbackend.dto.DietPlanResponseDTO;
import com.mackessels.fittrackbackend.dto.FoodEntryResponseDTO;
import com.mackessels.fittrackbackend.model.Role;
import com.mackessels.fittrackbackend.model.User;
import com.mackessels.fittrackbackend.repository.UserRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDate;
import java.util.List;

@Service
public class CoachService {

    private final UserRepository userRepository;
    private final DietService dietService;
    private final FoodEntryService foodEntryService;

    public CoachService(
            UserRepository userRepository,
            DietService dietService,
            FoodEntryService foodEntryService
    ) {
        this.userRepository = userRepository;
        this.dietService = dietService;
        this.foodEntryService = foodEntryService;
    }

    @Transactional(readOnly = true)
    public List<CoachTraineeDTO> getTrainees(Long coachId) {
        return userRepository.findByCoach_Id(coachId).stream()
                .filter(user -> user.getRole() == Role.TRAINEE)
                .map(user -> new CoachTraineeDTO(user.getId(), user.getName()))
                .toList();
    }

    @Transactional(readOnly = true)
    public DietPlanResponseDTO getTraineeDietPlan(Long coachId, Long traineeId) {
        requireAssignedTrainee(coachId, traineeId);
        return dietService.getDietPlanByUserId(traineeId);
    }

    @Transactional(readOnly = true)
    public List<FoodEntryResponseDTO> getTraineeFoodEntries(
            Long coachId, Long traineeId, LocalDate date
    ) {
        requireAssignedTrainee(coachId, traineeId);
        return foodEntryService.getFoodEntries(traineeId, date);
    }

    private void requireAssignedTrainee(Long coachId, Long traineeId) {
        User trainee = userRepository.findById(traineeId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Trainee not found"
                ));

        if (trainee.getRole() != Role.TRAINEE
                || trainee.getCoach() == null
                || !coachId.equals(trainee.getCoach().getId())) {
            throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND, "Trainee not found"
            );
        }
    }
}