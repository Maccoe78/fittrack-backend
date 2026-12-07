package com.mackessels.fittrackbackend.controller;

import com.mackessels.fittrackbackend.dto.AdminUserResponseDTO;
import com.mackessels.fittrackbackend.dto.AssignCoachRequestDTO;
import com.mackessels.fittrackbackend.dto.UpdateRoleRequestDTO;
import com.mackessels.fittrackbackend.repository.UserRepository;
import com.mackessels.fittrackbackend.service.AdminService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import com.mackessels.fittrackbackend.dto.DietPlanResponseDTO;
import com.mackessels.fittrackbackend.dto.FoodEntryResponseDTO;
import com.mackessels.fittrackbackend.dto.AdminUpdateUserRequestDTO;
import org.springframework.format.annotation.DateTimeFormat;

import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/admin")
public class AdminController {

    private final AdminService adminService;

    public AdminController(AdminService adminService) {
        this.adminService = adminService;
    }

    @GetMapping("/users")
    public List<AdminUserResponseDTO> getAllUsers() {
        return adminService.getAllUsers();
    }

    @PutMapping("/users/{id}/coach")
    public AdminUserResponseDTO assignCoach(@PathVariable Long id, @RequestBody AssignCoachRequestDTO request) {
        return adminService.assignCoach(id, request.getCoachId());
    }

    @PutMapping("/users/{id}/role")
    public AdminUserResponseDTO updateRole(@PathVariable Long id, @Valid @RequestBody UpdateRoleRequestDTO request) {
        return adminService.updateRole(id, request.getRole());
    }

    @GetMapping("/users/{id}/diet-plan")
    public DietPlanResponseDTO getUserDietPlan(@PathVariable Long id) {
        return adminService.getUserDietPlan(id);
    }

    @GetMapping("/users/{id}/food-entries")
    public List<FoodEntryResponseDTO> getUserFoodEntries(@PathVariable Long id, @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date)
    {
        return adminService.getUserFoodEntries(id, date);
    }

    @PutMapping("/users/{id}")
    public AdminUserResponseDTO updateUser(@PathVariable Long id, @Valid @RequestBody AdminUpdateUserRequestDTO request)
    {
        return adminService.updateUser(id, request);
    }

    @DeleteMapping("/users/{id}")
    public ResponseEntity<Void> deleteUser(@PathVariable Long id)
    {
        adminService.deleteUser(id);
        return ResponseEntity.noContent().build();
    }
}
