package com.mackessels.fittrackbackend.repository;

import com.mackessels.fittrackbackend.model.User;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface UserRepository extends JpaRepository<User, Long> {

    Optional<User> findByName(String name);
    List<User> findByCoach_Id(Long id);
}
