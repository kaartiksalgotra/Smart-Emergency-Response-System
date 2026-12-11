package com.emergency.util;

import java.io.File;
import java.io.FileInputStream;
import java.io.InputStream;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.Properties;

/**
 * Utility class for establishing a JDBC connection to the MySQL database.
 * Reads database credentials securely from db.properties.
 * Provides fast status checks, automatic schema verification, and graceful fallback when database is not running.
 */
public class DatabaseConnection {

    private static String url;
    private static String username;
    private static String password;
    private static boolean initialized = false;
    private static Boolean available = null;
    private static boolean schemaVerified = false;

    private static synchronized void loadConfiguration() {
        if (initialized) {
            return;
        }

        Properties props = new Properties();
        boolean loaded = false;

        // 1. Try loading from file in working directory
        File file = new File("db.properties");
        if (file.exists()) {
            try (InputStream in = new FileInputStream(file)) {
                props.load(in);
                loaded = true;
            } catch (Exception e) {
                System.err.println("Could not read db.properties from root directory: " + e.getMessage());
            }
        }

        // 2. Try loading from classpath as fallback
        if (!loaded) {
            try (InputStream in = DatabaseConnection.class.getClassLoader().getResourceAsStream("db.properties")) {
                if (in != null) {
                    props.load(in);
                    loaded = true;
                }
            } catch (Exception e) {
                System.err.println("Could not read db.properties from classpath: " + e.getMessage());
            }
        }

        url = props.getProperty("db.url", "jdbc:mysql://localhost:3306/smart_emergency_db?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=UTC&connectTimeout=2000&socketTimeout=2000");
        username = props.getProperty("db.username", "new_user");
        password = props.getProperty("db.password", "");

        try {
            Class.forName("com.mysql.cj.jdbc.Driver");
        } catch (ClassNotFoundException e) {
            System.err.println("MySQL JDBC Driver not found in classpath: " + e.getMessage());
        }

        initialized = true;
    }

    /**
     * Checks if the MySQL database is currently available and accessible.
     * Caches the result to prevent repeated connection timeouts.
     */
    public static synchronized boolean isAvailable() {
        if (available != null) {
            return available;
        }
        available = testConnection();
        return available;
    }

    /**
     * Resets the availability cache to re-check connectivity.
     */
    public static synchronized void resetAvailability() {
        available = null;
    }

    /**
     * Gets a new JDBC Connection to the database.
     * Callers should close the Connection using try-with-resources.
     *
     * @return Connection object
     * @throws SQLException if a database access error occurs
     */
    public static Connection getConnection() throws SQLException {
        if (!initialized) {
            loadConfiguration();
        }
        DriverManager.setLoginTimeout(2);
        return DriverManager.getConnection(url, username, password);
    }

    /**
     * Helper to test if database connection is available and verify schema.
     *
     * @return true if connection succeeded, false otherwise
     */
    public static boolean testConnection() {
        try {
            if (!initialized) {
                loadConfiguration();
            }
            DriverManager.setLoginTimeout(2);
            try (Connection conn = DriverManager.getConnection(url, username, password)) {
                boolean ok = conn != null && !conn.isClosed();
                if (ok && !schemaVerified) {
                    ensureSchema(conn);
                    schemaVerified = true;
                }
                available = ok;
                return ok;
            }
        } catch (Exception e) {
            available = false;
            return false;
        }
    }

    private static void ensureSchema(Connection conn) {
        try (Statement st = conn.createStatement()) {
            st.execute("CREATE TABLE IF NOT EXISTS service_departments (" +
                    "department_id INT NOT NULL AUTO_INCREMENT, " +
                    "department_code VARCHAR(30) NOT NULL, " +
                    "department_name VARCHAR(100) NOT NULL, " +
                    "description VARCHAR(255) DEFAULT NULL, " +
                    "requires_resource TINYINT(1) NOT NULL DEFAULT 1, " +
                    "PRIMARY KEY (department_id), " +
                    "UNIQUE KEY uk_department_code (department_code)" +
                    ") ENGINE=InnoDB DEFAULT CHARSET=utf8mb4");

            st.execute("CREATE TABLE IF NOT EXISTS users (" +
                    "user_id INT NOT NULL AUTO_INCREMENT, " +
                    "user_code VARCHAR(30) NOT NULL, " +
                    "name VARCHAR(100) NOT NULL, " +
                    "email VARCHAR(150) NOT NULL, " +
                    "phone VARCHAR(20) NOT NULL, " +
                    "password_hash VARCHAR(255) NOT NULL, " +
                    "password_salt VARCHAR(255) NOT NULL, " +
                    "role VARCHAR(20) NOT NULL, " +
                    "created_at DATETIME NOT NULL, " +
                    "PRIMARY KEY (user_id), " +
                    "UNIQUE KEY (user_code), " +
                    "UNIQUE KEY (email)" +
                    ") ENGINE=InnoDB DEFAULT CHARSET=utf8mb4");

            st.execute("CREATE TABLE IF NOT EXISTS admin_service_assignments (" +
                    "assignment_id INT NOT NULL AUTO_INCREMENT, " +
                    "user_id INT NOT NULL, " +
                    "department_id INT NOT NULL, " +
                    "assigned_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP, " +
                    "PRIMARY KEY (assignment_id), " +
                    "UNIQUE KEY uk_admin_user (user_id), " +
                    "KEY idx_asa_department (department_id), " +
                    "CONSTRAINT fk_asa_user FOREIGN KEY (user_id) REFERENCES users (user_id) ON DELETE CASCADE, " +
                    "CONSTRAINT fk_asa_department FOREIGN KEY (department_id) REFERENCES service_departments (department_id)" +
                    ") ENGINE=InnoDB DEFAULT CHARSET=utf8mb4");

            st.execute("CREATE TABLE IF NOT EXISTS emergency_department_mapping (" +
                    "mapping_id INT NOT NULL AUTO_INCREMENT, " +
                    "emergency_type VARCHAR(30) NOT NULL, " +
                    "department_id INT NOT NULL, " +
                    "required_resource_type VARCHAR(30) DEFAULT NULL, " +
                    "PRIMARY KEY (mapping_id), " +
                    "UNIQUE KEY uk_mapping_emergency_type (emergency_type), " +
                    "KEY idx_edm_department (department_id), " +
                    "CONSTRAINT fk_edm_department FOREIGN KEY (department_id) REFERENCES service_departments (department_id)" +
                    ") ENGINE=InnoDB DEFAULT CHARSET=utf8mb4");

            st.execute("CREATE TABLE IF NOT EXISTS emergencies (" +
                    "emergency_id INT NOT NULL AUTO_INCREMENT, " +
                    "user_id INT NOT NULL, " +
                    "department_id INT DEFAULT NULL, " +
                    "emergency_type VARCHAR(30) NOT NULL, " +
                    "priority VARCHAR(20) NOT NULL, " +
                    "location VARCHAR(255) NOT NULL, " +
                    "description TEXT NOT NULL, " +
                    "affected_people INT NOT NULL, " +
                    "status VARCHAR(30) NOT NULL, " +
                    "cancellation_reason VARCHAR(500) DEFAULT NULL, " +
                    "cancelled_at DATETIME DEFAULT NULL, " +
                    "created_at DATETIME NOT NULL, " +
                    "updated_at DATETIME NOT NULL, " +
                    "PRIMARY KEY (emergency_id), " +
                    "KEY (user_id), " +
                    "KEY idx_emergencies_department (department_id), " +
                    "CONSTRAINT fk_emergencies_user FOREIGN KEY (user_id) REFERENCES users (user_id), " +
                    "CONSTRAINT fk_emergencies_department FOREIGN KEY (department_id) REFERENCES service_departments (department_id)" +
                    ") ENGINE=InnoDB DEFAULT CHARSET=utf8mb4");

            st.execute("CREATE TABLE IF NOT EXISTS resources (" +
                    "resource_id INT NOT NULL AUTO_INCREMENT, " +
                    "resource_name VARCHAR(100) NOT NULL, " +
                    "resource_type VARCHAR(30) NOT NULL, " +
                    "resource_status VARCHAR(30) NOT NULL, " +
                    "contact_number VARCHAR(20) NOT NULL, " +
                    "location VARCHAR(255) NOT NULL, " +
                    "patient_capacity INT DEFAULT NULL, " +
                    "water_capacity INT DEFAULT NULL, " +
                    "team_members INT DEFAULT NULL, " +
                    "department_id INT DEFAULT NULL, " +
                    "PRIMARY KEY (resource_id), " +
                    "KEY idx_resources_department (department_id), " +
                    "CONSTRAINT fk_resources_department FOREIGN KEY (department_id) REFERENCES service_departments (department_id)" +
                    ") ENGINE=InnoDB DEFAULT CHARSET=utf8mb4");

            // Safely add requires_resource column if service_departments existed before this update
            if (!columnExists(conn, "service_departments", "requires_resource")) {
                st.execute("ALTER TABLE service_departments ADD COLUMN requires_resource TINYINT(1) NOT NULL DEFAULT 1");
            }
            // Allow NULL required_resource_type for assistance-based services
            if (isColumnNotNullable(conn, "emergency_department_mapping", "required_resource_type")) {
                st.execute("ALTER TABLE emergency_department_mapping MODIFY COLUMN required_resource_type VARCHAR(30) DEFAULT NULL");
            }

            // Seed initial departments and routing mappings if missing
            st.executeUpdate("INSERT IGNORE INTO service_departments (department_id, department_code, department_name, description, requires_resource) VALUES " +
                    "(1, 'AMBULANCE_SERVICE', 'Hospital / Ambulance Service', 'Handles medical emergencies and ambulance dispatch', 1), " +
                    "(2, 'FIRE_DEPARTMENT', 'Fire Department', 'Handles fire emergencies and fire truck dispatch', 1), " +
                    "(3, 'RESCUE_TEAM', 'Rescue Team', 'Handles rescue operations, disasters, and general emergencies', 1), " +
                    "(4, 'POLICE_DEPARTMENT', 'Police Department', 'Handles police assistance and law enforcement requests', 0), " +
                    "(5, 'WOMEN_HELPLINE', 'Women Helpline', 'Handles confidential women safety and helpline assistance requests', 0), " +
                    "(6, 'SENIOR_CITIZEN_HELPLINE', 'Senior Citizen Helpline', 'Handles senior citizen assistance and welfare emergency requests', 0)");

            st.executeUpdate("UPDATE service_departments SET requires_resource = 0 WHERE department_id IN (4, 5, 6)");

            st.executeUpdate("INSERT IGNORE INTO emergency_department_mapping (emergency_type, department_id, required_resource_type) VALUES " +
                    "('MEDICAL', 1, 'AMBULANCE'), " +
                    "('FIRE', 2, 'FIRE_TRUCK'), " +
                    "('RESCUE', 3, 'RESCUE_TEAM'), " +
                    "('OTHER', 3, 'RESCUE_TEAM'), " +
                    "('POLICE', 4, NULL), " +
                    "('WOMEN_HELPLINE', 5, NULL), " +
                    "('SENIOR_CITIZEN_HELPLINE', 6, NULL)");

            // Safely migrate existing emergencies and resources tables if created before department_id existed
            if (!columnExists(conn, "emergencies", "department_id")) {
                st.execute("ALTER TABLE emergencies ADD COLUMN department_id INT DEFAULT NULL AFTER user_id");
            }
            if (!indexExists(conn, "emergencies", "idx_emergencies_department")) {
                st.execute("ALTER TABLE emergencies ADD INDEX idx_emergencies_department (department_id)");
            }
            if (!constraintExists(conn, "emergencies", "fk_emergencies_department")) {
                st.execute("ALTER TABLE emergencies ADD CONSTRAINT fk_emergencies_department FOREIGN KEY (department_id) REFERENCES service_departments (department_id)");
            }
            if (!columnExists(conn, "emergencies", "cancellation_reason")) {
                st.execute("ALTER TABLE emergencies ADD COLUMN cancellation_reason VARCHAR(500) DEFAULT NULL AFTER status");
            }
            if (!columnExists(conn, "emergencies", "cancelled_at")) {
                st.execute("ALTER TABLE emergencies ADD COLUMN cancelled_at DATETIME DEFAULT NULL AFTER cancellation_reason");
            }

            if (!columnExists(conn, "resources", "department_id")) {
                st.execute("ALTER TABLE resources ADD COLUMN department_id INT DEFAULT NULL");
            }
            if (!indexExists(conn, "resources", "idx_resources_department")) {
                st.execute("ALTER TABLE resources ADD INDEX idx_resources_department (department_id)");
            }
            if (!constraintExists(conn, "resources", "fk_resources_department")) {
                st.execute("ALTER TABLE resources ADD CONSTRAINT fk_resources_department FOREIGN KEY (department_id) REFERENCES service_departments (department_id)");
            }

            // Backfill department_id on existing emergencies and resources if null
            st.executeUpdate("UPDATE emergencies e " +
                    "INNER JOIN emergency_department_mapping m ON e.emergency_type = m.emergency_type " +
                    "SET e.department_id = m.department_id " +
                    "WHERE e.department_id IS NULL OR e.department_id = 0");

            st.executeUpdate("UPDATE resources SET department_id = CASE resource_type " +
                    "WHEN 'AMBULANCE' THEN 1 " +
                    "WHEN 'FIRE_TRUCK' THEN 2 " +
                    "WHEN 'RESCUE_TEAM' THEN 3 " +
                    "ELSE 3 END " +
                    "WHERE department_id IS NULL OR department_id = 0");

            // Ensure existing ADMIN users without a department assignment get linked to default department (1)
            st.executeUpdate("INSERT IGNORE INTO admin_service_assignments (user_id, department_id, assigned_at) " +
                    "SELECT user_id, 1, NOW() FROM users WHERE role = 'ADMIN' " +
                    "AND user_id NOT IN (SELECT user_id FROM admin_service_assignments)");

            st.execute("CREATE TABLE IF NOT EXISTS allocations (" +
                    "allocation_id INT NOT NULL AUTO_INCREMENT, " +
                    "emergency_id INT NOT NULL, " +
                    "resource_id INT NOT NULL, " +
                    "assigned_at DATETIME NOT NULL, " +
                    "released_at DATETIME DEFAULT NULL, " +
                    "active TINYINT(1) NOT NULL DEFAULT 1, " +
                    "PRIMARY KEY (allocation_id), " +
                    "KEY (emergency_id), " +
                    "KEY (resource_id), " +
                    "CONSTRAINT fk_allocations_emergency FOREIGN KEY (emergency_id) REFERENCES emergencies (emergency_id), " +
                    "CONSTRAINT fk_allocations_resource FOREIGN KEY (resource_id) REFERENCES resources (resource_id)" +
                    ") ENGINE=InnoDB DEFAULT CHARSET=utf8mb4");

            st.execute("CREATE TABLE IF NOT EXISTS notifications (" +
                    "notification_id INT NOT NULL AUTO_INCREMENT, " +
                    "user_id INT NOT NULL, " +
                    "emergency_id INT NOT NULL, " +
                    "message TEXT NOT NULL, " +
                    "notification_type VARCHAR(50) NOT NULL, " +
                    "is_read TINYINT(1) NOT NULL DEFAULT 0, " +
                    "created_at DATETIME NOT NULL, " +
                    "PRIMARY KEY (notification_id), " +
                    "KEY (user_id), " +
                    "KEY (emergency_id), " +
                    "CONSTRAINT fk_notifications_user FOREIGN KEY (user_id) REFERENCES users (user_id), " +
                    "CONSTRAINT fk_notifications_emergency FOREIGN KEY (emergency_id) REFERENCES emergencies (emergency_id)" +
                    ") ENGINE=InnoDB DEFAULT CHARSET=utf8mb4");

            st.execute("CREATE TABLE IF NOT EXISTS emergency_status_history (" +
                    "history_id INT NOT NULL AUTO_INCREMENT, " +
                    "emergency_id INT NOT NULL, " +
                    "previous_status VARCHAR(30) NOT NULL, " +
                    "new_status VARCHAR(30) NOT NULL, " +
                    "changed_at DATETIME NOT NULL, " +
                    "PRIMARY KEY (history_id), " +
                    "KEY (emergency_id), " +
                    "CONSTRAINT fk_status_history_emergency FOREIGN KEY (emergency_id) REFERENCES emergencies (emergency_id) ON DELETE CASCADE" +
                    ") ENGINE=InnoDB DEFAULT CHARSET=utf8mb4");

            st.execute("CREATE TABLE IF NOT EXISTS emergency_escalations (" +
                    "escalation_id INT NOT NULL AUTO_INCREMENT, " +
                    "emergency_id INT NOT NULL, " +
                    "user_id INT NOT NULL, " +
                    "department_id INT NOT NULL, " +
                    "escalation_reason VARCHAR(500) NOT NULL, " +
                    "escalated_at DATETIME NOT NULL, " +
                    "reviewed TINYINT(1) NOT NULL DEFAULT 0, " +
                    "reviewed_at DATETIME DEFAULT NULL, " +
                    "PRIMARY KEY (escalation_id), " +
                    "UNIQUE KEY uk_escalations_emergency (emergency_id), " +
                    "KEY idx_escalations_dept_reviewed (department_id, reviewed), " +
                    "CONSTRAINT fk_escalations_emergency FOREIGN KEY (emergency_id) REFERENCES emergencies (emergency_id) ON DELETE CASCADE, " +
                    "CONSTRAINT fk_escalations_user FOREIGN KEY (user_id) REFERENCES users (user_id), " +
                    "CONSTRAINT fk_escalations_dept FOREIGN KEY (department_id) REFERENCES service_departments (department_id)" +
                    ") ENGINE=InnoDB DEFAULT CHARSET=utf8mb4");

            // Clean up any stale orphaned status history whose emergency no longer exists
            st.executeUpdate("DELETE FROM emergency_status_history WHERE emergency_id NOT IN (SELECT emergency_id FROM emergencies)");

            // Clean up any duplicate consecutive history records from earlier runs
            st.executeUpdate("DELETE h1 FROM emergency_status_history h1 " +
                    "INNER JOIN emergency_status_history h2 " +
                    "ON h1.emergency_id = h2.emergency_id " +
                    "AND h1.previous_status = h2.previous_status " +
                    "AND h1.new_status = h2.new_status " +
                    "AND h1.history_id > h2.history_id");
        } catch (SQLException ignored) {
        }
    }

    private static boolean columnExists(Connection conn, String tableName, String columnName) throws SQLException {
        String sql = "SELECT COUNT(*) FROM INFORMATION_SCHEMA.COLUMNS " +
                     "WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = ? AND COLUMN_NAME = ?";
        try (java.sql.PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, tableName);
            ps.setString(2, columnName);
            try (java.sql.ResultSet rs = ps.executeQuery()) {
                return rs.next() && rs.getInt(1) > 0;
            }
        }
    }

    private static boolean isColumnNotNullable(Connection conn, String tableName, String columnName) throws SQLException {
        String sql = "SELECT IS_NULLABLE FROM INFORMATION_SCHEMA.COLUMNS " +
                     "WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = ? AND COLUMN_NAME = ?";
        try (java.sql.PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, tableName);
            ps.setString(2, columnName);
            try (java.sql.ResultSet rs = ps.executeQuery()) {
                return rs.next() && "NO".equalsIgnoreCase(rs.getString("IS_NULLABLE"));
            }
        }
    }

    private static boolean indexExists(Connection conn, String tableName, String indexName) throws SQLException {
        String sql = "SELECT COUNT(*) FROM INFORMATION_SCHEMA.STATISTICS " +
                     "WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = ? AND INDEX_NAME = ?";
        try (java.sql.PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, tableName);
            ps.setString(2, indexName);
            try (java.sql.ResultSet rs = ps.executeQuery()) {
                return rs.next() && rs.getInt(1) > 0;
            }
        }
    }

    private static boolean constraintExists(Connection conn, String tableName, String constraintName) throws SQLException {
        String sql = "SELECT COUNT(*) FROM INFORMATION_SCHEMA.TABLE_CONSTRAINTS " +
                     "WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = ? AND CONSTRAINT_NAME = ?";
        try (java.sql.PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, tableName);
            ps.setString(2, constraintName);
            try (java.sql.ResultSet rs = ps.executeQuery()) {
                return rs.next() && rs.getInt(1) > 0;
            }
        }
    }
}
