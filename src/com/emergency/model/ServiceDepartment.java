package com.emergency.model;

/**
 * Model representing an emergency service department (e.g. Hospital / Ambulance Service, Fire Department, Rescue Team).
 */
public class ServiceDepartment {

    private int departmentId;
    private String departmentCode;
    private String departmentName;
    private String description;
    private boolean requiresResource;

    public ServiceDepartment(int departmentId, String departmentCode, String departmentName, String description) {
        this(departmentId, departmentCode, departmentName, description, true);
    }

    public ServiceDepartment(int departmentId, String departmentCode, String departmentName,
                             String description, boolean requiresResource) {
        this.departmentId = departmentId;
        this.departmentCode = departmentCode;
        this.departmentName = departmentName;
        this.description = description;
        this.requiresResource = requiresResource;
    }

    public int getDepartmentId() {
        return departmentId;
    }

    public void setDepartmentId(int departmentId) {
        this.departmentId = departmentId;
    }

    public String getDepartmentCode() {
        return departmentCode;
    }

    public void setDepartmentCode(String departmentCode) {
        this.departmentCode = departmentCode;
    }

    public String getDepartmentName() {
        return departmentName;
    }

    public void setDepartmentName(String departmentName) {
        this.departmentName = departmentName;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public boolean isRequiresResource() {
        return requiresResource;
    }

    public void setRequiresResource(boolean requiresResource) {
        this.requiresResource = requiresResource;
    }

    @Override
    public String toString() {
        return departmentName + " (" + departmentCode + ")";
    }
}
