package com.emergency.storage;

import com.emergency.enums.ResourceStatus;
import com.emergency.enums.ResourceType;
import com.emergency.model.Ambulance;
import com.emergency.model.FireTruck;
import com.emergency.model.RescueTeam;
import com.emergency.model.Resource;
import com.emergency.util.DatabaseConnection;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Types;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Storage class for managing emergency Resources via MySQL JDBC with in-memory
 * fallback.
 */
public final class ResourceStorage {

    private final List<Resource> memoryResources = Collections.synchronizedList(new ArrayList<>());
    private final DepartmentStorage departmentStorage;
    private int nextResourceId = 1;

    public ResourceStorage() {
        this(new DepartmentStorage());
    }

    public ResourceStorage(DepartmentStorage departmentStorage) {
        this.departmentStorage = departmentStorage != null ? departmentStorage : new DepartmentStorage();
        if (DatabaseConnection.isAvailable()) {
            seedDefaultResources();
        } else {
            seedMemoryResources();
        }
    }

    private void seedMemoryResources() {
        if (memoryResources.isEmpty()) {
            Resource r1 = new Ambulance(1, "City Ambulance Alpha", ResourceStatus.AVAILABLE, "108-1001", "City Center Hospital", 2);
            r1.setDepartmentId(DepartmentStorage.DEPT_AMBULANCE);
            Resource r2 = new Ambulance(2, "Metro Ambulance Beta", ResourceStatus.AVAILABLE, "108-1002", "Northside Medical Center", 2);
            r2.setDepartmentId(DepartmentStorage.DEPT_AMBULANCE);
            Resource r3 = new FireTruck(3, "Fire Engine 101", ResourceStatus.AVAILABLE, "101-2001", "Downtown Fire Station", 5000);
            r3.setDepartmentId(DepartmentStorage.DEPT_FIRE);
            Resource r4 = new FireTruck(4, "Heavy Water Tender 102", ResourceStatus.AVAILABLE, "101-2002", "East District Fire Post", 8000);
            r4.setDepartmentId(DepartmentStorage.DEPT_FIRE);
            Resource r5 = new RescueTeam(5, "Disaster Response Squad 1", ResourceStatus.AVAILABLE, "112-3001", "Central Emergency Hub", 8);
            r5.setDepartmentId(DepartmentStorage.DEPT_RESCUE);
            Resource r6 = new RescueTeam(6, "Rapid Rescue Unit 2", ResourceStatus.AVAILABLE, "112-3002", "South Rescue Station", 6);
            r6.setDepartmentId(DepartmentStorage.DEPT_RESCUE);

            memoryResources.add(r1);
            memoryResources.add(r2);
            memoryResources.add(r3);
            memoryResources.add(r4);
            memoryResources.add(r5);
            memoryResources.add(r6);
            nextResourceId = 7;
        }
    }

    public final void seedDefaultResources() {
        String countSql = "SELECT COUNT(*) FROM resources";
        try (Connection conn = DatabaseConnection.getConnection();
                PreparedStatement ps = conn.prepareStatement(countSql);
                ResultSet rs = ps.executeQuery()) {

            if (rs.next() && rs.getInt(1) == 0) {
                addResource(new Ambulance(0, "City Ambulance Alpha", ResourceStatus.AVAILABLE, "108-1001",
                        "City Center Hospital", 2));
                addResource(new Ambulance(0, "Metro Ambulance Beta", ResourceStatus.AVAILABLE, "108-1002",
                        "Northside Medical Center", 2));
                addResource(new FireTruck(0, "Fire Engine 101", ResourceStatus.AVAILABLE, "101-2001",
                        "Downtown Fire Station", 5000));
                addResource(new FireTruck(0, "Heavy Water Tender 102", ResourceStatus.AVAILABLE, "101-2002",
                        "East District Fire Post", 8000));
                addResource(new RescueTeam(0, "Disaster Response Squad 1", ResourceStatus.AVAILABLE, "112-3001",
                        "Central Emergency Hub", 8));
                addResource(new RescueTeam(0, "Rapid Rescue Unit 2", ResourceStatus.AVAILABLE, "112-3002",
                        "South Rescue Station", 6));
            }
        } catch (SQLException e) {
            System.err.println("Database unavailable for resources, switching to in-memory store: " + e.getMessage());
            seedMemoryResources();
        }
    }

    public synchronized int generateResourceId() {
        if (DatabaseConnection.isAvailable()) {
            String sql = "SELECT COALESCE(MAX(resource_id), 0) + 1 FROM resources";
            try (Connection conn = DatabaseConnection.getConnection();
                    PreparedStatement ps = conn.prepareStatement(sql);
                    ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return rs.getInt(1);
                }
            } catch (SQLException ignored) {
            }
        }
        return nextResourceId++;
    }

    public final synchronized void addResource(Resource resource) {
        if (resource == null)
            return;

        if (resource.getResourceId() <= 0) {
            resource.setResourceId(generateResourceId());
        }
        if (resource.getDepartmentId() <= 0) {
            resource.setDepartmentId(departmentStorage.getDepartmentIdForResourceType(resource.getResourceType()));
        }

        synchronized (memoryResources) {
            boolean exists = false;
            for (int i = 0; i < memoryResources.size(); i++) {
                if (memoryResources.get(i).getResourceId() == resource.getResourceId()) {
                    memoryResources.set(i, resource);
                    exists = true;
                    break;
                }
            }
            if (!exists) {
                memoryResources.add(resource);
            }
        }

        if (DatabaseConnection.isAvailable()) {
            String sql = "INSERT INTO resources (resource_name, resource_type, resource_status, contact_number, location, "
                    +
                    "patient_capacity, water_capacity, team_members, department_id) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)";
            try (Connection conn = DatabaseConnection.getConnection();
                    PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {

                ps.setString(1, resource.getResourceName());
                ps.setString(2, resource.getResourceType().name());
                ps.setString(3, resource.getResourceStatus().name());
                ps.setString(4, resource.getContactNumber());
                ps.setString(5, resource.getLocation());

                if (resource instanceof Ambulance) {
                    ps.setInt(6, ((Ambulance) resource).getPatientCapacity());
                    ps.setNull(7, Types.INTEGER);
                    ps.setNull(8, Types.INTEGER);
                } else if (resource instanceof FireTruck) {
                    ps.setNull(6, Types.INTEGER);
                    ps.setInt(7, ((FireTruck) resource).getWaterCapacity());
                    ps.setNull(8, Types.INTEGER);
                } else if (resource instanceof RescueTeam) {
                    ps.setNull(6, Types.INTEGER);
                    ps.setNull(7, Types.INTEGER);
                    ps.setInt(8, ((RescueTeam) resource).getTeamMembers());
                } else {
                    ps.setNull(6, Types.INTEGER);
                    ps.setNull(7, Types.INTEGER);
                    ps.setNull(8, Types.INTEGER);
                }
                if (resource.getDepartmentId() > 0) {
                    ps.setInt(9, resource.getDepartmentId());
                } else {
                    ps.setNull(9, Types.INTEGER);
                }

                ps.executeUpdate();
                try (ResultSet rs = ps.getGeneratedKeys()) {
                    if (rs.next()) {
                        resource.setResourceId(rs.getInt(1));
                    }
                }
            } catch (SQLException e) {
                System.err.println("Warning: Could not persist resource to database: " + e.getMessage());
            }
        }
    }

    public Resource findResourceById(int resourceId) {
        if (DatabaseConnection.isAvailable()) {
            String sql = "SELECT resource_id, resource_name, resource_type, resource_status, contact_number, location, "
                    + "patient_capacity, water_capacity, team_members, department_id FROM resources WHERE resource_id = ?";
            try (Connection conn = DatabaseConnection.getConnection();
                    PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setInt(1, resourceId);
                try (ResultSet rs = ps.executeQuery()) {
                    if (rs.next()) {
                        return mapResultSetToResource(rs);
                    }
                }
                return null;
            } catch (SQLException ignored) {
            }
        }

        synchronized (memoryResources) {
            for (Resource r : memoryResources) {
                if (r.getResourceId() == resourceId)
                    return r;
            }
        }
        return null;
    }

    public Resource findResourceByIdAndDepartment(int resourceId, int departmentId) {
        if (departmentId <= 0) return null;
        if (DatabaseConnection.isAvailable()) {
            String sql = "SELECT resource_id, resource_name, resource_type, resource_status, contact_number, location, "
                    + "patient_capacity, water_capacity, team_members, department_id FROM resources WHERE resource_id = ? AND department_id = ?";
            try (Connection conn = DatabaseConnection.getConnection();
                    PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setInt(1, resourceId);
                ps.setInt(2, departmentId);
                try (ResultSet rs = ps.executeQuery()) {
                    if (rs.next()) {
                        return mapResultSetToResource(rs);
                    }
                }
                return null;
            } catch (SQLException ignored) {
            }
        }

        synchronized (memoryResources) {
            for (Resource r : memoryResources) {
                if (r.getResourceId() == resourceId && r.getDepartmentId() == departmentId)
                    return r;
            }
        }
        return null;
    }

    public ArrayList<Resource> getAllResources() {
        if (DatabaseConnection.isAvailable()) {
            ArrayList<Resource> list = new ArrayList<>();
            String sql = "SELECT resource_id, resource_name, resource_type, resource_status, contact_number, location, "
                    + "patient_capacity, water_capacity, team_members, department_id FROM resources ORDER BY resource_id ASC";
            try (Connection conn = DatabaseConnection.getConnection();
                    PreparedStatement ps = conn.prepareStatement(sql);
                    ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    list.add(mapResultSetToResource(rs));
                }
                return list;
            } catch (SQLException ignored) {
            }
        }

        synchronized (memoryResources) {
            return new ArrayList<>(memoryResources);
        }
    }

    public ArrayList<Resource> getResourcesByDepartment(int departmentId) {
        if (departmentId <= 0) return new ArrayList<>();
        if (DatabaseConnection.isAvailable()) {
            ArrayList<Resource> list = new ArrayList<>();
            String sql = "SELECT resource_id, resource_name, resource_type, resource_status, contact_number, location, "
                    + "patient_capacity, water_capacity, team_members, department_id FROM resources WHERE department_id = ? ORDER BY resource_id ASC";
            try (Connection conn = DatabaseConnection.getConnection();
                    PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setInt(1, departmentId);
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        list.add(mapResultSetToResource(rs));
                    }
                }
                return list;
            } catch (SQLException ignored) {
            }
        }

        ArrayList<Resource> list = new ArrayList<>();
        synchronized (memoryResources) {
            for (Resource r : memoryResources) {
                if (r.getDepartmentId() == departmentId) {
                    list.add(r);
                }
            }
        }
        return list;
    }

    public ArrayList<Resource> getAvailableResources() {
        if (DatabaseConnection.isAvailable()) {
            ArrayList<Resource> list = new ArrayList<>();
            String sql = "SELECT resource_id, resource_name, resource_type, resource_status, contact_number, location, "
                    + "patient_capacity, water_capacity, team_members, department_id FROM resources WHERE resource_status = 'AVAILABLE' ORDER BY resource_id ASC";
            try (Connection conn = DatabaseConnection.getConnection();
                    PreparedStatement ps = conn.prepareStatement(sql);
                    ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    list.add(mapResultSetToResource(rs));
                }
                return list;
            } catch (SQLException ignored) {
            }
        }

        ArrayList<Resource> available = new ArrayList<>();
        synchronized (memoryResources) {
            for (Resource r : memoryResources) {
                if (r.getResourceStatus() == ResourceStatus.AVAILABLE) {
                    available.add(r);
                }
            }
        }
        return available;
    }

    public ArrayList<Resource> getAvailableResourcesByDepartment(int departmentId) {
        if (departmentId <= 0) return new ArrayList<>();
        if (DatabaseConnection.isAvailable()) {
            ArrayList<Resource> list = new ArrayList<>();
            String sql = "SELECT resource_id, resource_name, resource_type, resource_status, contact_number, location, "
                    + "patient_capacity, water_capacity, team_members, department_id FROM resources "
                    + "WHERE resource_status = 'AVAILABLE' AND department_id = ? ORDER BY resource_id ASC";
            try (Connection conn = DatabaseConnection.getConnection();
                    PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setInt(1, departmentId);
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        list.add(mapResultSetToResource(rs));
                    }
                }
                return list;
            } catch (SQLException ignored) {
            }
        }

        ArrayList<Resource> available = new ArrayList<>();
        synchronized (memoryResources) {
            for (Resource r : memoryResources) {
                if (r.getResourceStatus() == ResourceStatus.AVAILABLE && r.getDepartmentId() == departmentId) {
                    available.add(r);
                }
            }
        }
        return available;
    }

    public synchronized boolean updateResource(Resource updatedResource) {
        if (updatedResource == null)
            return false;

        if (updatedResource.getDepartmentId() <= 0) {
            updatedResource.setDepartmentId(departmentStorage.getDepartmentIdForResourceType(updatedResource.getResourceType()));
        }

        boolean updatedInMemory = false;
        synchronized (memoryResources) {
            for (int i = 0; i < memoryResources.size(); i++) {
                if (memoryResources.get(i).getResourceId() == updatedResource.getResourceId()) {
                    memoryResources.set(i, updatedResource);
                    updatedInMemory = true;
                    break;
                }
            }
        }

        if (DatabaseConnection.isAvailable()) {
            String sql = "UPDATE resources SET resource_name = ?, resource_type = ?, resource_status = ?, contact_number = ?, "
                    +
                    "location = ?, patient_capacity = ?, water_capacity = ?, team_members = ?, department_id = ? WHERE resource_id = ?";
            try (Connection conn = DatabaseConnection.getConnection();
                    PreparedStatement ps = conn.prepareStatement(sql)) {

                ps.setString(1, updatedResource.getResourceName());
                ps.setString(2, updatedResource.getResourceType().name());
                ps.setString(3, updatedResource.getResourceStatus().name());
                ps.setString(4, updatedResource.getContactNumber());
                ps.setString(5, updatedResource.getLocation());

                if (updatedResource instanceof Ambulance) {
                    ps.setInt(6, ((Ambulance) updatedResource).getPatientCapacity());
                    ps.setNull(7, Types.INTEGER);
                    ps.setNull(8, Types.INTEGER);
                } else if (updatedResource instanceof FireTruck) {
                    ps.setNull(6, Types.INTEGER);
                    ps.setInt(7, ((FireTruck) updatedResource).getWaterCapacity());
                    ps.setNull(8, Types.INTEGER);
                } else if (updatedResource instanceof RescueTeam) {
                    ps.setNull(6, Types.INTEGER);
                    ps.setNull(7, Types.INTEGER);
                    ps.setInt(8, ((RescueTeam) updatedResource).getTeamMembers());
                } else {
                    ps.setNull(6, Types.INTEGER);
                    ps.setNull(7, Types.INTEGER);
                    ps.setNull(8, Types.INTEGER);
                }

                if (updatedResource.getDepartmentId() > 0) {
                    ps.setInt(9, updatedResource.getDepartmentId());
                } else {
                    ps.setNull(9, Types.INTEGER);
                }
                ps.setInt(10, updatedResource.getResourceId());
                return ps.executeUpdate() > 0;
            } catch (SQLException ignored) {
            }
        }
        return updatedInMemory;
    }

    public synchronized boolean removeResource(int resourceId) {
        boolean removedFromMemory = false;
        synchronized (memoryResources) {
            removedFromMemory = memoryResources.removeIf(r -> r.getResourceId() == resourceId);
        }

        if (DatabaseConnection.isAvailable()) {
            String sql = "DELETE FROM resources WHERE resource_id = ?";
            try (Connection conn = DatabaseConnection.getConnection();
                    PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setInt(1, resourceId);
                return ps.executeUpdate() > 0;
            } catch (SQLException ignored) {
            }
        }
        return removedFromMemory;
    }

    private Resource mapResultSetToResource(ResultSet rs) throws SQLException {
        int id = rs.getInt("resource_id");
        String name = rs.getString("resource_name");
        String typeStr = rs.getString("resource_type");
        ResourceType type = ResourceType.valueOf(typeStr);
        String statusStr = rs.getString("resource_status");
        ResourceStatus status = ResourceStatus.valueOf(statusStr);
        String contact = rs.getString("contact_number");
        String location = rs.getString("location");
        int deptId = rs.getInt("department_id");
        if (deptId <= 0) {
            deptId = departmentStorage.getDepartmentIdForResourceType(type);
        }

        Resource res;
        if (type == ResourceType.AMBULANCE) {
            int capacity = rs.getInt("patient_capacity");
            res = new Ambulance(id, name, status, contact, location, capacity);
        } else if (type == ResourceType.FIRE_TRUCK) {
            int water = rs.getInt("water_capacity");
            res = new FireTruck(id, name, status, contact, location, water);
        } else {
            int members = rs.getInt("team_members");
            res = new RescueTeam(id, name, status, contact, location, members);
        }
        res.setDepartmentId(deptId);
        return res;
    }
}
