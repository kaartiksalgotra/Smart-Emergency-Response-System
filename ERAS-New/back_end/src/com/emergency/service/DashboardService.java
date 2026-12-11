package com.emergency.service;

import com.emergency.model.Emergency;
import com.emergency.model.Resource;
import com.emergency.enums.EmergencyStatus;
import com.emergency.enums.ResourceStatus;
import com.emergency.storage.EmergencyStorage;
import com.emergency.storage.ResourceStorage;


public class DashboardService {

    private EmergencyStorage emergencyStorage;
    private ResourceStorage resourceStorage;

    public DashboardService(EmergencyStorage emergencyStorage, ResourceStorage resourceStorage) {
        this.emergencyStorage = emergencyStorage;
        this.resourceStorage = resourceStorage;
    }

    public int getTotalEmergencies() {
        return emergencyStorage.getAllEmergencies().size();
    }

    public int getTotalEmergencies(int departmentId) {
        return emergencyStorage.getEmergenciesByDepartmentId(departmentId).size();
    }

    public int getRequestedEmergencies() {
        return getEmergencyCountByStatus(EmergencyStatus.REQUESTED);
    }

    public int getRequestedEmergencies(int departmentId) {
        return getEmergencyCountByStatus(EmergencyStatus.REQUESTED, departmentId);
    }

    public int getAcceptedEmergencies() {
        return getEmergencyCountByStatus(EmergencyStatus.ACCEPTED);
    }

    public int getAcceptedEmergencies(int departmentId) {
        return getEmergencyCountByStatus(EmergencyStatus.ACCEPTED, departmentId);
    }

    public int getRejectedEmergencies() {
        return getEmergencyCountByStatus(EmergencyStatus.REJECTED);
    }

    public int getRejectedEmergencies(int departmentId) {
        return getEmergencyCountByStatus(EmergencyStatus.REJECTED, departmentId);
    }

    public int getAssignedEmergencies() {
        return getEmergencyCountByStatus(EmergencyStatus.ASSIGNED);
    }

    public int getAssignedEmergencies(int departmentId) {
        return getEmergencyCountByStatus(EmergencyStatus.ASSIGNED, departmentId);
    }

    public int getInProgressEmergencies() {
        return getEmergencyCountByStatus(EmergencyStatus.IN_PROGRESS);
    }

    public int getInProgressEmergencies(int departmentId) {
        return getEmergencyCountByStatus(EmergencyStatus.IN_PROGRESS, departmentId);
    }

    public int getResolvedEmergencies() {
        return getEmergencyCountByStatus(EmergencyStatus.RESOLVED);
    }

    public int getResolvedEmergencies(int departmentId) {
        return getEmergencyCountByStatus(EmergencyStatus.RESOLVED, departmentId);
    }

    public int getCancelledEmergencies() {
        return getEmergencyCountByStatus(EmergencyStatus.CANCELLED);
    }

    public int getCancelledEmergencies(int departmentId) {
        return getEmergencyCountByStatus(EmergencyStatus.CANCELLED, departmentId);
    }

    // Backward-compatible for pending counters
    public int getPendingEmergencies() {
        return getRequestedEmergencies() + getAcceptedEmergencies();
    }

    public int getPendingEmergencies(int departmentId) {
        return getRequestedEmergencies(departmentId) + getAcceptedEmergencies(departmentId);
    }

    private int getEmergencyCountByStatus(EmergencyStatus status) {
        int count = 0;
        for (Emergency em : emergencyStorage.getAllEmergencies()) {
            if (em.getStatus() == status)
                count++;
        }
        return count;
    }

    private int getEmergencyCountByStatus(EmergencyStatus status, int departmentId) {
        int count = 0;
        for (Emergency em : emergencyStorage.getEmergenciesByDepartmentId(departmentId)) {
            if (em.getStatus() == status)
                count++;
        }
        return count;
    }

    public int getTotalResources() {
        return resourceStorage.getAllResources().size();
    }

    public int getTotalResources(int departmentId) {
        return resourceStorage.getResourcesByDepartment(departmentId).size();
    }

    public int getAvailableResources() {
        return getResourceCountByStatus(ResourceStatus.AVAILABLE);
    }

    public int getAvailableResources(int departmentId) {
        return getResourceCountByStatus(ResourceStatus.AVAILABLE, departmentId);
    }

    public int getAllocatedResources() {
        return getResourceCountByStatus(ResourceStatus.ALLOCATED);
    }

    public int getAllocatedResources(int departmentId) {
        return getResourceCountByStatus(ResourceStatus.ALLOCATED, departmentId);
    }

    public int getUnavailableResources() {
        return getResourceCountByStatus(ResourceStatus.UNAVAILABLE);
    }

    public int getUnavailableResources(int departmentId) {
        return getResourceCountByStatus(ResourceStatus.UNAVAILABLE, departmentId);
    }

    private int getResourceCountByStatus(ResourceStatus status) {
        int count = 0;
        for (Resource res : resourceStorage.getAllResources()) {
            if (res.getResourceStatus() == status)
                count++;
        }
        return count;
    }

    private int getResourceCountByStatus(ResourceStatus status, int departmentId) {
        int count = 0;
        for (Resource res : resourceStorage.getResourcesByDepartment(departmentId)) {
            if (res.getResourceStatus() == status)
                count++;
        }
        return count;
    }
}
