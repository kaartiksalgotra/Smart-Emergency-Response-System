-- ============================================================================
-- ERAS Enhancement SQL Script: Police, Women Helpline & Senior Citizen Helpline
-- Database: smart_emergency_db
--
-- Existing tables ALREADY present in smart_emergency_db (NOT recreated):
--   users, emergencies, resources, allocations, notifications,
--   emergency_status_history, service_departments, admin_service_assignments,
--   emergency_department_mapping
--
-- This script alters existing department/mapping tables and inserts the 3 new
-- services without deleting or recreating any existing tables or records.
-- ============================================================================

USE smart_emergency_db;

-- ----------------------------------------------------------------------------
-- SECTION 1: EXISTING TABLES TO ALTER
-- ----------------------------------------------------------------------------

-- 1. Add requires_resource flag to service_departments
--    (1 = physical vehicle/team allocation required, 0 = direct assistance/helpline)
ALTER TABLE service_departments
    ADD COLUMN requires_resource TINYINT(1) NOT NULL DEFAULT 1;

-- 2. Allow NULL in required_resource_type for assistance-based services
ALTER TABLE emergency_department_mapping
    MODIFY COLUMN required_resource_type VARCHAR(30) DEFAULT NULL;

-- ----------------------------------------------------------------------------
-- SECTION 2: NEW DEPARTMENT & ROUTING RECORDS TO INSERT
-- ----------------------------------------------------------------------------

-- 3. Insert the 3 new service departments (IDs 4, 5, 6) with requires_resource = 0
INSERT IGNORE INTO service_departments
    (department_id, department_code, department_name, description, requires_resource)
VALUES
    (4, 'POLICE_DEPARTMENT', 'Police Department', 'Handles police assistance and law enforcement requests', 0),
    (5, 'WOMEN_HELPLINE', 'Women Helpline', 'Handles confidential women safety and helpline assistance requests', 0),
    (6, 'SENIOR_CITIZEN_HELPLINE', 'Senior Citizen Helpline', 'Handles senior citizen assistance and welfare emergency requests', 0);

-- 4. Insert automatic routing mappings for the 3 new emergency types
INSERT IGNORE INTO emergency_department_mapping
    (emergency_type, department_id, required_resource_type)
VALUES
    ('POLICE', 4, NULL),
    ('WOMEN_HELPLINE', 5, NULL),
    ('SENIOR_CITIZEN_HELPLINE', 6, NULL);

-- ----------------------------------------------------------------------------
-- SECTION 3: DATA MIGRATION / CONSISTENCY UPDATES (SAFE FOR WORKBENCH)
-- ----------------------------------------------------------------------------

-- Temporarily disable Safe Updates for multi-row backfill checks
SET SQL_SAFE_UPDATES = 0;

-- 5. Ensure existing resource-based departments (1..3) are marked requires_resource = 1
--    and new assistance-based departments (4..6) are marked requires_resource = 0
UPDATE service_departments
SET requires_resource = 1
WHERE department_id IN (1, 2, 3);

UPDATE service_departments
SET requires_resource = 0
WHERE department_id IN (4, 5, 6);

-- 6. Ensure any existing emergencies without a department_id are mapped via emergency_department_mapping
UPDATE emergencies e
INNER JOIN emergency_department_mapping m ON e.emergency_type = m.emergency_type
SET e.department_id = m.department_id
WHERE (e.department_id IS NULL OR e.department_id = 0)
  AND e.emergency_id > 0;

-- 7. Ensure any existing resources without a department_id are linked to their department
UPDATE resources
SET department_id = CASE resource_type
    WHEN 'AMBULANCE' THEN 1
    WHEN 'FIRE_TRUCK' THEN 2
    WHEN 'RESCUE_TEAM' THEN 3
    ELSE 3
END
WHERE (department_id IS NULL OR department_id = 0)
  AND resource_id > 0;

-- 8. Ensure any existing ADMIN account without a department assignment is linked (default dept 1)
INSERT IGNORE INTO admin_service_assignments (user_id, department_id, assigned_at)
SELECT user_id, 1, NOW()
FROM users
WHERE role = 'ADMIN'
  AND user_id NOT IN (SELECT user_id FROM admin_service_assignments);

-- Re-enable Safe Updates
SET SQL_SAFE_UPDATES = 1;
