package com.mackessels.fittrackbackend.service;

import com.mackessels.fittrackbackend.model.Role;
import com.mackessels.fittrackbackend.model.User;
import com.mackessels.fittrackbackend.repository.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class WebSocketAccessService {

    private final UserRepository userRepository;

    public WebSocketAccessService(UserRepository userRepository) {
        this.userRepository = userRepository;
    }

    @Transactional(readOnly = true)
    public boolean canViewFoodEntries(Long userId, Long targetUserId) {
        User currentUser = userRepository.findById(userId).orElse(null);

        if (currentUser == null) {
            return false;
        }

        if (currentUser.getRole() == Role.ADMIN) {
            return true;
        }

        if (currentUser.getRole() != Role.COACH) {
            return false;
        }

        return userRepository.findById(targetUserId)
                .filter(user -> user.getRole() == Role.TRAINEE)
                .map(User::getCoach)
                .map(coach -> userId.equals(coach.getId()))
                .orElse(false);
    }
}