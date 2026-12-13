package com.emergency.service;

import com.emergency.enums.EmergencyType;
import com.emergency.enums.ResourceType;
import com.emergency.model.ServiceDepartment;
import com.emergency.storage.DepartmentStorage;

import java.util.ArrayList;

/**
 * Service class for managing service departments, admin department assignments,
 * and emergency-to-department routing.
 */
public class DepartmentService {

    private final DepartmentStorage departmentStorage;

    public DepartmentService(DepartmentStorage departmentStorage) {
        this.departmentStorage = departmentStorage;
    }

    public ArrayList<ServiceDepartment> getAllDepartments() {
        return departmentStorage.getAllDepartments();
    }

    public ServiceDepartment getDepartmentById(int departmentId) {
        return departmentStorage.findDepartmentById(departmentId);
    }

    public ServiceDepartment getDepartmentForEmergencyType(EmergencyType type) {
        return departmentStorage.getDepartmentForEmergencyType(type);
    }

    public int getDepartmentIdForEmergencyType(EmergencyType type) {
        return departmentStorage.getDepartmentIdForEmergencyType(type);
    }

    public int getDepartmentIdForResourceType(ResourceType type) {
        return departmentStorage.getDepartmentIdForResourceType(type);
    }

    public ResourceType getResourceTypeForDepartment(int departmentId) {
        return departmentStorage.getResourceTypeForDepartment(departmentId);
    }

    public ResourceType getRequiredResourceTypeForEmergency(EmergencyType type) {
        return departmentStorage.getRequiredResourceTypeForEmergency(type);
    }

    public boolean requiresPhysicalResource(int departmentId) {
        return departmentStorage.requiresPhysicalResource(departmentId);
    }

    public boolean assignAdminToDepartment(int userId, int departmentId) {
        return departmentStorage.assignAdminToDepartment(userId, departmentId);
    }

    public ServiceDepartment getDepartmentForAdmin(int userId) {
        return departmentStorage.getDepartmentByAdminUserId(userId);
    }

    public ArrayList<Integer> getAdminUserIdsByDepartment(int departmentId) {
        return departmentStorage.getAdminUserIdsByDepartment(departmentId);
    }
}
