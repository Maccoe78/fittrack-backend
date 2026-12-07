package com.mackessels.fittrackbackend.dto;

import com.mackessels.fittrackbackend.model.Role;
import jakarta.validation.constraints.NotNull;

public class UpdateRoleRequestDTO {
    @NotNull
    private Role role;

    public UpdateRoleRequestDTO() {
    }

    public UpdateRoleRequestDTO(Role role) {
        this.role = role;
    }

    public Role getRole() {
        return role;
    }

    public void setRole(Role role) {
        this.role = role;
    }
}