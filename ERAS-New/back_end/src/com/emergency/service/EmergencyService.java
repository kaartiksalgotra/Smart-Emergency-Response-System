package com.emergency.service;

import com.emergency.model.Emergency;
import com.emergency.model.EmergencyEscalation;
import com.emergency.model.EmergencyStatusHistory;
import com.emergency.model.User;
import com.emergency.enums.EmergencyType;
import com.emergency.enums.PriorityLevel;
import com.emergency.enums.EmergencyStatus;
import com.emergency.storage.DepartmentStorage;
import com.emergency.storage.EmergencyStorage;
import com.emergency.util.InputValidator;

import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;

public class EmergencyService {

    public static final long ESCALATION_WAIT_MINUTES = 15;

    private EmergencyStorage emergencyStorage;
    private DepartmentStorage departmentStorage;

    public EmergencyService(EmergencyStorage emergencyStorage) {
        this(emergencyStorage, new DepartmentStorage());
    }

    public EmergencyService(EmergencyStorage emergencyStorage, DepartmentStorage departmentStorage) {
        this.emergencyStorage = emergencyStorage;
        this.departmentStorage = departmentStorage != null ? departmentStorage : new DepartmentStorage();
    }

    public Emergency reportEmergency(User user, EmergencyType type, PriorityLevel priority,
                                    String location, String desc, int affectedPeople) {
        if (user == null || type == null || priority == null) {
            throw new IllegalArgumentException("User, emergency type, and priority are required.");
        }
        if (!InputValidator.isValidName(location)) {
            throw new IllegalArgumentException("Invalid emergency location.");
        }
        if (!InputValidator.isValidDescription(desc)) {
            throw new IllegalArgumentException("Emergency description is required.");
        }
        if (!InputValidator.isValidAffectedPeople(affectedPeople)) {
            throw new IllegalArgumentException("Affected people must be at least 1.");
        }

        int departmentId = departmentStorage.getDepartmentIdForEmergencyType(type);
        if (departmentId <= 0) {
            throw new IllegalArgumentException("No service department configured for emergency type: " + type);
        }

        int emergencyId = emergencyStorage.generateEmergencyId();
        Emergency emergency = new Emergency(emergencyId, user.getUserId(), departmentId, type, priority, location, desc, affectedPeople);
        emergencyStorage.addEmergency(emergency);
        return emergency;
    }

    public boolean acceptEmergency(int emergencyId) {
        Emergency emergency = emergencyStorage.findEmergencyById(emergencyId);
        if (emergency == null || emergency.getStatus() != EmergencyStatus.REQUESTED) {
            return false;
        }
        emergency.setStatus(EmergencyStatus.ACCEPTED);
        return emergencyStorage.updateEmergency(emergency);
    }

    public boolean acceptEmergency(int emergencyId, int adminDepartmentId) {
        Emergency emergency = emergencyStorage.findEmergencyByIdAndDepartment(emergencyId, adminDepartmentId);
        if (emergency == null || emergency.getStatus() != EmergencyStatus.REQUESTED) {
            return false;
        }
        emergency.setStatus(EmergencyStatus.ACCEPTED);
        boolean updated = emergencyStorage.updateEmergency(emergency);
        if (updated) {
            emergencyStorage.markEscalationReviewedByEmergencyId(emergencyId, adminDepartmentId);
        }
        return updated;
    }

    public boolean rejectEmergency(int emergencyId) {
        Emergency emergency = emergencyStorage.findEmergencyById(emergencyId);
        if (emergency == null || emergency.getStatus() != EmergencyStatus.REQUESTED) {
            return false;
        }
        emergency.setStatus(EmergencyStatus.REJECTED);
        return emergencyStorage.updateEmergency(emergency);
    }

    public boolean rejectEmergency(int emergencyId, int adminDepartmentId) {
        Emergency emergency = emergencyStorage.findEmergencyByIdAndDepartment(emergencyId, adminDepartmentId);
        if (emergency == null || emergency.getStatus() != EmergencyStatus.REQUESTED) {
            return false;
        }
        emergency.setStatus(EmergencyStatus.REJECTED);
        boolean updated = emergencyStorage.updateEmergency(emergency);
        if (updated) {
            emergencyStorage.markEscalationReviewedByEmergencyId(emergencyId, adminDepartmentId);
        }
        return updated;
    }

    public ArrayList<Emergency> getRequestedEmergencies() {
        ArrayList<Emergency> list = new ArrayList<>();
        for (Emergency em : emergencyStorage.getAllEmergencies()) {
            if (em.getStatus() == EmergencyStatus.REQUESTED) list.add(em);
        }
        return list;
    }

    public ArrayList<Emergency> getRequestedEmergenciesByDepartment(int departmentId) {
        return emergencyStorage.getEmergenciesByDepartmentAndStatus(departmentId, EmergencyStatus.REQUESTED);
    }

    public ArrayList<Emergency> getAcceptedEmergencies() {
        ArrayList<Emergency> list = new ArrayList<>();
        for (Emergency em : emergencyStorage.getAllEmergencies()) {
            if (em.getStatus() == EmergencyStatus.ACCEPTED) list.add(em);
        }
        return list;
    }

    public ArrayList<Emergency> getAcceptedEmergenciesByDepartment(int departmentId) {
        return emergencyStorage.getEmergenciesByDepartmentAndStatus(departmentId, EmergencyStatus.ACCEPTED);
    }

    public Emergency getEmergencyById(int id) {
        return emergencyStorage.findEmergencyById(id);
    }

    public Emergency getEmergencyByIdForDepartment(int id, int departmentId) {
        return emergencyStorage.findEmergencyByIdAndDepartment(id, departmentId);
    }

    public ArrayList<Emergency> getAllEmergencies() {
        return emergencyStorage.getAllEmergencies();
    }

    public ArrayList<Emergency> getEmergenciesByDepartment(int departmentId) {
        return emergencyStorage.getEmergenciesByDepartmentId(departmentId);
    }

    public ArrayList<Emergency> getEmergenciesByUserId(int userId) {
        return emergencyStorage.getEmergenciesByUserId(userId);
    }

    public boolean updateEmergencyStatus(int emergencyId, EmergencyStatus status) {
        Emergency emergency = emergencyStorage.findEmergencyById(emergencyId);
        if (emergency == null || status == null) return false;
        if (emergency.getStatus() == status) return false;
        if (emergency.getStatus() == EmergencyStatus.RESOLVED ||
            emergency.getStatus() == EmergencyStatus.CANCELLED ||
            emergency.getStatus() == EmergencyStatus.REJECTED) {
            return false;
        }
        emergency.setStatus(status);
        return emergencyStorage.updateEmergency(emergency);
    }

    public boolean updateEmergencyStatus(int emergencyId, EmergencyStatus status, int adminDepartmentId) {
        Emergency emergency = emergencyStorage.findEmergencyByIdAndDepartment(emergencyId, adminDepartmentId);
        if (emergency == null || status == null) return false;
        if (emergency.getStatus() == status) return false;
        if (emergency.getStatus() == EmergencyStatus.RESOLVED ||
            emergency.getStatus() == EmergencyStatus.CANCELLED ||
            emergency.getStatus() == EmergencyStatus.REJECTED) {
            return false;
        }
        emergency.setStatus(status);
        boolean updated = emergencyStorage.updateEmergency(emergency);
        if (updated) {
            emergencyStorage.markEscalationReviewedByEmergencyId(emergencyId, adminDepartmentId);
        }
        return updated;
    }

    public String validateCancellation(int emergencyId, int userId) {
        Emergency emergency = emergencyStorage.findEmergencyById(emergencyId);
        if (emergency == null) {
            return "Emergency request #" + emergencyId + " was not found.";
        }
        if (emergency.getUserId() != userId) {
            return "Access denied. You may only cancel your own emergency requests.";
        }
        EmergencyStatus status = emergency.getStatus();
        if (status == EmergencyStatus.CANCELLED) {
            return "Emergency request #" + emergencyId + " is already cancelled.";
        }
        if (status == EmergencyStatus.RESOLVED) {
            return "Cannot cancel emergency request #" + emergencyId + " because it is already RESOLVED.";
        }
        if (status == EmergencyStatus.REJECTED) {
            return "Cannot cancel emergency request #" + emergencyId + " because it has already been REJECTED.";
        }
        if (status == EmergencyStatus.IN_PROGRESS) {
            return "Cannot cancel emergency request #" + emergencyId + " because response is already IN_PROGRESS.";
        }
        if (status == EmergencyStatus.ASSIGNED) {
            return "Cannot cancel emergency request #" + emergencyId + " because a response unit has already been dispatched.";
        }
        return null;
    }

    public boolean cancelEmergency(int emergencyId, int userId) {
        return cancelEmergency(emergencyId, userId, "Cancelled by citizen");
    }

    public boolean cancelEmergency(int emergencyId, int userId, String cancellationReason) {
        if (validateCancellation(emergencyId, userId) != null) {
            return false;
        }
        if (cancellationReason == null || cancellationReason.trim().isEmpty()) {
            return false;
        }
        Emergency emergency = emergencyStorage.findEmergencyById(emergencyId);
        if (emergency == null) return false;

        emergency.setStatus(EmergencyStatus.CANCELLED);
        emergency.setCancellationReason(cancellationReason.trim());
        emergency.setCancelledAt(LocalDateTime.now());
        return emergencyStorage.updateEmergency(emergency);
    }

    public ArrayList<Emergency> getCancelledEmergenciesByDepartment(int departmentId) {
        return emergencyStorage.getEmergenciesByDepartmentAndStatus(departmentId, EmergencyStatus.CANCELLED);
    }

    public String validateEdit(int emergencyId, int userId) {
        Emergency emergency = emergencyStorage.findEmergencyById(emergencyId);
        if (emergency == null) {
            return "Emergency request #" + emergencyId + " was not found.";
        }
        if (emergency.getUserId() != userId) {
            return "Access denied. You may only edit your own emergency requests.";
        }
        if (emergency.getStatus() != EmergencyStatus.REQUESTED) {
            return "Emergency request #" + emergencyId + " cannot be edited because its status is "
                    + emergency.getStatus() + ". Only REQUESTED emergencies can be corrected.";
        }
        return null;
    }

    public boolean editEmergencyRequest(int emergencyId, int userId, String location, String description, int affectedPeople) {
        if (validateEdit(emergencyId, userId) != null) {
            return false;
        }
        if (!InputValidator.isValidName(location)
                || !InputValidator.isValidDescription(description)
                || !InputValidator.isValidAffectedPeople(affectedPeople)) {
            return false;
        }
        return emergencyStorage.updateEmergencyDetails(
                emergencyId, userId, location.trim(), description.trim(), affectedPeople);
    }

    public long getRemainingMinutesForEscalation(Emergency emergency) {
        if (emergency == null || emergency.getCreatedAt() == null) {
            return ESCALATION_WAIT_MINUTES;
        }
        long elapsedSeconds = ChronoUnit.SECONDS.between(emergency.getCreatedAt(), LocalDateTime.now());
        long requiredSeconds = ESCALATION_WAIT_MINUTES * 60;
        if (elapsedSeconds >= requiredSeconds) {
            return 0;
        }
        long remainingSeconds = requiredSeconds - elapsedSeconds;
        return (remainingSeconds + 59) / 60;
    }

    public String validateEscalation(int emergencyId, int userId) {
        Emergency emergency = emergencyStorage.findEmergencyById(emergencyId);
        if (emergency == null) {
            return "Emergency request #" + emergencyId + " was not found.";
        }
        if (emergency.getUserId() != userId) {
            return "Access denied. You may only escalate your own emergency requests.";
        }
        EmergencyStatus status = emergency.getStatus();
        if (status == EmergencyStatus.RESOLVED || status == EmergencyStatus.REJECTED || status == EmergencyStatus.CANCELLED) {
            return "Cannot escalate emergency request #" + emergencyId + " because its status is already " + status + ".";
        }
        if (status == EmergencyStatus.ASSIGNED || status == EmergencyStatus.IN_PROGRESS) {
            return "Cannot escalate emergency request #" + emergencyId + " because it is already " + status
                    + ". Only requests awaiting attention (REQUESTED or ACCEPTED) can be escalated.";
        }
        if (emergencyStorage.hasEscalationForEmergency(emergencyId)) {
            return "Emergency request #" + emergencyId + " has already been escalated.";
        }
        long remainingMinutes = getRemainingMinutesForEscalation(emergency);
        if (remainingMinutes > 0) {
            return "Escalation is allowed after " + ESCALATION_WAIT_MINUTES
                    + " minute(s) without response. Please wait approximately " + remainingMinutes + " more minute(s).";
        }
        return null;
    }

    public EmergencyEscalation escalateEmergency(int emergencyId, int userId, String escalationReason) {
        if (validateEscalation(emergencyId, userId) != null) {
            return null;
        }
        if (escalationReason == null || escalationReason.trim().isEmpty()) {
            return null;
        }
        Emergency emergency = emergencyStorage.findEmergencyById(emergencyId);
        if (emergency == null) {
            return null;
        }
        int escId = emergencyStorage.generateEscalationId();
        EmergencyEscalation escalation = new EmergencyEscalation(
                escId,
                emergency.getEmergencyId(),
                userId,
                emergency.getDepartmentId(),
                escalationReason.trim(),
                LocalDateTime.now(),
                false,
                null
        );
        if (emergencyStorage.addEscalation(escalation)) {
            return escalation;
        }
        return null;
    }

    public EmergencyEscalation getEscalationByEmergencyId(int emergencyId) {
        return emergencyStorage.findEscalationByEmergencyId(emergencyId);
    }

    public ArrayList<EmergencyEscalation> getUnreviewedEscalationsByDepartment(int departmentId) {
        return emergencyStorage.getUnreviewedEscalationsByDepartment(departmentId);
    }

    public boolean markEscalationReviewed(int emergencyId, int departmentId) {
        Emergency em = emergencyStorage.findEmergencyByIdAndDepartment(emergencyId, departmentId);
        if (em == null) {
            return false;
        }
        return emergencyStorage.markEscalationReviewedByEmergencyId(emergencyId, departmentId);
    }

    public ArrayList<EmergencyStatusHistory> getStatusHistoryByEmergencyId(int emergencyId) {
        return emergencyStorage.getStatusHistoryByEmergencyId(emergencyId);
    }

    public ArrayList<EmergencyStatusHistory> getAllStatusHistory() {
        return emergencyStorage.getAllStatusHistory();
    }

    public ArrayList<EmergencyStatusHistory> getStatusHistoryByDepartment(int departmentId) {
        return emergencyStorage.getStatusHistoryByDepartmentId(departmentId);
    }
}
