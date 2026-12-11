-- ============================================================================
-- ERAS Migration Script: Emergency Cancellation, Correction & Escalation
-- Database: smart_emergency_db
-- Safe to run on existing database without deleting any existing records
-- ============================================================================

USE smart_emergency_db;

-- 1. Add cancellation details columns to existing emergencies table
--    (Note: updated_at column already exists in emergencies for Request Correction)
ALTER TABLE emergencies
    ADD COLUMN cancellation_reason VARCHAR(500) DEFAULT NULL AFTER status,
    ADD COLUMN cancelled_at DATETIME DEFAULT NULL AFTER cancellation_reason;

-- 2. Create emergency_escalations table for Citizen Escalation requests
CREATE TABLE IF NOT EXISTS emergency_escalations (
    escalation_id INT NOT NULL AUTO_INCREMENT,
    emergency_id INT NOT NULL,
    user_id INT NOT NULL,
    department_id INT NOT NULL,
    escalation_reason VARCHAR(500) NOT NULL,
    escalated_at DATETIME NOT NULL,
    reviewed TINYINT(1) NOT NULL DEFAULT 0,
    reviewed_at DATETIME DEFAULT NULL,
    PRIMARY KEY (escalation_id),
    UNIQUE KEY uk_escalations_emergency (emergency_id),
    KEY idx_escalations_dept_reviewed (department_id, reviewed),
    CONSTRAINT fk_escalations_emergency FOREIGN KEY (emergency_id) REFERENCES emergencies (emergency_id) ON DELETE CASCADE,
    CONSTRAINT fk_escalations_user FOREIGN KEY (user_id) REFERENCES users (user_id),
    CONSTRAINT fk_escalations_dept FOREIGN KEY (department_id) REFERENCES service_departments (department_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
