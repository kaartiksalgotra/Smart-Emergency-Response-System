-- ============================================================================
-- ERAS Service-Wise Admin & Emergency Routing Migration Script
-- Database: smart_emergency_db
-- Run in MySQL Workbench on your existing ERAS database.
-- Existing tables (users, emergencies, resources, allocations, notifications,
-- emergency_status_history) are preserved without deleting any existing data.
-- ============================================================================

USE smart_emergency_db;

-- ----------------------------------------------------------------------------
-- SECTION 1: NEW TABLES TO CREATE
-- ----------------------------------------------------------------------------

-- 1. Stores the emergency service departments
CREATE TABLE IF NOT EXISTS service_departments (
    department_id INT NOT NULL AUTO_INCREMENT,
    department_code VARCHAR(30) NOT NULL,
    department_name VARCHAR(100) NOT NULL,
    description VARCHAR(255) DEFAULT NULL,
    requires_resource TINYINT(1) NOT NULL DEFAULT 1,
    PRIMARY KEY (department_id),
    UNIQUE KEY uk_department_code (department_code)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- 2. Links each ADMIN user account to their assigned service department
CREATE TABLE IF NOT EXISTS admin_service_assignments (
    assignment_id INT NOT NULL AUTO_INCREMENT,
    user_id INT NOT NULL,
    department_id INT NOT NULL,
    assigned_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (assignment_id),
    UNIQUE KEY uk_admin_user (user_id),
    KEY idx_asa_department (department_id),
    CONSTRAINT fk_asa_user FOREIGN KEY (user_id) REFERENCES users (user_id) ON DELETE CASCADE,
    CONSTRAINT fk_asa_department FOREIGN KEY (department_id) REFERENCES service_departments (department_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- 3. Maps each emergency_type to its responsible department and required resource type
CREATE TABLE IF NOT EXISTS emergency_department_mapping (
    mapping_id INT NOT NULL AUTO_INCREMENT,
    emergency_type VARCHAR(30) NOT NULL,
    department_id INT NOT NULL,
    required_resource_type VARCHAR(30) DEFAULT NULL,
    PRIMARY KEY (mapping_id),
    UNIQUE KEY uk_mapping_emergency_type (emergency_type),
    KEY idx_edm_department (department_id),
    CONSTRAINT fk_edm_department FOREIGN KEY (department_id) REFERENCES service_departments (department_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- ----------------------------------------------------------------------------
-- SECTION 2: INITIAL DEPARTMENT & ROUTING DATA TO INSERT
-- ----------------------------------------------------------------------------

-- Insert the 6 service departments (3 resource-based, 3 assistance-based)
INSERT IGNORE INTO service_departments (department_id, department_code, department_name, description, requires_resource) VALUES
(1, 'AMBULANCE_SERVICE', 'Hospital / Ambulance Service', 'Handles medical emergencies and ambulance dispatch', 1),
(2, 'FIRE_DEPARTMENT', 'Fire Department', 'Handles fire emergencies and fire truck dispatch', 1),
(3, 'RESCUE_TEAM', 'Rescue Team', 'Handles rescue operations, disasters, and general emergencies', 1),
(4, 'POLICE_DEPARTMENT', 'Police Department', 'Handles police assistance and law enforcement requests', 0),
(5, 'WOMEN_HELPLINE', 'Women Helpline', 'Handles confidential women safety and helpline assistance requests', 0),
(6, 'SENIOR_CITIZEN_HELPLINE', 'Senior Citizen Helpline', 'Handles senior citizen assistance and welfare emergency requests', 0);

-- Insert automatic routing rules from EmergencyType to department and ResourceType
INSERT IGNORE INTO emergency_department_mapping (emergency_type, department_id, required_resource_type) VALUES
('MEDICAL', 1, 'AMBULANCE'),
('FIRE', 2, 'FIRE_TRUCK'),
('RESCUE', 3, 'RESCUE_TEAM'),
('OTHER', 3, 'RESCUE_TEAM'),
('POLICE', 4, NULL),
('WOMEN_HELPLINE', 5, NULL),
('SENIOR_CITIZEN_HELPLINE', 6, NULL);

-- ----------------------------------------------------------------------------
-- SECTION 3: EXISTING TABLES TO ALTER
-- ----------------------------------------------------------------------------

-- Add department_id column, index, and foreign key to existing emergencies table
ALTER TABLE emergencies
    ADD COLUMN department_id INT DEFAULT NULL AFTER user_id,
    ADD INDEX idx_emergencies_department (department_id),
    ADD CONSTRAINT fk_emergencies_department
        FOREIGN KEY (department_id) REFERENCES service_departments (department_id);

-- Add department_id column, index, and foreign key to existing resources table
ALTER TABLE resources
    ADD COLUMN department_id INT DEFAULT NULL,
    ADD INDEX idx_resources_department (department_id),
    ADD CONSTRAINT fk_resources_department
        FOREIGN KEY (department_id) REFERENCES service_departments (department_id);

-- ----------------------------------------------------------------------------
-- SECTION 4: DATA MIGRATION FOR EXISTING RECORDS
-- ----------------------------------------------------------------------------

-- Temporarily disable MySQL Workbench Safe Updates for multi-row backfill
SET SQL_SAFE_UPDATES = 0;

-- Populate department_id for all existing emergencies using emergency_department_mapping
UPDATE emergencies e
INNER JOIN emergency_department_mapping m ON e.emergency_type = m.emergency_type
SET e.department_id = m.department_id
WHERE (e.department_id IS NULL OR e.department_id = 0)
  AND e.emergency_id > 0;

-- Populate department_id for all existing resources based on resource_type
UPDATE resources
SET department_id = CASE resource_type
    WHEN 'AMBULANCE' THEN 1
    WHEN 'FIRE_TRUCK' THEN 2
    WHEN 'RESCUE_TEAM' THEN 3
    ELSE 3
END
WHERE (department_id IS NULL OR department_id = 0)
  AND resource_id > 0;

-- Assign any pre-existing ADMIN accounts (e.g. ADMIN001) to Hospital / Ambulance Service (department_id = 1)
INSERT IGNORE INTO admin_service_assignments (user_id, department_id, assigned_at)
SELECT user_id, 1, NOW()
FROM users
WHERE role = 'ADMIN'
  AND user_id NOT IN (SELECT user_id FROM admin_service_assignments);

-- Re-enable MySQL Workbench Safe Updates
SET SQL_SAFE_UPDATES = 1;
