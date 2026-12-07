package com.mackessels.fittrackbackend.dto;

public class AssignCoachRequestDTO {
    private Long coachId; // null = coach ontkoppelen

    public AssignCoachRequestDTO() {
    }

    public AssignCoachRequestDTO(Long coachId) {
        this.coachId = coachId;
    }

    public Long getCoachId() {
        return coachId;
    }

    public void setCoachId(Long coachId) {
        this.coachId = coachId;
    }
}