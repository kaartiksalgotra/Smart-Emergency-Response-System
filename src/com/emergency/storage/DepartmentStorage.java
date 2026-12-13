package com.emergency.storage;

import com.emergency.enums.EmergencyType;
import com.emergency.enums.ResourceType;
import com.emergency.model.ServiceDepartment;
import com.emergency.util.DatabaseConnection;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Storage class for managing Service Departments, Admin Department Assignments,
 * and Emergency-to-Department routing mappings via MySQL JDBC with in-memory fallback.
 */
public final class DepartmentStorage {

    public static final int DEPT_AMBULANCE = 1;
    public static final int DEPT_FIRE = 2;
    public static final int DEPT_RESCUE = 3;
    public static final int DEPT_POLICE = 4;
    public static final int DEPT_WOMEN_HELPLINE = 5;
    public static final int DEPT_SENIOR_CITIZEN_HELPLINE = 6;

    private final List<ServiceDepartment> memoryDepartments = Collections.synchronizedList(new ArrayList<>());
    private final Map<Integer, Integer> memoryAdminAssignments = Collections.synchronizedMap(new HashMap<>());
    private final Map<EmergencyType, Integer> memoryEmergencyDeptMap = Collections.synchronizedMap(new HashMap<>());
    private final Map<EmergencyType, ResourceType> memoryEmergencyResourceMap = Collections.synchronizedMap(new HashMap<>());

    public DepartmentStorage() {
        initMemoryDefaults();
        if (DatabaseConnection.isAvailable()) {
            seedDefaultDepartmentsAndMappings();
        }
    }

    private void initMemoryDefaults() {
        synchronized (memoryDepartments) {
            if (memoryDepartments.isEmpty()) {
                memoryDepartments.add(new ServiceDepartment(
                        DEPT_AMBULANCE,
                        "AMBULANCE_SERVICE",
                        "Hospital / Ambulance Service",
                        "Handles medical emergencies and ambulance dispatch",
                        true
                ));
                memoryDepartments.add(new ServiceDepartment(
                        DEPT_FIRE,
                        "FIRE_DEPARTMENT",
                        "Fire Department",
                        "Handles fire emergencies and fire truck dispatch",
                        true
                ));
                memoryDepartments.add(new ServiceDepartment(
                        DEPT_RESCUE,
                        "RESCUE_TEAM",
                        "Rescue Team",
                        "Handles rescue operations, disasters, and general emergencies",
                        true
                ));
                memoryDepartments.add(new ServiceDepartment(
                        DEPT_POLICE,
                        "POLICE_DEPARTMENT",
                        "Police Department",
                        "Handles police assistance and law enforcement requests",
                        false
                ));
                memoryDepartments.add(new ServiceDepartment(
                        DEPT_WOMEN_HELPLINE,
                        "WOMEN_HELPLINE",
                        "Women Helpline",
                        "Handles confidential women safety and helpline assistance requests",
                        false
                ));
                memoryDepartments.add(new ServiceDepartment(
                        DEPT_SENIOR_CITIZEN_HELPLINE,
                        "SENIOR_CITIZEN_HELPLINE",
                        "Senior Citizen Helpline",
                        "Handles senior citizen assistance and welfare emergency requests",
                        false
                ));
            }
        }

        synchronized (memoryEmergencyDeptMap) {
            memoryEmergencyDeptMap.put(EmergencyType.MEDICAL, DEPT_AMBULANCE);
            memoryEmergencyDeptMap.put(EmergencyType.FIRE, DEPT_FIRE);
            memoryEmergencyDeptMap.put(EmergencyType.RESCUE, DEPT_RESCUE);
            memoryEmergencyDeptMap.put(EmergencyType.OTHER, DEPT_RESCUE);
            memoryEmergencyDeptMap.put(EmergencyType.POLICE, DEPT_POLICE);
            memoryEmergencyDeptMap.put(EmergencyType.WOMEN_HELPLINE, DEPT_WOMEN_HELPLINE);
            memoryEmergencyDeptMap.put(EmergencyType.SENIOR_CITIZEN_HELPLINE, DEPT_SENIOR_CITIZEN_HELPLINE);
        }

        synchronized (memoryEmergencyResourceMap) {
            memoryEmergencyResourceMap.put(EmergencyType.MEDICAL, ResourceType.AMBULANCE);
            memoryEmergencyResourceMap.put(EmergencyType.FIRE, ResourceType.FIRE_TRUCK);
            memoryEmergencyResourceMap.put(EmergencyType.RESCUE, ResourceType.RESCUE_TEAM);
            memoryEmergencyResourceMap.put(EmergencyType.OTHER, ResourceType.RESCUE_TEAM);
            memoryEmergencyResourceMap.put(EmergencyType.POLICE, null);
            memoryEmergencyResourceMap.put(EmergencyType.WOMEN_HELPLINE, null);
            memoryEmergencyResourceMap.put(EmergencyType.SENIOR_CITIZEN_HELPLINE, null);
        }
    }

    public final void seedDefaultDepartmentsAndMappings() {
        String insertDeptSql = "INSERT IGNORE INTO service_departments (department_id, department_code, department_name, description, requires_resource) VALUES (?, ?, ?, ?, ?)";
        String insertMapSql = "INSERT IGNORE INTO emergency_department_mapping (emergency_type, department_id, required_resource_type) VALUES (?, ?, ?)";
        try (Connection conn = DatabaseConnection.getConnection()) {
            try (PreparedStatement ps = conn.prepareStatement(insertDeptSql)) {
                for (ServiceDepartment d : memoryDepartments) {
                    ps.setInt(1, d.getDepartmentId());
                    ps.setString(2, d.getDepartmentCode());
                    ps.setString(3, d.getDepartmentName());
                    ps.setString(4, d.getDescription());
                    ps.setBoolean(5, d.isRequiresResource());
                    ps.addBatch();
                }
                ps.executeBatch();
            }
            
            try (PreparedStatement psMap = conn.prepareStatement(insertMapSql)) {
                for (EmergencyType type : EmergencyType.values()) {
                    Integer deptId = memoryEmergencyDeptMap.get(type);
                    ResourceType resType = memoryEmergencyResourceMap.get(type);
                    if (deptId != null) {
                        psMap.setString(1, type.name());
                        psMap.setInt(2, deptId);
                        if (resType != null) {
                            psMap.setString(3, resType.name());
                        } else {
                            psMap.setNull(3, java.sql.Types.VARCHAR);
                        }
                        psMap.addBatch();
                    }
                }
                psMap.executeBatch();
            }
        } catch (SQLException e) {
            System.err.println("Warning: Could not seed departments in database, using in-memory defaults: " + e.getMessage());
        }
    }

    public ArrayList<ServiceDepartment> getAllDepartments() {
        if (DatabaseConnection.isAvailable()) {
            ArrayList<ServiceDepartment> list = new ArrayList<>();
            String sql = "SELECT department_id, department_code, department_name, description, requires_resource " +
                         "FROM service_departments ORDER BY department_id ASC";
            try (Connection conn = DatabaseConnection.getConnection();
                 PreparedStatement ps = conn.prepareStatement(sql);
                 ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    list.add(mapResultSetToDepartment(rs));
                }
                if (!list.isEmpty()) {
                    return list;
                }
            } catch (SQLException ignored) {}
        }

        synchronized (memoryDepartments) {
            return new ArrayList<>(memoryDepartments);
        }
    }

    public ServiceDepartment findDepartmentById(int departmentId) {
        if (departmentId <= 0) return null;

        if (DatabaseConnection.isAvailable()) {
            String sql = "SELECT department_id, department_code, department_name, description, requires_resource " +
                         "FROM service_departments WHERE department_id = ?";
            try (Connection conn = DatabaseConnection.getConnection();
                 PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setInt(1, departmentId);
                try (ResultSet rs = ps.executeQuery()) {
                    if (rs.next()) {
                        return mapResultSetToDepartment(rs);
                    }
                }
            } catch (SQLException ignored) {}
        }

        synchronized (memoryDepartments) {
            for (ServiceDepartment d : memoryDepartments) {
                if (d.getDepartmentId() == departmentId) {
                    return d;
                }
            }
        }
        return null;
    }

    public ServiceDepartment findDepartmentByCode(String code) {
        if (code == null || code.trim().isEmpty()) return null;

        if (DatabaseConnection.isAvailable()) {
            String sql = "SELECT department_id, department_code, department_name, description, requires_resource " +
                         "FROM service_departments WHERE LOWER(department_code) = LOWER(?)";
            try (Connection conn = DatabaseConnection.getConnection();
                 PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setString(1, code.trim());
                try (ResultSet rs = ps.executeQuery()) {
                    if (rs.next()) {
                        return mapResultSetToDepartment(rs);
                    }
                }
            } catch (SQLException ignored) {}
        }

        synchronized (memoryDepartments) {
            for (ServiceDepartment d : memoryDepartments) {
                if (d.getDepartmentCode().equalsIgnoreCase(code.trim())) {
                    return d;
                }
            }
        }
        return null;
    }

    public ServiceDepartment getDepartmentForEmergencyType(EmergencyType type) {
        if (type == null) return null;

        if (DatabaseConnection.isAvailable()) {
            String sql = "SELECT d.department_id, d.department_code, d.department_name, d.description, d.requires_resource " +
                         "FROM emergency_department_mapping m " +
                         "INNER JOIN service_departments d ON m.department_id = d.department_id " +
                         "WHERE m.emergency_type = ?";
            try (Connection conn = DatabaseConnection.getConnection();
                 PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setString(1, type.name());
                try (ResultSet rs = ps.executeQuery()) {
                    if (rs.next()) {
                        return mapResultSetToDepartment(rs);
                    }
                }
            } catch (SQLException ignored) {}
        }

        Integer deptId = memoryEmergencyDeptMap.get(type);
        if (deptId != null) {
            return findDepartmentById(deptId);
        }
        return null;
    }

    public int getDepartmentIdForEmergencyType(EmergencyType type) {
        ServiceDepartment dept = getDepartmentForEmergencyType(type);
        return dept != null ? dept.getDepartmentId() : 0;
    }

    public boolean requiresPhysicalResource(int departmentId) {
        ServiceDepartment dept = findDepartmentById(departmentId);
        return dept != null && dept.isRequiresResource();
    }

    public ResourceType getRequiredResourceTypeForEmergency(EmergencyType type) {
        if (type == null) return null;

        if (DatabaseConnection.isAvailable()) {
            String sql = "SELECT required_resource_type FROM emergency_department_mapping WHERE emergency_type = ?";
            try (Connection conn = DatabaseConnection.getConnection();
                 PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setString(1, type.name());
                try (ResultSet rs = ps.executeQuery()) {
                    if (rs.next()) {
                        String val = rs.getString("required_resource_type");
                        if (val == null || val.trim().isEmpty()) {
                            return null;
                        }
                        return ResourceType.valueOf(val.trim());
                    }
                }
            } catch (SQLException ignored) {}
        }

        return memoryEmergencyResourceMap.get(type);
    }

    public int getDepartmentIdForResourceType(ResourceType resourceType) {
        if (resourceType == null) return 0;

        if (DatabaseConnection.isAvailable()) {
            String sql = "SELECT DISTINCT department_id FROM emergency_department_mapping " +
                         "WHERE required_resource_type = ? LIMIT 1";
            try (Connection conn = DatabaseConnection.getConnection();
                 PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setString(1, resourceType.name());
                try (ResultSet rs = ps.executeQuery()) {
                    if (rs.next()) {
                        return rs.getInt("department_id");
                    }
                }
            } catch (SQLException ignored) {}
        }

        if (resourceType == ResourceType.AMBULANCE) return DEPT_AMBULANCE;
        if (resourceType == ResourceType.FIRE_TRUCK) return DEPT_FIRE;
        if (resourceType == ResourceType.RESCUE_TEAM) return DEPT_RESCUE;
        return 0;
    }

    public ResourceType getResourceTypeForDepartment(int departmentId) {
        if (departmentId <= 0) return null;

        if (DatabaseConnection.isAvailable()) {
            String sql = "SELECT DISTINCT required_resource_type FROM emergency_department_mapping " +
                         "WHERE department_id = ? AND required_resource_type IS NOT NULL LIMIT 1";
            try (Connection conn = DatabaseConnection.getConnection();
                 PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setInt(1, departmentId);
                try (ResultSet rs = ps.executeQuery()) {
                    if (rs.next()) {
                        String val = rs.getString("required_resource_type");
                        if (val != null && !val.trim().isEmpty()) {
                            return ResourceType.valueOf(val.trim());
                        }
                    }
                    return null;
                }
            } catch (SQLException ignored) {}
        }

        if (departmentId == DEPT_AMBULANCE) return ResourceType.AMBULANCE;
        if (departmentId == DEPT_FIRE) return ResourceType.FIRE_TRUCK;
        if (departmentId == DEPT_RESCUE) return ResourceType.RESCUE_TEAM;
        return null;
    }

    public synchronized boolean assignAdminToDepartment(int userId, int departmentId) {
        if (userId <= 0 || findDepartmentById(departmentId) == null) {
            return false;
        }

        memoryAdminAssignments.put(userId, departmentId);

        if (DatabaseConnection.isAvailable()) {
            String sql = "INSERT INTO admin_service_assignments (user_id, department_id, assigned_at) VALUES (?, ?, ?) " +
                         "ON DUPLICATE KEY UPDATE department_id = VALUES(department_id), assigned_at = VALUES(assigned_at)";
            try (Connection conn = DatabaseConnection.getConnection();
                 PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setInt(1, userId);
                ps.setInt(2, departmentId);
                ps.setTimestamp(3, Timestamp.valueOf(LocalDateTime.now()));
                return ps.executeUpdate() > 0;
            } catch (SQLException e) {
                System.err.println("Warning: Could not persist admin department assignment: " + e.getMessage());
            }
        }
        return true;
    }

    public int getDepartmentIdByAdminUserId(int userId) {
        if (userId <= 0) return 0;

        if (DatabaseConnection.isAvailable()) {
            String sql = "SELECT department_id FROM admin_service_assignments WHERE user_id = ?";
            try (Connection conn = DatabaseConnection.getConnection();
                 PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setInt(1, userId);
                try (ResultSet rs = ps.executeQuery()) {
                    if (rs.next()) {
                        int deptId = rs.getInt("department_id");
                        memoryAdminAssignments.put(userId, deptId);
                        return deptId;
                    }
                }
            } catch (SQLException ignored) {}
        }

        Integer deptId = memoryAdminAssignments.get(userId);
        return deptId != null ? deptId : 0;
    }

    public ServiceDepartment getDepartmentByAdminUserId(int userId) {
        int deptId = getDepartmentIdByAdminUserId(userId);
        return deptId > 0 ? findDepartmentById(deptId) : null;
    }

    public ArrayList<Integer> getAdminUserIdsByDepartment(int departmentId) {
        ArrayList<Integer> adminIds = new ArrayList<>();
        if (departmentId <= 0) return adminIds;

        if (DatabaseConnection.isAvailable()) {
            String sql = "SELECT a.user_id FROM admin_service_assignments a " +
                         "INNER JOIN users u ON a.user_id = u.user_id " +
                         "WHERE a.department_id = ? AND u.role = 'ADMIN' " +
                         "ORDER BY a.user_id ASC";
            try (Connection conn = DatabaseConnection.getConnection();
                 PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setInt(1, departmentId);
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        adminIds.add(rs.getInt("user_id"));
                    }
                }
                return adminIds;
            } catch (SQLException ignored) {}
        }

        synchronized (memoryAdminAssignments) {
            for (Map.Entry<Integer, Integer> entry : memoryAdminAssignments.entrySet()) {
                if (entry.getValue() != null && entry.getValue() == departmentId) {
                    adminIds.add(entry.getKey());
                }
            }
        }
        return adminIds;
    }

    private ServiceDepartment mapResultSetToDepartment(ResultSet rs) throws SQLException {
        int id = rs.getInt("department_id");
        String code = rs.getString("department_code");
        String name = rs.getString("department_name");
        String desc = rs.getString("description");
        boolean requiresRes = rs.getBoolean("requires_resource");
        return new ServiceDepartment(id, code, name, desc, requiresRes);
    }
}
