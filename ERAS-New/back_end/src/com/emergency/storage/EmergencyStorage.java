package com.emergency.storage;

import com.emergency.enums.EmergencyStatus;
import com.emergency.enums.EmergencyType;
import com.emergency.enums.PriorityLevel;
import com.emergency.model.Emergency;
import com.emergency.model.EmergencyEscalation;
import com.emergency.model.EmergencyStatusHistory;
import com.emergency.util.DatabaseConnection;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Storage class for managing Emergencies and Status History via MySQL JDBC with in-memory fallback.
 */
public class EmergencyStorage {

    private static final String EMERGENCY_COLUMNS =
            "emergency_id, user_id, department_id, emergency_type, priority, location, description, " +
            "affected_people, status, cancellation_reason, cancelled_at, created_at, updated_at";

    private final List<Emergency> memoryEmergencies = Collections.synchronizedList(new ArrayList<>());
    private final List<EmergencyStatusHistory> memoryHistory = Collections.synchronizedList(new ArrayList<>());
    private final List<EmergencyEscalation> memoryEscalations = Collections.synchronizedList(new ArrayList<>());
    private int nextEmergencyId = 1;
    private int nextHistoryId = 1;
    private int nextEscalationId = 1;

    public EmergencyStorage() {
        // Ready for database or in-memory operation
    }

    public synchronized int generateEmergencyId() {
        if (DatabaseConnection.isAvailable()) {
            String sql = "SELECT COALESCE(GREATEST(" +
                         "(SELECT COALESCE(MAX(emergency_id), 0) FROM emergencies), " +
                         "(SELECT COALESCE(MAX(emergency_id), 0) FROM emergency_status_history)" +
                         "), 0) + 1";
            try (Connection conn = DatabaseConnection.getConnection();
                 PreparedStatement ps = conn.prepareStatement(sql);
                 ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    int dbNext = rs.getInt(1);
                    int assigned = Math.max(dbNext, nextEmergencyId);
                    nextEmergencyId = assigned + 1;
                    return assigned;
                }
            } catch (SQLException ignored) {}
        }
        return nextEmergencyId++;
    }

    public synchronized void addEmergency(Emergency emergency) {
        if (emergency == null) return;

        if (emergency.getEmergencyId() <= 0) {
            emergency.setEmergencyId(generateEmergencyId());
        }

        // Clean up any stale or orphaned status history for this emergency ID in memory
        synchronized (memoryHistory) {
            memoryHistory.removeIf(h -> h.getEmergencyId() == emergency.getEmergencyId());
        }

        synchronized (memoryEmergencies) {
            boolean exists = false;
            for (int i = 0; i < memoryEmergencies.size(); i++) {
                if (memoryEmergencies.get(i).getEmergencyId() == emergency.getEmergencyId()) {
                    memoryEmergencies.set(i, emergency);
                    exists = true;
                    break;
                }
            }
            if (!exists) {
                memoryEmergencies.add(0, emergency); // Most recent first
            }
            if (emergency.getEmergencyId() >= nextEmergencyId) {
                nextEmergencyId = emergency.getEmergencyId() + 1;
            }
        }

        if (DatabaseConnection.isAvailable()) {
            try (Connection conn = DatabaseConnection.getConnection()) {
                // Delete any stale orphaned history for this ID in MySQL
                try (PreparedStatement psDel = conn.prepareStatement("DELETE FROM emergency_status_history WHERE emergency_id = ?")) {
                    psDel.setInt(1, emergency.getEmergencyId());
                    psDel.executeUpdate();
                } catch (SQLException ignored) {}

                String sql = "INSERT INTO emergencies (emergency_id, user_id, department_id, emergency_type, priority, location, description, affected_people, status, cancellation_reason, cancelled_at, created_at, updated_at) " +
                             "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)";
                try (PreparedStatement ps = conn.prepareStatement(sql)) {
                    ps.setInt(1, emergency.getEmergencyId());
                    ps.setInt(2, emergency.getUserId());
                    if (emergency.getDepartmentId() > 0) {
                        ps.setInt(3, emergency.getDepartmentId());
                    } else {
                        ps.setNull(3, java.sql.Types.INTEGER);
                    }
                    ps.setString(4, emergency.getEmergencyType().name());
                    ps.setString(5, emergency.getPriority().name());
                    ps.setString(6, emergency.getLocation());
                    ps.setString(7, emergency.getDescription());
                    ps.setInt(8, emergency.getAffectedPeople());
                    ps.setString(9, emergency.getStatus().name());
                    if (emergency.getCancellationReason() != null) {
                        ps.setString(10, emergency.getCancellationReason());
                    } else {
                        ps.setNull(10, java.sql.Types.VARCHAR);
                    }
                    if (emergency.getCancelledAt() != null) {
                        ps.setTimestamp(11, Timestamp.valueOf(emergency.getCancelledAt()));
                    } else {
                        ps.setNull(11, java.sql.Types.TIMESTAMP);
                    }
                    ps.setTimestamp(12, Timestamp.valueOf(emergency.getCreatedAt()));
                    ps.setTimestamp(13, Timestamp.valueOf(emergency.getUpdatedAt()));

                    ps.executeUpdate();
                }
            } catch (SQLException e) {
                System.err.println("Warning: Could not persist emergency to database: " + e.getMessage());
            }
        }
    }

    public Emergency findEmergencyById(int emergencyId) {
        if (DatabaseConnection.isAvailable()) {
            String sql = "SELECT " + EMERGENCY_COLUMNS + " FROM emergencies WHERE emergency_id = ?";
            try (Connection conn = DatabaseConnection.getConnection();
                 PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setInt(1, emergencyId);
                try (ResultSet rs = ps.executeQuery()) {
                    if (rs.next()) {
                        return mapResultSetToEmergency(rs);
                    }
                }
                return null;
            } catch (SQLException ignored) {}
        }

        synchronized (memoryEmergencies) {
            for (Emergency em : memoryEmergencies) {
                if (em.getEmergencyId() == emergencyId) {
                    return copyEmergency(em);
                }
            }
        }
        return null;
    }

    public Emergency findEmergencyByIdAndDepartment(int emergencyId, int departmentId) {
        if (departmentId <= 0) return null;
        if (DatabaseConnection.isAvailable()) {
            String sql = "SELECT " + EMERGENCY_COLUMNS + " FROM emergencies WHERE emergency_id = ? AND department_id = ?";
            try (Connection conn = DatabaseConnection.getConnection();
                 PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setInt(1, emergencyId);
                ps.setInt(2, departmentId);
                try (ResultSet rs = ps.executeQuery()) {
                    if (rs.next()) {
                        return mapResultSetToEmergency(rs);
                    }
                }
                return null;
            } catch (SQLException ignored) {}
        }

        synchronized (memoryEmergencies) {
            for (Emergency em : memoryEmergencies) {
                if (em.getEmergencyId() == emergencyId && em.getDepartmentId() == departmentId) {
                    return copyEmergency(em);
                }
            }
        }
        return null;
    }

    public ArrayList<Emergency> getAllEmergencies() {
        if (DatabaseConnection.isAvailable()) {
            ArrayList<Emergency> list = new ArrayList<>();
            String sql = "SELECT " + EMERGENCY_COLUMNS + " FROM emergencies ORDER BY emergency_id DESC";
            try (Connection conn = DatabaseConnection.getConnection();
                 PreparedStatement ps = conn.prepareStatement(sql);
                 ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    list.add(mapResultSetToEmergency(rs));
                }
                return list;
            } catch (SQLException ignored) {}
        }

        synchronized (memoryEmergencies) {
            ArrayList<Emergency> copy = new ArrayList<>();
            for (Emergency em : memoryEmergencies) {
                copy.add(copyEmergency(em));
            }
            return copy;
        }
    }

    public ArrayList<Emergency> getEmergenciesByDepartmentId(int departmentId) {
        if (departmentId <= 0) return new ArrayList<>();
        if (DatabaseConnection.isAvailable()) {
            ArrayList<Emergency> list = new ArrayList<>();
            String sql = "SELECT " + EMERGENCY_COLUMNS + " FROM emergencies WHERE department_id = ? ORDER BY emergency_id DESC";
            try (Connection conn = DatabaseConnection.getConnection();
                 PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setInt(1, departmentId);
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        list.add(mapResultSetToEmergency(rs));
                    }
                }
                return list;
            } catch (SQLException ignored) {}
        }

        ArrayList<Emergency> list = new ArrayList<>();
        synchronized (memoryEmergencies) {
            for (Emergency em : memoryEmergencies) {
                if (em.getDepartmentId() == departmentId) {
                    list.add(copyEmergency(em));
                }
            }
        }
        return list;
    }

    public ArrayList<Emergency> getEmergenciesByDepartmentAndStatus(int departmentId, EmergencyStatus status) {
        if (departmentId <= 0 || status == null) return new ArrayList<>();
        if (DatabaseConnection.isAvailable()) {
            ArrayList<Emergency> list = new ArrayList<>();
            String sql = "SELECT " + EMERGENCY_COLUMNS + " FROM emergencies WHERE department_id = ? AND status = ? ORDER BY emergency_id DESC";
            try (Connection conn = DatabaseConnection.getConnection();
                 PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setInt(1, departmentId);
                ps.setString(2, status.name());
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        list.add(mapResultSetToEmergency(rs));
                    }
                }
                return list;
            } catch (SQLException ignored) {}
        }

        ArrayList<Emergency> list = new ArrayList<>();
        synchronized (memoryEmergencies) {
            for (Emergency em : memoryEmergencies) {
                if (em.getDepartmentId() == departmentId && em.getStatus() == status) {
                    list.add(copyEmergency(em));
                }
            }
        }
        return list;
    }

    public ArrayList<Emergency> getEmergenciesByUserId(int userId) {
        if (DatabaseConnection.isAvailable()) {
            ArrayList<Emergency> list = new ArrayList<>();
            String sql = "SELECT " + EMERGENCY_COLUMNS + " FROM emergencies WHERE user_id = ? ORDER BY emergency_id DESC";
            try (Connection conn = DatabaseConnection.getConnection();
                 PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setInt(1, userId);
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        list.add(mapResultSetToEmergency(rs));
                    }
                }
                return list;
            } catch (SQLException ignored) {}
        }

        ArrayList<Emergency> list = new ArrayList<>();
        synchronized (memoryEmergencies) {
            for (Emergency em : memoryEmergencies) {
                if (em.getUserId() == userId) {
                    list.add(copyEmergency(em));
                }
            }
        }
        return list;
    }

    public synchronized boolean updateEmergency(Emergency updatedEmergency) {
        if (updatedEmergency == null) return false;

        boolean updatedInMemory = false;
        EmergencyStatus previousStatus = null;

        synchronized (memoryEmergencies) {
            for (int i = 0; i < memoryEmergencies.size(); i++) {
                Emergency current = memoryEmergencies.get(i);
                if (current.getEmergencyId() == updatedEmergency.getEmergencyId()) {
                    previousStatus = current.getStatus();
                    memoryEmergencies.set(i, updatedEmergency);
                    updatedInMemory = true;
                    break;
                }
            }
        }

        if (DatabaseConnection.isAvailable()) {
            String selectStatusSql = "SELECT status FROM emergencies WHERE emergency_id = ?";
                String updateSql = "UPDATE emergencies SET department_id = ?, emergency_type = ?, priority = ?, location = ?, description = ?, " +
                                   "affected_people = ?, status = ?, cancellation_reason = ?, cancelled_at = ?, updated_at = ? WHERE emergency_id = ?";

                try (Connection conn = DatabaseConnection.getConnection()) {
                    conn.setAutoCommit(false);

                    EmergencyStatus dbPrev = null;
                    try (PreparedStatement psSelect = conn.prepareStatement(selectStatusSql)) {
                        psSelect.setInt(1, updatedEmergency.getEmergencyId());
                        try (ResultSet rs = psSelect.executeQuery()) {
                            if (rs.next()) {
                                dbPrev = EmergencyStatus.valueOf(rs.getString("status"));
                            }
                        }
                    }

                    int rowsUpdated = 0;
                    Timestamp now = Timestamp.valueOf(LocalDateTime.now());
                    try (PreparedStatement psUpdate = conn.prepareStatement(updateSql)) {
                        if (updatedEmergency.getDepartmentId() > 0) {
                            psUpdate.setInt(1, updatedEmergency.getDepartmentId());
                        } else {
                            psUpdate.setNull(1, java.sql.Types.INTEGER);
                        }
                        psUpdate.setString(2, updatedEmergency.getEmergencyType().name());
                        psUpdate.setString(3, updatedEmergency.getPriority().name());
                        psUpdate.setString(4, updatedEmergency.getLocation());
                        psUpdate.setString(5, updatedEmergency.getDescription());
                        psUpdate.setInt(6, updatedEmergency.getAffectedPeople());
                        psUpdate.setString(7, updatedEmergency.getStatus().name());
                        if (updatedEmergency.getCancellationReason() != null) {
                            psUpdate.setString(8, updatedEmergency.getCancellationReason());
                        } else {
                            psUpdate.setNull(8, java.sql.Types.VARCHAR);
                        }
                        if (updatedEmergency.getCancelledAt() != null) {
                            psUpdate.setTimestamp(9, Timestamp.valueOf(updatedEmergency.getCancelledAt()));
                        } else {
                            psUpdate.setNull(9, java.sql.Types.TIMESTAMP);
                        }
                        psUpdate.setTimestamp(10, now);
                        psUpdate.setInt(11, updatedEmergency.getEmergencyId());
                        rowsUpdated = psUpdate.executeUpdate();
                    }

                conn.commit();

                if (dbPrev != null) {
                    previousStatus = dbPrev;
                }
                if (rowsUpdated > 0) {
                    updatedInMemory = true;
                }
            } catch (SQLException ignored) {}
        }

        if (previousStatus != null && previousStatus != updatedEmergency.getStatus()) {
            recordStatusChange(updatedEmergency.getEmergencyId(), previousStatus, updatedEmergency.getStatus());
        }

        return updatedInMemory;
    }

    public synchronized boolean recordStatusChange(int emergencyId, EmergencyStatus previousStatus, EmergencyStatus newStatus) {
        if (previousStatus == null || newStatus == null || previousStatus == newStatus) return false;

        // Prevent duplicate transition logs in memory
        synchronized (memoryHistory) {
            for (int i = memoryHistory.size() - 1; i >= 0; i--) {
                EmergencyStatusHistory h = memoryHistory.get(i);
                if (h.getEmergencyId() == emergencyId) {
                    if (h.getPreviousStatus() == previousStatus && h.getNewStatus() == newStatus) {
                        return false;
                    }
                    break;
                }
            }
            int histId = nextHistoryId++;
            EmergencyStatusHistory entry = new EmergencyStatusHistory(histId, emergencyId, previousStatus, newStatus, LocalDateTime.now());
            memoryHistory.add(entry);
        }

        if (DatabaseConnection.isAvailable()) {
            String checkSql = "SELECT previous_status, new_status FROM emergency_status_history WHERE emergency_id = ? ORDER BY changed_at DESC, history_id DESC LIMIT 1";
            String sql = "INSERT INTO emergency_status_history (emergency_id, previous_status, new_status, changed_at) VALUES (?, ?, ?, ?)";
            try (Connection conn = DatabaseConnection.getConnection()) {
                try (PreparedStatement psCheck = conn.prepareStatement(checkSql)) {
                    psCheck.setInt(1, emergencyId);
                    try (ResultSet rs = psCheck.executeQuery()) {
                        if (rs.next()) {
                            String p = rs.getString("previous_status");
                            String n = rs.getString("new_status");
                            if (previousStatus.name().equals(p) && newStatus.name().equals(n)) {
                                return true;
                            }
                        }
                    }
                }
                try (PreparedStatement ps = conn.prepareStatement(sql)) {
                    ps.setInt(1, emergencyId);
                    ps.setString(2, previousStatus.name());
                    ps.setString(3, newStatus.name());
                    ps.setTimestamp(4, Timestamp.valueOf(LocalDateTime.now()));
                    return ps.executeUpdate() > 0;
                }
            } catch (SQLException ignored) {}
        }
        return true;
    }

    public ArrayList<EmergencyStatusHistory> getStatusHistoryByEmergencyId(int emergencyId) {
        ArrayList<EmergencyStatusHistory> history = new ArrayList<>();
        if (DatabaseConnection.isAvailable()) {
            String sql = "SELECT h.history_id, h.emergency_id, h.previous_status, h.new_status, h.changed_at " +
                         "FROM emergency_status_history h " +
                         "INNER JOIN emergencies e ON h.emergency_id = e.emergency_id " +
                         "WHERE h.emergency_id = ? ORDER BY h.changed_at ASC, h.history_id ASC";
            try (Connection conn = DatabaseConnection.getConnection();
                 PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setInt(1, emergencyId);
                try (ResultSet rs = ps.executeQuery()) {
                    EmergencyStatus lastPrev = null;
                    EmergencyStatus lastNext = null;
                    while (rs.next()) {
                        int hid = rs.getInt("history_id");
                        int eid = rs.getInt("emergency_id");
                        EmergencyStatus prev = EmergencyStatus.valueOf(rs.getString("previous_status"));
                        EmergencyStatus next = EmergencyStatus.valueOf(rs.getString("new_status"));
                        Timestamp ts = rs.getTimestamp("changed_at");
                        LocalDateTime changedAt = ts != null ? ts.toLocalDateTime() : LocalDateTime.now();

                        if (prev == lastPrev && next == lastNext) {
                            continue;
                        }
                        lastPrev = prev;
                        lastNext = next;

                        history.add(new EmergencyStatusHistory(hid, eid, prev, next, changedAt));
                    }
                }
                if (!history.isEmpty()) return history;
            } catch (SQLException ignored) {}
        }

        boolean emergencyExists = false;
        synchronized (memoryEmergencies) {
            for (Emergency em : memoryEmergencies) {
                if (em.getEmergencyId() == emergencyId) {
                    emergencyExists = true;
                    break;
                }
            }
        }
        if (!emergencyExists) {
            return history;
        }

        synchronized (memoryHistory) {
            EmergencyStatus lastPrev = null;
            EmergencyStatus lastNext = null;
            for (EmergencyStatusHistory h : memoryHistory) {
                if (h.getEmergencyId() == emergencyId) {
                    if (h.getPreviousStatus() == lastPrev && h.getNewStatus() == lastNext) {
                        continue;
                    }
                    lastPrev = h.getPreviousStatus();
                    lastNext = h.getNewStatus();
                    history.add(h);
                }
            }
        }
        return history;
    }

    public ArrayList<EmergencyStatusHistory> getAllStatusHistory() {
        ArrayList<EmergencyStatusHistory> history = new ArrayList<>();
        if (DatabaseConnection.isAvailable()) {
            String sql = "SELECT h.history_id, h.emergency_id, h.previous_status, h.new_status, h.changed_at " +
                         "FROM emergency_status_history h " +
                         "INNER JOIN emergencies e ON h.emergency_id = e.emergency_id " +
                         "ORDER BY h.changed_at DESC, h.history_id DESC";
            try (Connection conn = DatabaseConnection.getConnection();
                 PreparedStatement ps = conn.prepareStatement(sql);
                 ResultSet rs = ps.executeQuery()) {
                int lastEid = -1;
                EmergencyStatus lastPrev = null;
                EmergencyStatus lastNext = null;
                while (rs.next()) {
                    int hid = rs.getInt("history_id");
                    int eid = rs.getInt("emergency_id");
                    EmergencyStatus prev = EmergencyStatus.valueOf(rs.getString("previous_status"));
                    EmergencyStatus next = EmergencyStatus.valueOf(rs.getString("new_status"));
                    Timestamp ts = rs.getTimestamp("changed_at");
                    LocalDateTime changedAt = ts != null ? ts.toLocalDateTime() : LocalDateTime.now();

                    if (eid == lastEid && prev == lastPrev && next == lastNext) {
                        continue;
                    }
                    lastEid = eid;
                    lastPrev = prev;
                    lastNext = next;

                    history.add(new EmergencyStatusHistory(hid, eid, prev, next, changedAt));
                }
                if (!history.isEmpty()) return history;
            } catch (SQLException ignored) {}
        }

        java.util.Set<Integer> activeEmergencyIds = new java.util.HashSet<>();
        synchronized (memoryEmergencies) {
            for (Emergency em : memoryEmergencies) {
                activeEmergencyIds.add(em.getEmergencyId());
            }
        }

        synchronized (memoryHistory) {
            int lastEid = -1;
            EmergencyStatus lastPrev = null;
            EmergencyStatus lastNext = null;
            for (EmergencyStatusHistory h : memoryHistory) {
                if (!activeEmergencyIds.contains(h.getEmergencyId())) {
                    continue;
                }
                if (h.getEmergencyId() == lastEid && h.getPreviousStatus() == lastPrev && h.getNewStatus() == lastNext) {
                    continue;
                }
                lastEid = h.getEmergencyId();
                lastPrev = h.getPreviousStatus();
                lastNext = h.getNewStatus();
                history.add(h);
            }
        }
        return history;
    }

    public ArrayList<EmergencyStatusHistory> getStatusHistoryByDepartmentId(int departmentId) {
        ArrayList<EmergencyStatusHistory> history = new ArrayList<>();
        if (departmentId <= 0) return history;

        if (DatabaseConnection.isAvailable()) {
            String sql = "SELECT h.history_id, h.emergency_id, h.previous_status, h.new_status, h.changed_at " +
                         "FROM emergency_status_history h " +
                         "INNER JOIN emergencies e ON h.emergency_id = e.emergency_id " +
                         "WHERE e.department_id = ? " +
                         "ORDER BY h.changed_at DESC, h.history_id DESC";
            try (Connection conn = DatabaseConnection.getConnection();
                 PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setInt(1, departmentId);
                try (ResultSet rs = ps.executeQuery()) {
                    int lastEid = -1;
                    EmergencyStatus lastPrev = null;
                    EmergencyStatus lastNext = null;
                    while (rs.next()) {
                        int hid = rs.getInt("history_id");
                        int eid = rs.getInt("emergency_id");
                        EmergencyStatus prev = EmergencyStatus.valueOf(rs.getString("previous_status"));
                        EmergencyStatus next = EmergencyStatus.valueOf(rs.getString("new_status"));
                        Timestamp ts = rs.getTimestamp("changed_at");
                        LocalDateTime changedAt = ts != null ? ts.toLocalDateTime() : LocalDateTime.now();

                        if (eid == lastEid && prev == lastPrev && next == lastNext) {
                            continue;
                        }
                        lastEid = eid;
                        lastPrev = prev;
                        lastNext = next;

                        history.add(new EmergencyStatusHistory(hid, eid, prev, next, changedAt));
                    }
                }
                return history;
            } catch (SQLException ignored) {}
        }

        java.util.Set<Integer> deptEmergencyIds = new java.util.HashSet<>();
        synchronized (memoryEmergencies) {
            for (Emergency em : memoryEmergencies) {
                if (em.getDepartmentId() == departmentId) {
                    deptEmergencyIds.add(em.getEmergencyId());
                }
            }
        }

        synchronized (memoryHistory) {
            int lastEid = -1;
            EmergencyStatus lastPrev = null;
            EmergencyStatus lastNext = null;
            for (int i = memoryHistory.size() - 1; i >= 0; i--) {
                EmergencyStatusHistory h = memoryHistory.get(i);
                if (!deptEmergencyIds.contains(h.getEmergencyId())) {
                    continue;
                }
                if (h.getEmergencyId() == lastEid && h.getPreviousStatus() == lastPrev && h.getNewStatus() == lastNext) {
                    continue;
                }
                lastEid = h.getEmergencyId();
                lastPrev = h.getPreviousStatus();
                lastNext = h.getNewStatus();
                history.add(h);
            }
        }
        return history;
    }

    public synchronized boolean removeEmergency(int emergencyId) {
        boolean removedFromMemory = false;
        synchronized (memoryEmergencies) {
            removedFromMemory = memoryEmergencies.removeIf(e -> e.getEmergencyId() == emergencyId);
        }
        synchronized (memoryHistory) {
            memoryHistory.removeIf(h -> h.getEmergencyId() == emergencyId);
        }

        if (DatabaseConnection.isAvailable()) {
            try (Connection conn = DatabaseConnection.getConnection()) {
                try (PreparedStatement psHist = conn.prepareStatement("DELETE FROM emergency_status_history WHERE emergency_id = ?")) {
                    psHist.setInt(1, emergencyId);
                    psHist.executeUpdate();
                }
                try (PreparedStatement psEm = conn.prepareStatement("DELETE FROM emergencies WHERE emergency_id = ?")) {
                    psEm.setInt(1, emergencyId);
                    return psEm.executeUpdate() > 0;
                }
            } catch (SQLException ignored) {}
        }
        return removedFromMemory;
    }

    public synchronized boolean updateEmergencyDetails(int emergencyId, int userId, String location, String description, int affectedPeople) {
        LocalDateTime now = LocalDateTime.now();
        boolean updatedInMemory = false;

        synchronized (memoryEmergencies) {
            for (Emergency current : memoryEmergencies) {
                if (current.getEmergencyId() == emergencyId
                        && current.getUserId() == userId
                        && current.getStatus() == EmergencyStatus.REQUESTED) {
                    current.setLocation(location);
                    current.setDescription(description);
                    current.setAffectedPeople(affectedPeople);
                    current.setUpdatedAt(now);
                    updatedInMemory = true;
                    break;
                }
            }
        }

        if (DatabaseConnection.isAvailable()) {
            String sql = "UPDATE emergencies SET location = ?, description = ?, affected_people = ?, updated_at = ? " +
                         "WHERE emergency_id = ? AND user_id = ? AND status = 'REQUESTED'";
            try (Connection conn = DatabaseConnection.getConnection();
                 PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setString(1, location);
                ps.setString(2, description);
                ps.setInt(3, affectedPeople);
                ps.setTimestamp(4, Timestamp.valueOf(now));
                ps.setInt(5, emergencyId);
                ps.setInt(6, userId);
                return ps.executeUpdate() > 0;
            } catch (SQLException ignored) {}
        }

        return updatedInMemory;
    }

    public synchronized int generateEscalationId() {
        if (DatabaseConnection.isAvailable()) {
            String sql = "SELECT COALESCE(MAX(escalation_id), 0) + 1 FROM emergency_escalations";
            try (Connection conn = DatabaseConnection.getConnection();
                 PreparedStatement ps = conn.prepareStatement(sql);
                 ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    int dbNext = rs.getInt(1);
                    int assigned = Math.max(dbNext, nextEscalationId);
                    nextEscalationId = assigned + 1;
                    return assigned;
                }
            } catch (SQLException ignored) {}
        }
        return nextEscalationId++;
    }

    public synchronized boolean addEscalation(EmergencyEscalation escalation) {
        if (escalation == null) return false;
        if (hasEscalationForEmergency(escalation.getEmergencyId())) {
            return false;
        }

        if (escalation.getEscalationId() <= 0) {
            escalation.setEscalationId(generateEscalationId());
        }

        synchronized (memoryEscalations) {
            memoryEscalations.add(escalation);
            if (escalation.getEscalationId() >= nextEscalationId) {
                nextEscalationId = escalation.getEscalationId() + 1;
            }
        }

        if (DatabaseConnection.isAvailable()) {
            String sql = "INSERT INTO emergency_escalations " +
                         "(emergency_id, user_id, department_id, escalation_reason, escalated_at, reviewed, reviewed_at) " +
                         "VALUES (?, ?, ?, ?, ?, ?, ?)";
            try (Connection conn = DatabaseConnection.getConnection();
                 PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
                ps.setInt(1, escalation.getEmergencyId());
                ps.setInt(2, escalation.getUserId());
                ps.setInt(3, escalation.getDepartmentId());
                ps.setString(4, escalation.getEscalationReason());
                ps.setTimestamp(5, Timestamp.valueOf(escalation.getEscalatedAt()));
                ps.setBoolean(6, escalation.isReviewed());
                if (escalation.getReviewedAt() != null) {
                    ps.setTimestamp(7, Timestamp.valueOf(escalation.getReviewedAt()));
                } else {
                    ps.setNull(7, java.sql.Types.TIMESTAMP);
                }
                int rows = ps.executeUpdate();
                try (ResultSet keys = ps.getGeneratedKeys()) {
                    if (keys.next()) {
                        escalation.setEscalationId(keys.getInt(1));
                    }
                }
                return rows > 0;
            } catch (SQLException e) {
                synchronized (memoryEscalations) {
                    memoryEscalations.removeIf(item -> item.getEmergencyId() == escalation.getEmergencyId());
                }
                return false;
            }
        }
        return true;
    }

    public boolean hasEscalationForEmergency(int emergencyId) {
        if (DatabaseConnection.isAvailable()) {
            String sql = "SELECT COUNT(*) FROM emergency_escalations WHERE emergency_id = ?";
            try (Connection conn = DatabaseConnection.getConnection();
                 PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setInt(1, emergencyId);
                try (ResultSet rs = ps.executeQuery()) {
                    if (rs.next()) {
                        return rs.getInt(1) > 0;
                    }
                }
            } catch (SQLException ignored) {}
        }

        synchronized (memoryEscalations) {
            for (EmergencyEscalation esc : memoryEscalations) {
                if (esc.getEmergencyId() == emergencyId) {
                    return true;
                }
            }
        }
        return false;
    }

    public EmergencyEscalation findEscalationByEmergencyId(int emergencyId) {
        if (DatabaseConnection.isAvailable()) {
            String sql = "SELECT escalation_id, emergency_id, user_id, department_id, escalation_reason, escalated_at, reviewed, reviewed_at " +
                         "FROM emergency_escalations WHERE emergency_id = ?";
            try (Connection conn = DatabaseConnection.getConnection();
                 PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setInt(1, emergencyId);
                try (ResultSet rs = ps.executeQuery()) {
                    if (rs.next()) {
                        return mapResultSetToEscalation(rs);
                    }
                }
                return null;
            } catch (SQLException ignored) {}
        }

        synchronized (memoryEscalations) {
            for (EmergencyEscalation esc : memoryEscalations) {
                if (esc.getEmergencyId() == emergencyId) {
                    return copyEscalation(esc);
                }
            }
        }
        return null;
    }

    public ArrayList<EmergencyEscalation> getUnreviewedEscalationsByDepartment(int departmentId) {
        ArrayList<EmergencyEscalation> list = new ArrayList<>();
        if (departmentId <= 0) return list;

        if (DatabaseConnection.isAvailable()) {
            String sql = "SELECT esc.escalation_id, esc.emergency_id, esc.user_id, esc.department_id, " +
                         "esc.escalation_reason, esc.escalated_at, esc.reviewed, esc.reviewed_at " +
                         "FROM emergency_escalations esc " +
                         "INNER JOIN emergencies em ON esc.emergency_id = em.emergency_id " +
                         "WHERE esc.department_id = ? AND esc.reviewed = 0 " +
                         "AND em.status NOT IN ('RESOLVED', 'REJECTED', 'CANCELLED') " +
                         "ORDER BY esc.escalated_at ASC";
            try (Connection conn = DatabaseConnection.getConnection();
                 PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setInt(1, departmentId);
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        list.add(mapResultSetToEscalation(rs));
                    }
                }
                return list;
            } catch (SQLException ignored) {}
        }

        synchronized (memoryEscalations) {
            for (EmergencyEscalation esc : memoryEscalations) {
                if (esc.getDepartmentId() == departmentId && !esc.isReviewed()) {
                    Emergency em = findEmergencyById(esc.getEmergencyId());
                    if (em != null
                            && em.getStatus() != EmergencyStatus.RESOLVED
                            && em.getStatus() != EmergencyStatus.REJECTED
                            && em.getStatus() != EmergencyStatus.CANCELLED) {
                        list.add(copyEscalation(esc));
                    }
                }
            }
        }
        return list;
    }

    public synchronized boolean markEscalationReviewedByEmergencyId(int emergencyId, int departmentId) {
        if (departmentId <= 0) return false;
        LocalDateTime now = LocalDateTime.now();
        boolean updatedInMemory = false;

        synchronized (memoryEscalations) {
            for (EmergencyEscalation esc : memoryEscalations) {
                if (esc.getEmergencyId() == emergencyId
                        && esc.getDepartmentId() == departmentId
                        && !esc.isReviewed()) {
                    esc.setReviewed(true);
                    esc.setReviewedAt(now);
                    updatedInMemory = true;
                }
            }
        }

        if (DatabaseConnection.isAvailable()) {
            String sql = "UPDATE emergency_escalations SET reviewed = 1, reviewed_at = ? " +
                         "WHERE emergency_id = ? AND department_id = ? AND reviewed = 0";
            try (Connection conn = DatabaseConnection.getConnection();
                 PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setTimestamp(1, Timestamp.valueOf(now));
                ps.setInt(2, emergencyId);
                ps.setInt(3, departmentId);
                return ps.executeUpdate() > 0 || updatedInMemory;
            } catch (SQLException ignored) {}
        }

        return updatedInMemory;
    }

    private Emergency copyEmergency(Emergency em) {
        return new Emergency(em.getEmergencyId(), em.getUserId(), em.getDepartmentId(), em.getEmergencyType(),
                em.getPriority(), em.getLocation(), em.getDescription(), em.getAffectedPeople(),
                em.getStatus(), em.getCancellationReason(), em.getCancelledAt(), em.getCreatedAt(), em.getUpdatedAt());
    }

    private Emergency mapResultSetToEmergency(ResultSet rs) throws SQLException {
        int id = rs.getInt("emergency_id");
        int userId = rs.getInt("user_id");
        int departmentId = rs.getInt("department_id");
        EmergencyType type = EmergencyType.valueOf(rs.getString("emergency_type"));
        PriorityLevel priority = PriorityLevel.valueOf(rs.getString("priority"));
        String location = rs.getString("location");
        String description = rs.getString("description");
        int affectedPeople = rs.getInt("affected_people");
        EmergencyStatus status = EmergencyStatus.valueOf(rs.getString("status"));
        String cancellationReason = rs.getString("cancellation_reason");
        Timestamp cancelledTs = rs.getTimestamp("cancelled_at");
        Timestamp createdTs = rs.getTimestamp("created_at");
        Timestamp updatedTs = rs.getTimestamp("updated_at");

        LocalDateTime cancelledAt = cancelledTs != null ? cancelledTs.toLocalDateTime() : null;
        LocalDateTime createdAt = createdTs != null ? createdTs.toLocalDateTime() : LocalDateTime.now();
        LocalDateTime updatedAt = updatedTs != null ? updatedTs.toLocalDateTime() : LocalDateTime.now();

        return new Emergency(id, userId, departmentId, type, priority, location, description,
                affectedPeople, status, cancellationReason, cancelledAt, createdAt, updatedAt);
    }

    private EmergencyEscalation copyEscalation(EmergencyEscalation esc) {
        return new EmergencyEscalation(esc.getEscalationId(), esc.getEmergencyId(), esc.getUserId(),
                esc.getDepartmentId(), esc.getEscalationReason(), esc.getEscalatedAt(),
                esc.isReviewed(), esc.getReviewedAt());
    }

    private EmergencyEscalation mapResultSetToEscalation(ResultSet rs) throws SQLException {
        int escalationId = rs.getInt("escalation_id");
        int emergencyId = rs.getInt("emergency_id");
        int userId = rs.getInt("user_id");
        int departmentId = rs.getInt("department_id");
        String reason = rs.getString("escalation_reason");
        Timestamp escTs = rs.getTimestamp("escalated_at");
        boolean reviewed = rs.getBoolean("reviewed");
        Timestamp revTs = rs.getTimestamp("reviewed_at");

        LocalDateTime escalatedAt = escTs != null ? escTs.toLocalDateTime() : LocalDateTime.now();
        LocalDateTime reviewedAt = revTs != null ? revTs.toLocalDateTime() : null;
        return new EmergencyEscalation(escalationId, emergencyId, userId, departmentId, reason, escalatedAt, reviewed, reviewedAt);
    }
}
