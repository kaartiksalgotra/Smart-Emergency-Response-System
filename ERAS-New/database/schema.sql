-- Smart Emergency Response System Database Schema

CREATE TABLE IF NOT EXISTS service_departments (
    department_id INT NOT NULL AUTO_INCREMENT,
    department_code VARCHAR(30) NOT NULL,
    department_name VARCHAR(100) NOT NULL,
    description VARCHAR(255) DEFAULT NULL,
    requires_resource TINYINT(1) NOT NULL DEFAULT 1,
    PRIMARY KEY (department_id),
    UNIQUE KEY uk_department_code (department_code)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS users (
    user_id INT NOT NULL AUTO_INCREMENT,
    user_code VARCHAR(30) NOT NULL,
    name VARCHAR(100) NOT NULL,
    email VARCHAR(150) NOT NULL,
    phone VARCHAR(20) NOT NULL,
    password_hash VARCHAR(255) NOT NULL,
    password_salt VARCHAR(255) NOT NULL,
    role VARCHAR(20) NOT NULL,
    created_at DATETIME NOT NULL,
    PRIMARY KEY (user_id),
    UNIQUE KEY (user_code),
    UNIQUE KEY (email)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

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

CREATE TABLE IF NOT EXISTS emergencies (
    emergency_id INT NOT NULL AUTO_INCREMENT,
    user_id INT NOT NULL,
    department_id INT DEFAULT NULL,
    emergency_type VARCHAR(30) NOT NULL,
    priority VARCHAR(20) NOT NULL,
    location VARCHAR(255) NOT NULL,
    description TEXT NOT NULL,
    affected_people INT NOT NULL,
    status VARCHAR(30) NOT NULL,
    cancellation_reason VARCHAR(500) DEFAULT NULL,
    cancelled_at DATETIME DEFAULT NULL,
    created_at DATETIME NOT NULL,
    updated_at DATETIME NOT NULL,
    PRIMARY KEY (emergency_id),
    KEY (user_id),
    KEY idx_emergencies_department (department_id),
    CONSTRAINT fk_emergencies_user FOREIGN KEY (user_id) REFERENCES users (user_id),
    CONSTRAINT fk_emergencies_department FOREIGN KEY (department_id) REFERENCES service_departments (department_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS resources (
    resource_id INT NOT NULL AUTO_INCREMENT,
    resource_name VARCHAR(100) NOT NULL,
    resource_type VARCHAR(30) NOT NULL,
    resource_status VARCHAR(30) NOT NULL,
    contact_number VARCHAR(20) NOT NULL,
    location VARCHAR(255) NOT NULL,
    patient_capacity INT DEFAULT NULL,
    water_capacity INT DEFAULT NULL,
    team_members INT DEFAULT NULL,
    department_id INT DEFAULT NULL,
    PRIMARY KEY (resource_id),
    KEY idx_resources_department (department_id),
    CONSTRAINT fk_resources_department FOREIGN KEY (department_id) REFERENCES service_departments (department_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS allocations (
    allocation_id INT NOT NULL AUTO_INCREMENT,
    emergency_id INT NOT NULL,
    resource_id INT NOT NULL,
    assigned_at DATETIME NOT NULL,
    released_at DATETIME DEFAULT NULL,
    active TINYINT(1) NOT NULL DEFAULT 1,
    PRIMARY KEY (allocation_id),
    KEY (emergency_id),
    KEY (resource_id),
    CONSTRAINT fk_allocations_emergency FOREIGN KEY (emergency_id) REFERENCES emergencies (emergency_id),
    CONSTRAINT fk_allocations_resource FOREIGN KEY (resource_id) REFERENCES resources (resource_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS notifications (
    notification_id INT NOT NULL AUTO_INCREMENT,
    user_id INT NOT NULL,
    emergency_id INT NOT NULL,
    message TEXT NOT NULL,
    notification_type VARCHAR(50) NOT NULL,
    is_read TINYINT(1) NOT NULL DEFAULT 0,
    created_at DATETIME NOT NULL,
    PRIMARY KEY (notification_id),
    KEY (user_id),
    KEY (emergency_id),
    CONSTRAINT fk_notifications_user FOREIGN KEY (user_id) REFERENCES users (user_id),
    CONSTRAINT fk_notifications_emergency FOREIGN KEY (emergency_id) REFERENCES emergencies (emergency_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS emergency_status_history (
    history_id INT NOT NULL AUTO_INCREMENT,
    emergency_id INT NOT NULL,
    previous_status VARCHAR(30) NOT NULL,
    new_status VARCHAR(30) NOT NULL,
    changed_at DATETIME NOT NULL,
    PRIMARY KEY (history_id),
    KEY (emergency_id),
    CONSTRAINT fk_status_history_emergency FOREIGN KEY (emergency_id) REFERENCES emergencies (emergency_id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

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

INSERT IGNORE INTO service_departments (department_id, department_code, department_name, description, requires_resource) VALUES
(1, 'AMBULANCE_SERVICE', 'Hospital / Ambulance Service', 'Handles medical emergencies and ambulance dispatch', 1),
(2, 'FIRE_DEPARTMENT', 'Fire Department', 'Handles fire emergencies and fire truck dispatch', 1),
(3, 'RESCUE_TEAM', 'Rescue Team', 'Handles rescue operations, disasters, and general emergencies', 1),
(4, 'POLICE_DEPARTMENT', 'Police Department', 'Handles police assistance and law enforcement requests', 0),
(5, 'WOMEN_HELPLINE', 'Women Helpline', 'Handles confidential women safety and helpline assistance requests', 0),
(6, 'SENIOR_CITIZEN_HELPLINE', 'Senior Citizen Helpline', 'Handles senior citizen assistance and welfare emergency requests', 0);

INSERT IGNORE INTO emergency_department_mapping (emergency_type, department_id, required_resource_type) VALUES
('MEDICAL', 1, 'AMBULANCE'),
('FIRE', 2, 'FIRE_TRUCK'),
('RESCUE', 3, 'RESCUE_TEAM'),
('OTHER', 3, 'RESCUE_TEAM'),
('POLICE', 4, NULL),
('WOMEN_HELPLINE', 5, NULL),
('SENIOR_CITIZEN_HELPLINE', 6, NULL);
