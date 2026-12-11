
package com.emergency.service;

import com.emergency.model.Resource;
import com.emergency.enums.ResourceStatus;
import com.emergency.storage.DepartmentStorage;
import com.emergency.storage.ResourceStorage;
import com.emergency.util.InputValidator;

import java.util.ArrayList;

public class ResourceService {

    private ResourceStorage resourceStorage;
    private DepartmentStorage departmentStorage;

    public ResourceService(ResourceStorage resourceStorage) {
        this(resourceStorage, new DepartmentStorage());
    }

    public ResourceService(ResourceStorage resourceStorage, DepartmentStorage departmentStorage) {
        this.resourceStorage = resourceStorage;
        this.departmentStorage = departmentStorage != null ? departmentStorage : new DepartmentStorage();
    }

    public void addResource(Resource resource) {

        if (resource == null) {
            throw new IllegalArgumentException("Resource details cannot be empty.");
        }

        if (!InputValidator.isValidName(resource.getResourceName())) {
            throw new IllegalArgumentException("Invalid resource name. Please enter a valid unit name.");
        }

        if (!InputValidator.isValidPhone(resource.getContactNumber())) {
            throw new IllegalArgumentException("Invalid contact number. Please enter a valid phone number.");
        }

        if (!InputValidator.isValidName(resource.getLocation())) {
            throw new IllegalArgumentException("Invalid resource location. Please enter a valid base station.");
        }

        if (resource.getResourceType() == null) {
            throw new IllegalArgumentException("Resource type is required.");
        }

        int expectedDeptId = departmentStorage.getDepartmentIdForResourceType(resource.getResourceType());
        if (resource.getDepartmentId() <= 0) {
            resource.setDepartmentId(expectedDeptId);
        } else if (resource.getDepartmentId() != expectedDeptId) {
            throw new IllegalArgumentException("Resource type does not belong to the assigned department.");
        }

        int resourceId = resourceStorage.generateResourceId();

        resource.setResourceId(resourceId);
        resource.setResourceStatus(ResourceStatus.AVAILABLE);

        resourceStorage.addResource(resource);
    }

    public void addResourceForDepartment(Resource resource, int adminDepartmentId) {
        if (resource == null) {
            throw new IllegalArgumentException("Resource cannot be empty");
        }
        if (!departmentStorage.requiresPhysicalResource(adminDepartmentId)) {
            throw new IllegalArgumentException("This department is assistance-based and does not manage physical fleet resources.");
        }
        int expectedDeptId = departmentStorage.getDepartmentIdForResourceType(resource.getResourceType());
        if (expectedDeptId != adminDepartmentId) {
            throw new IllegalArgumentException("Access denied: You can only add resources for your own department.");
        }
        resource.setDepartmentId(adminDepartmentId);
        addResource(resource);
    }

    public Resource getResourceById(int resourceId) {
        return resourceStorage.findResourceById(resourceId);
    }

    public Resource getResourceByIdForDepartment(int resourceId, int departmentId) {
        return resourceStorage.findResourceByIdAndDepartment(resourceId, departmentId);
    }

    public ArrayList<Resource> getAllResources() {
        return resourceStorage.getAllResources();
    }

    public ArrayList<Resource> getResourcesByDepartment(int departmentId) {
        return resourceStorage.getResourcesByDepartment(departmentId);
    }

    public ArrayList<Resource> getAvailableResources() {
        return resourceStorage.getAvailableResources();
    }

    public ArrayList<Resource> getAvailableResourcesByDepartment(int departmentId) {
        return resourceStorage.getAvailableResourcesByDepartment(departmentId);
    }

    public boolean updateResource(Resource updatedResource) {
        if (updatedResource == null) {
            return false;
        }
        Resource existingResource = resourceStorage.findResourceById(updatedResource.getResourceId());
        if (existingResource == null) {
            return false;
        }
        return validateAndUpdate(updatedResource, existingResource);
    }

    public boolean updateResource(Resource updatedResource, int adminDepartmentId) {
        if (updatedResource == null) {
            return false;
        }
        Resource existingResource = resourceStorage.findResourceByIdAndDepartment(
                updatedResource.getResourceId(), adminDepartmentId);
        if (existingResource == null) {
            return false;
        }
        updatedResource.setDepartmentId(adminDepartmentId);
        return validateAndUpdate(updatedResource, existingResource);
    }

    private boolean validateAndUpdate(Resource updatedResource, Resource existingResource) {
        if (!InputValidator.isValidName(updatedResource.getResourceName())) {
            return false;
        }

        if (!InputValidator.isValidPhone(updatedResource.getContactNumber())) {
            return false;
        }

        if (!InputValidator.isValidName(updatedResource.getLocation())) {
            return false;
        }

        if (updatedResource.getResourceType() != existingResource.getResourceType()) {
            return false;
        }

        if (updatedResource.getResourceStatus() == null) {
            return false;
        }

        if (existingResource.getResourceStatus() == ResourceStatus.ALLOCATED
                && updatedResource.getResourceStatus() != ResourceStatus.ALLOCATED) {
            return false;
        }

        return resourceStorage.updateResource(updatedResource);
    }

    public boolean removeResource(int resourceId) {
        Resource resource = resourceStorage.findResourceById(resourceId);
        if (resource == null || resource.getResourceStatus() == ResourceStatus.ALLOCATED) {
            return false;
        }
        return resourceStorage.removeResource(resourceId);
    }

    public boolean removeResource(int resourceId, int adminDepartmentId) {
        Resource resource = resourceStorage.findResourceByIdAndDepartment(resourceId, adminDepartmentId);
        if (resource == null || resource.getResourceStatus() == ResourceStatus.ALLOCATED) {
            return false;
        }
        return resourceStorage.removeResource(resourceId);
    }
}
