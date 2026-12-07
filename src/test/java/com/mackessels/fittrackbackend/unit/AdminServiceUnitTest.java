package com.mackessels.fittrackbackend.unit;

import com.mackessels.fittrackbackend.dto.AdminUpdateUserRequestDTO;
import com.mackessels.fittrackbackend.model.Role;
import com.mackessels.fittrackbackend.model.User;
import com.mackessels.fittrackbackend.repository.UserRepository;
import com.mackessels.fittrackbackend.service.AdminService;
import com.mackessels.fittrackbackend.service.DietService;
import com.mackessels.fittrackbackend.service.FoodEntryService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AdminServiceUnitTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private DietService dietService;

    @Mock
    private FoodEntryService foodEntryService;

    @InjectMocks
    private AdminService adminService;


    @Test
    void assignCoach_assignsCoachToTrainee() {
        User trainee = new User(1L, "trainee", "password", Role.TRAINEE);
        User coach = new User(2L, "coach", "password", Role.COACH);

        when(userRepository.findById(1L)).thenReturn(Optional.of(trainee));
        when(userRepository.findById(2L)).thenReturn(Optional.of(coach));
        when(userRepository.save(trainee)).thenReturn(trainee);

        var result = adminService.assignCoach(1L, 2L);

        assertSame(coach, trainee.getCoach());
        assertEquals(2L, result.getCoachId());
        verify(userRepository).save(trainee);
    }

    @Test
    void assignCoach_withNullCoachIdRemovesCoach() {
        User trainee = new User(1L, "trainee", "password", Role.TRAINEE);
        User coach = new User(2L, "coach", "password", Role.COACH);
        trainee.setCoach(coach);

        when(userRepository.findById(1L)).thenReturn(Optional.of(trainee));
        when(userRepository.save(trainee)).thenReturn(trainee);

        var result = adminService.assignCoach(1L, null);

        assertNull(trainee.getCoach());
        assertNull(result.getCoachId());
        verify(userRepository).save(trainee);
    }

    @Test
    void assignCoach_rejectsUserWhoIsNotCoach() {
        User trainee = new User(1L, "trainee", "password", Role.TRAINEE);
        User otherUser = new User(2L, "other", "password", Role.TRAINEE);

        when(userRepository.findById(1L)).thenReturn(Optional.of(trainee));
        when(userRepository.findById(2L)).thenReturn(Optional.of(otherUser));

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> adminService.assignCoach(1L, 2L)
        );

        assertEquals(HttpStatus.BAD_REQUEST, exception.getStatusCode());
        verify(userRepository, never()).save(any(User.class));
    }

    @Test
    void assignCoach_rejectsUserWhoIsNotTrainee() {
        User admin = new User(1L, "admin", "password", Role.ADMIN);
        User coach = new User(2L, "coach", "password", Role.COACH);

        when(userRepository.findById(1L)).thenReturn(Optional.of(admin));
        when(userRepository.findById(2L)).thenReturn(Optional.of(coach));

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> adminService.assignCoach(1L, 2L)
        );

        assertEquals(HttpStatus.BAD_REQUEST, exception.getStatusCode());
        verify(userRepository, never()).save(any(User.class));
    }

    @Test
    void assignCoach_returnsNotFoundForMissingTrainee() {
        when(userRepository.findById(999L)).thenReturn(Optional.empty());

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> adminService.assignCoach(999L, 2L)
        );

        assertEquals(HttpStatus.NOT_FOUND, exception.getStatusCode());
        verify(userRepository, never()).save(any(User.class));
    }

    @Test
    void assignCoach_returnsNotFoundForMissingCoach() {
        User trainee = new User(1L, "trainee", "password", Role.TRAINEE);

        when(userRepository.findById(1L)).thenReturn(Optional.of(trainee));
        when(userRepository.findById(999L)).thenReturn(Optional.empty());

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> adminService.assignCoach(1L, 999L)
        );

        assertEquals(HttpStatus.NOT_FOUND, exception.getStatusCode());
        verify(userRepository, never()).save(any(User.class));
    }

    @Test
    void updateRole_changesRoleAndRemovesOwnCoach() {
        User trainee = new User(1L, "trainee", "password", Role.TRAINEE);
        User coach = new User(2L, "coach", "password", Role.COACH);
        trainee.setCoach(coach);

        when(userRepository.findById(1L)).thenReturn(Optional.of(trainee));
        when(userRepository.save(trainee)).thenReturn(trainee);

        var result = adminService.updateRole(1L, Role.ADMIN);

        assertEquals(Role.ADMIN, trainee.getRole());
        assertNull(trainee.getCoach());
        assertEquals(Role.ADMIN, result.getRole());
        verify(userRepository).save(trainee);
    }

    @Test
    void updateRole_unassignsTraineesWhenCoachChangesRole() {
        User coach = new User(1L, "coach", "password", Role.COACH);
        User trainee = new User(2L, "trainee", "password", Role.TRAINEE);
        trainee.setCoach(coach);

        when(userRepository.findById(1L)).thenReturn(Optional.of(coach));
        when(userRepository.findByCoach_Id(1L)).thenReturn(List.of(trainee));
        when(userRepository.save(coach)).thenReturn(coach);

        adminService.updateRole(1L, Role.ADMIN);

        assertEquals(Role.ADMIN, coach.getRole());
        assertNull(trainee.getCoach());
        verify(userRepository).save(coach);
    }

    @Test
    void updateRole_returnsNotFoundForMissingUser() {
        when(userRepository.findById(999L)).thenReturn(Optional.empty());

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> adminService.updateRole(999L, Role.COACH)
        );

        assertEquals(HttpStatus.NOT_FOUND, exception.getStatusCode());
        verify(userRepository, never()).save(any(User.class));
    }

    @Test
    void updateUser_changesTrimmedName() {
        User user = new User(1L, "old-name", "password", Role.TRAINEE);
        when(userRepository.findById(1L)).thenReturn(Optional.of(user));
        when(userRepository.findByName("new-name")).thenReturn(Optional.empty());
        when(userRepository.save(user)).thenReturn(user);

        var result = adminService.updateUser(1L, new AdminUpdateUserRequestDTO("  new-name  "));

        assertEquals("new-name", user.getName());
        assertEquals("new-name", result.getName());
        verify(userRepository).save(user);
    }

    @Test
    void updateUser_allowsKeepingOwnName() {
        User user = new User(1L, "same-name", "password", Role.TRAINEE);
        when(userRepository.findById(1L)).thenReturn(Optional.of(user));
        when(userRepository.findByName("same-name")).thenReturn(Optional.of(user));
        when(userRepository.save(user)).thenReturn(user);

        adminService.updateUser(1L, new AdminUpdateUserRequestDTO("same-name"));

        verify(userRepository).save(user);
    }

    @Test
    void updateUser_rejectsNameUsedByAnotherUser() {
        User user = new User(1L, "old-name", "password", Role.TRAINEE);
        User other = new User(2L, "taken", "password", Role.TRAINEE);
        when(userRepository.findById(1L)).thenReturn(Optional.of(user));
        when(userRepository.findByName("taken")).thenReturn(Optional.of(other));

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> adminService.updateUser(1L, new AdminUpdateUserRequestDTO("taken"))
        );

        assertEquals(HttpStatus.CONFLICT, exception.getStatusCode());
        assertEquals("old-name", user.getName());
        verify(userRepository, never()).save(any(User.class));
    }

    @Test
    void updateUser_returnsNotFoundForMissingUser() {
        when(userRepository.findById(999L)).thenReturn(Optional.empty());

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> adminService.updateUser(999L, new AdminUpdateUserRequestDTO("name"))
        );

        assertEquals(HttpStatus.NOT_FOUND, exception.getStatusCode());
    }

    @Test
    void deleteUser_deletesExistingUser() {
        User user = new User(1L, "user", "password", Role.TRAINEE);
        when(userRepository.findById(1L)).thenReturn(Optional.of(user));

        adminService.deleteUser(1L);

        verify(userRepository).delete(user);
    }

    @Test
    void deleteUser_returnsNotFoundForMissingUser() {
        when(userRepository.findById(999L)).thenReturn(Optional.empty());

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> adminService.deleteUser(999L)
        );

        assertEquals(HttpStatus.NOT_FOUND, exception.getStatusCode());
        verify(userRepository, never()).delete(any(User.class));
    }
}