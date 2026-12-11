package com.emergency.model;

import java.time.LocalDateTime;

/**
 * Model representing an emergency escalation request submitted by a citizen.
 */
public class EmergencyEscalation {

    private int escalationId;
    private int emergencyId;
    private int userId;
    private int departmentId;
    private String escalationReason;
    private LocalDateTime escalatedAt;
    private boolean reviewed;
    private LocalDateTime reviewedAt;

    public EmergencyEscalation(int escalationId, int emergencyId, int userId, int departmentId,
                               String escalationReason, LocalDateTime escalatedAt,
                               boolean reviewed, LocalDateTime reviewedAt) {
        this.escalationId = escalationId;
        this.emergencyId = emergencyId;
        this.userId = userId;
        this.departmentId = departmentId;
        this.escalationReason = escalationReason;
        this.escalatedAt = escalatedAt;
        this.reviewed = reviewed;
        this.reviewedAt = reviewedAt;
    }

    public int getEscalationId() { return escalationId; }
    public void setEscalationId(int escalationId) { this.escalationId = escalationId; }

    public int getEmergencyId() { return emergencyId; }
    public void setEmergencyId(int emergencyId) { this.emergencyId = emergencyId; }

    public int getUserId() { return userId; }
    public void setUserId(int userId) { this.userId = userId; }

    public int getDepartmentId() { return departmentId; }
    public void setDepartmentId(int departmentId) { this.departmentId = departmentId; }

    public String getEscalationReason() { return escalationReason; }
    public void setEscalationReason(String escalationReason) { this.escalationReason = escalationReason; }

    public LocalDateTime getEscalatedAt() { return escalatedAt; }
    public void setEscalatedAt(LocalDateTime escalatedAt) { this.escalatedAt = escalatedAt; }

    public boolean isReviewed() { return reviewed; }
    public void setReviewed(boolean reviewed) { this.reviewed = reviewed; }

    public LocalDateTime getReviewedAt() { return reviewedAt; }
    public void setReviewedAt(LocalDateTime reviewedAt) { this.reviewedAt = reviewedAt; }
}
