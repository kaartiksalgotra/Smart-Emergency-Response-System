package com.emergency.model;

import com.emergency.enums.EmergencyType;
import com.emergency.enums.PriorityLevel;
import com.emergency.enums.EmergencyStatus;

import java.time.LocalDateTime;

/**
 * Model representing an emergency incident request.
 */
public class Emergency {

    private int emergencyId;
    private int userId;
    private int departmentId;
    private EmergencyType emergencyType;
    private PriorityLevel priority;
    private String location;
    private String description;
    private int affectedPeople;
    private EmergencyStatus status;
    private String cancellationReason;
    private LocalDateTime cancelledAt;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    public Emergency(int emergencyId, int userId, EmergencyType emergencyType,
                     PriorityLevel priority, String location, String description,
                     int affectedPeople) {
        this(emergencyId, userId, 0, emergencyType, priority, location, description, affectedPeople);
    }

    public Emergency(int emergencyId, int userId, int departmentId, EmergencyType emergencyType,
                     PriorityLevel priority, String location, String description,
                     int affectedPeople) {

        this.emergencyId = emergencyId;
        this.userId = userId;
        this.departmentId = departmentId;
        this.emergencyType = emergencyType;
        this.priority = priority;
        this.location = location;
        this.description = description;
        this.affectedPeople = affectedPeople;
        this.status = EmergencyStatus.REQUESTED; // Initially set to REQUESTED
        this.createdAt = LocalDateTime.now();
        this.updatedAt = LocalDateTime.now();
    }

    public Emergency(int emergencyId, int userId, EmergencyType emergencyType,
                     PriorityLevel priority, String location, String description,
                     int affectedPeople, EmergencyStatus status,
                     LocalDateTime createdAt, LocalDateTime updatedAt) {
        this(emergencyId, userId, 0, emergencyType, priority, location, description,
                affectedPeople, status, createdAt, updatedAt);
    }

    public Emergency(int emergencyId, int userId, int departmentId, EmergencyType emergencyType,
                     PriorityLevel priority, String location, String description,
                     int affectedPeople, EmergencyStatus status,
                     LocalDateTime createdAt, LocalDateTime updatedAt) {
        this(emergencyId, userId, departmentId, emergencyType, priority, location, description,
                affectedPeople, status, null, null, createdAt, updatedAt);
    }

    public Emergency(int emergencyId, int userId, int departmentId, EmergencyType emergencyType,
                     PriorityLevel priority, String location, String description,
                     int affectedPeople, EmergencyStatus status,
                     String cancellationReason, LocalDateTime cancelledAt,
                     LocalDateTime createdAt, LocalDateTime updatedAt) {

        this.emergencyId = emergencyId;
        this.userId = userId;
        this.departmentId = departmentId;
        this.emergencyType = emergencyType;
        this.priority = priority;
        this.location = location;
        this.description = description;
        this.affectedPeople = affectedPeople;
        this.status = status;
        this.cancellationReason = cancellationReason;
        this.cancelledAt = cancelledAt;
        this.createdAt = createdAt;
        this.updatedAt = updatedAt;
    }

    public int getEmergencyId() { return emergencyId; }
    public void setEmergencyId(int emergencyId) { this.emergencyId = emergencyId; }

    public int getUserId() { return userId; }
    public void setUserId(int userId) { this.userId = userId; }

    public int getDepartmentId() { return departmentId; }
    public void setDepartmentId(int departmentId) {
        this.departmentId = departmentId;
        this.updatedAt = LocalDateTime.now();
    }

    public EmergencyType getEmergencyType() { return emergencyType; }
    public void setEmergencyType(EmergencyType emergencyType) {
        this.emergencyType = emergencyType;
        this.updatedAt = LocalDateTime.now();
    }

    public PriorityLevel getPriority() { return priority; }
    public void setPriority(PriorityLevel priority) {
        this.priority = priority;
        this.updatedAt = LocalDateTime.now();
    }

    public String getLocation() { return location; }
    public void setLocation(String location) {
        this.location = location;
        this.updatedAt = LocalDateTime.now();
    }

    public String getDescription() { return description; }
    public void setDescription(String description) {
        this.description = description;
        this.updatedAt = LocalDateTime.now();
    }

    public int getAffectedPeople() { return affectedPeople; }
    public void setAffectedPeople(int affectedPeople) {
        this.affectedPeople = affectedPeople;
        this.updatedAt = LocalDateTime.now();
    }

    public EmergencyStatus getStatus() { return status; }
    public void setStatus(EmergencyStatus status) {
        this.status = status;
        this.updatedAt = LocalDateTime.now();
    }

    public String getCancellationReason() { return cancellationReason; }
    public void setCancellationReason(String cancellationReason) {
        this.cancellationReason = cancellationReason;
        this.updatedAt = LocalDateTime.now();
    }

    public LocalDateTime getCancelledAt() { return cancelledAt; }
    public void setCancelledAt(LocalDateTime cancelledAt) {
        this.cancelledAt = cancelledAt;
    }

    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }

    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        Emergency emergency = (Emergency) o;
        return emergencyId == emergency.emergencyId;
    }

    @Override
    public int hashCode() {
        return Integer.hashCode(emergencyId);
    }
}
