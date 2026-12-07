package com.mackessels.fittrackbackend.dto;

import com.mackessels.fittrackbackend.model.Role;

public class AdminUserResponseDTO {
    private Long id;
    private String name;
    private Role role;
    private Long coachId;

    public AdminUserResponseDTO(Long id, String name, Role role, Long coachId) {
        this.id = id;
        this.name = name;
        this.role = role;
        this.coachId = coachId;
    }

    public Long getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public Role getRole() {
        return role;
    }

    public Long getCoachId() {
        return coachId;
    }
}