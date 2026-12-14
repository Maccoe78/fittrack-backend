package com.mackessels.fittrackbackend.unit;

import com.mackessels.fittrackbackend.model.Role;
import com.mackessels.fittrackbackend.model.User;
import com.mackessels.fittrackbackend.repository.UserRepository;
import com.mackessels.fittrackbackend.service.WebSocketAccessService;
import org.junit.jupiter.api.Test;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class WebSocketAccessServiceUnitTest {

    private final UserRepository userRepository = mock(UserRepository.class);
    private final WebSocketAccessService accessService =
            new WebSocketAccessService(userRepository);

    @Test
    void coach_losesAccessWhenTraineeIsUnassigned() {
        User coach = new User(1L, "coach", "password", Role.COACH);
        User trainee = new User(2L, "trainee", "password", Role.TRAINEE);
        trainee.setCoach(coach);

        when(userRepository.findById(1L)).thenReturn(Optional.of(coach));
        when(userRepository.findById(2L)).thenReturn(Optional.of(trainee));

        assertTrue(accessService.canViewFoodEntries(1L, 2L));

        trainee.setCoach(null);

        assertFalse(accessService.canViewFoodEntries(1L, 2L));
    }

    @Test
    void admin_losesAccessWhenRoleChanges() {
        User admin = new User(1L, "admin", "password", Role.ADMIN);
        when(userRepository.findById(1L)).thenReturn(Optional.of(admin));

        assertTrue(accessService.canViewFoodEntries(1L, 2L));

        admin.setRole(Role.TRAINEE);

        assertFalse(accessService.canViewFoodEntries(1L, 2L));
    }

    @Test
    void deletedUser_hasNoAccess() {
        when(userRepository.findById(1L)).thenReturn(Optional.empty());

        assertFalse(accessService.canViewFoodEntries(1L, 2L));
    }
}