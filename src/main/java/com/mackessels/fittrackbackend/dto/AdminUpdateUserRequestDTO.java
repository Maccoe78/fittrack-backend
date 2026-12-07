package com.mackessels.fittrackbackend.dto;

import jakarta.validation.constraints.NotBlank;

public record AdminUpdateUserRequestDTO(@NotBlank String name) {
}
