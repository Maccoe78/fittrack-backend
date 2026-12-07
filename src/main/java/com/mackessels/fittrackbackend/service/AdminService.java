package com.mackessels.fittrackbackend.service;

import com.mackessels.fittrackbackend.dto.AdminUserResponseDTO;
import com.mackessels.fittrackbackend.model.Role;
import com.mackessels.fittrackbackend.model.User;
import com.mackessels.fittrackbackend.repository.UserRepository;
import jakarta.transaction.Transactional;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;
import com.mackessels.fittrackbackend.dto.DietPlanResponseDTO;
import com.mackessels.fittrackbackend.dto.FoodEntryResponseDTO;
import com.mackessels.fittrackbackend.dto.AdminUpdateUserRequestDTO;
import java.time.LocalDate;

import java.util.List;

@Service
public class AdminService {
    private final UserRepository userRepository;
    private final DietService dietService;
    private final FoodEntryService foodEntryService;

    public AdminService(UserRepository userRepository, DietService dietService, FoodEntryService foodEntryService)
    {
        this.userRepository = userRepository;
        this.dietService = dietService;
        this.foodEntryService = foodEntryService;
    }

    public List<AdminUserResponseDTO> getAllUsers() {
        return userRepository.findAll().stream().map(this::toDto).toList();
    }

    public AdminUserResponseDTO assignCoach(Long traineeId, Long coachId) {
        User trainee = userRepository.findById(traineeId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        if (coachId == null) {
            trainee.setCoach(null);
        } else {
            User coach = userRepository.findById(coachId)
                    .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
            if (coach.getRole() != Role.COACH || trainee.getRole() != Role.TRAINEE) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
            }
            trainee.setCoach(coach);
        }
        return toDto(userRepository.save(trainee));
    }

    @Transactional
    public AdminUserResponseDTO updateRole(Long userId, Role role) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));

        if (user.getRole() == Role.COACH && role != Role.COACH) {
            userRepository.findByCoach_Id(userId).forEach(t -> t.setCoach(null));
        }

        user.setRole(role);
        if (role != Role.TRAINEE) user.setCoach(null);
        return toDto(userRepository.save(user));
    }

    private AdminUserResponseDTO toDto(User u) {
        return new AdminUserResponseDTO(
                u.getId(), u.getName(), u.getRole(),
                u.getCoach() == null ? null : u.getCoach().getId());
    }

    public DietPlanResponseDTO getUserDietPlan(Long userId) {
        requireUserExists(userId);
        return dietService.getDietPlanByUserId(userId);
    }

    public List<FoodEntryResponseDTO> getUserFoodEntries(Long userId, LocalDate date) {
        requireUserExists(userId);
        return foodEntryService.getFoodEntries(userId, date);
    }

    private void requireUserExists(Long userId) {
        if (!userRepository.existsById(userId)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found");
        }
    }

    @Transactional
    public AdminUserResponseDTO updateUser(Long userId, AdminUpdateUserRequestDTO request) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "User not found"
                ));

        String name = request.name().trim();
        userRepository.findByName(name)
                .filter(existing -> !existing.getId().equals(userId))
                .ifPresent(existing -> {
                    throw new ResponseStatusException(
                            HttpStatus.CONFLICT, "Username already exists"
                    );
                });

        user.setName(name);
        return toDto(userRepository.save(user));
    }

    @Transactional
    public void deleteUser(Long userId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "User not found"
                ));

        userRepository.delete(user);
    }
}
