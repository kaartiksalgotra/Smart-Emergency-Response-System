package com.emergency.service;

import com.emergency.model.Emergency;
import com.emergency.model.Resource;
import com.emergency.model.Allocation;
import com.emergency.enums.EmergencyType;
import com.emergency.enums.EmergencyStatus;
import com.emergency.enums.ResourceType;
import com.emergency.enums.ResourceStatus;
import com.emergency.storage.EmergencyStorage;
import com.emergency.storage.ResourceStorage;
import com.emergency.storage.AllocationStorage;
import com.emergency.storage.DepartmentStorage;

import java.util.ArrayList;

/**
 * Service for allocating resources to ACCEPTED emergency requests.
 */
public class AllocationService {

    private EmergencyStorage emergencyStorage;
    private ResourceStorage resourceStorage;
    private AllocationStorage allocationStorage;
    private DepartmentStorage departmentStorage;

    public AllocationService(EmergencyStorage emergencyStorage,
                             ResourceStorage resourceStorage,
                             AllocationStorage allocationStorage) {
        this(emergencyStorage, resourceStorage, allocationStorage, new DepartmentStorage());
    }

    public AllocationService(EmergencyStorage emergencyStorage,
                             ResourceStorage resourceStorage,
                             AllocationStorage allocationStorage,
                             DepartmentStorage departmentStorage) {
        this.emergencyStorage = emergencyStorage;
        this.resourceStorage = resourceStorage;
        this.allocationStorage = allocationStorage;
        this.departmentStorage = departmentStorage != null ? departmentStorage : new DepartmentStorage();
    }

    public synchronized boolean allocateResource(int emergencyId) {
        Emergency emergency = emergencyStorage.findEmergencyById(emergencyId);
        if (emergency == null || emergency.getStatus() != EmergencyStatus.ACCEPTED) {
            return false;
        }

        if (hasActiveAllocation(emergencyId)) {
            return false;
        }

        if (!departmentStorage.requiresPhysicalResource(emergency.getDepartmentId())) {
            return false;
        }

        ResourceType requiredType = getRequiredResourceType(emergency.getEmergencyType());
        if (requiredType == null) return false;

        ArrayList<Resource> resources = resourceStorage.getAvailableResourcesByDepartment(emergency.getDepartmentId());
        for (Resource resource : resources) {
            if (resource.getResourceType() == requiredType
                    && resource.getDepartmentId() == emergency.getDepartmentId()) {
                assignResource(emergency, resource);
                return true;
            }
        }
        return false;
    }

    public synchronized boolean allocateResource(int emergencyId, int adminDepartmentId) {
        Emergency emergency = emergencyStorage.findEmergencyByIdAndDepartment(emergencyId, adminDepartmentId);
        if (emergency == null || emergency.getStatus() != EmergencyStatus.ACCEPTED) {
            return false;
        }

        if (hasActiveAllocation(emergencyId)) {
            return false;
        }

        if (!departmentStorage.requiresPhysicalResource(adminDepartmentId)) {
            return false;
        }

        ResourceType requiredType = getRequiredResourceType(emergency.getEmergencyType());
        if (requiredType == null) return false;

        ArrayList<Resource> resources = resourceStorage.getAvailableResourcesByDepartment(adminDepartmentId);
        for (Resource resource : resources) {
            if (resource.getResourceType() == requiredType && resource.getDepartmentId() == adminDepartmentId) {
                assignResource(emergency, resource);
                return true;
            }
        }
        return false;
    }

    public synchronized boolean manualAllocation(int emergencyId, int resourceId) {
        Emergency emergency = emergencyStorage.findEmergencyById(emergencyId);
        Resource resource = resourceStorage.findResourceById(resourceId);

        if (emergency == null || resource == null) return false;
        if (emergency.getStatus() != EmergencyStatus.ACCEPTED) return false;
        if (resource.getResourceStatus() != ResourceStatus.AVAILABLE) return false;
        if (resource.getDepartmentId() != emergency.getDepartmentId()) return false;
        if (hasActiveAllocation(emergencyId)) return false;
        if (!departmentStorage.requiresPhysicalResource(emergency.getDepartmentId())) return false;

        ResourceType requiredType = getRequiredResourceType(emergency.getEmergencyType());
        if (requiredType == null || resource.getResourceType() != requiredType) {
            return false;
        }

        assignResource(emergency, resource);
        return true;
    }

    public synchronized boolean manualAllocation(int emergencyId, int resourceId, int adminDepartmentId) {
        Emergency emergency = emergencyStorage.findEmergencyByIdAndDepartment(emergencyId, adminDepartmentId);
        Resource resource = resourceStorage.findResourceByIdAndDepartment(resourceId, adminDepartmentId);

        if (emergency == null || resource == null) return false;
        if (emergency.getStatus() != EmergencyStatus.ACCEPTED) return false;
        if (resource.getResourceStatus() != ResourceStatus.AVAILABLE) return false;
        if (hasActiveAllocation(emergencyId)) return false;
        if (!departmentStorage.requiresPhysicalResource(adminDepartmentId)) return false;

        ResourceType requiredType = getRequiredResourceType(emergency.getEmergencyType());
        if (requiredType == null || resource.getResourceType() != requiredType) {
            return false;
        }

        assignResource(emergency, resource);
        return true;
    }

    private boolean hasActiveAllocation(int emergencyId) {
        ArrayList<Allocation> allocations = allocationStorage.getAllocationsByEmergencyId(emergencyId);
        for (Allocation alloc : allocations) {
            if (alloc.isActive()) return true;
        }
        return false;
    }

    private void assignResource(Emergency emergency, Resource resource) {
        int allocationId = allocationStorage.generateAllocationId();
        Allocation allocation = new Allocation(allocationId, emergency.getEmergencyId(), resource.getResourceId());
        allocationStorage.addAllocation(allocation);

        resource.setResourceStatus(ResourceStatus.ALLOCATED);
        resourceStorage.updateResource(resource);

        emergency.setStatus(EmergencyStatus.ASSIGNED);
        emergencyStorage.updateEmergency(emergency);
    }

    public ResourceType getRequiredResourceType(EmergencyType emergencyType) {
        return departmentStorage.getRequiredResourceTypeForEmergency(emergencyType);
    }

    public synchronized boolean releaseResource(int emergencyId) {
        ArrayList<Allocation> allocations = allocationStorage.getAllocationsByEmergencyId(emergencyId);
        for (Allocation allocation : allocations) {
            if (allocation.isActive()) {
                Resource resource = resourceStorage.findResourceById(allocation.getResourceId());
                if (resource != null) {
                    resource.setResourceStatus(ResourceStatus.AVAILABLE);
                    resourceStorage.updateResource(resource);
                }
                allocation.releaseAllocation();
                allocationStorage.updateAllocation(allocation);
                return true;
            }
        }
        return false;
    }

    public synchronized boolean releaseResource(int emergencyId, int adminDepartmentId) {
        Emergency emergency = emergencyStorage.findEmergencyByIdAndDepartment(emergencyId, adminDepartmentId);
        if (emergency == null) {
            return false;
        }
        return releaseResource(emergencyId);
    }

    public ArrayList<Allocation> getAllAllocations() { return allocationStorage.getAllAllocations(); }
    public ArrayList<Allocation> getActiveAllocations() { return allocationStorage.getActiveAllocations(); }
    public ArrayList<Allocation> getActiveAllocationsByDepartment(int departmentId) {
        return allocationStorage.getActiveAllocationsByDepartment(departmentId, emergencyStorage);
    }
}
