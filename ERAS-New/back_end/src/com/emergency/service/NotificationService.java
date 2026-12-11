package com.emergency.service;

import com.emergency.enums.EmergencyType;
import com.emergency.model.EmergencyEscalation;
import com.emergency.model.Notification;
import com.emergency.model.Emergency;
import com.emergency.model.ServiceDepartment;
import com.emergency.storage.DepartmentStorage;
import com.emergency.storage.NotificationStorage;

import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.Set;

public class NotificationService {

    private NotificationStorage notificationStorage;
    private DepartmentStorage departmentStorage;

    public NotificationService(NotificationStorage notificationStorage) {
        this(notificationStorage, new DepartmentStorage());
    }

    public NotificationService(NotificationStorage notificationStorage, DepartmentStorage departmentStorage) {
        this.notificationStorage = notificationStorage;
        this.departmentStorage = departmentStorage != null ? departmentStorage : new DepartmentStorage();
    }

    private static final DateTimeFormatter ESC_TIME_FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    private void createNotification(int userId, int emergencyId, String message, String type) {
        int id = notificationStorage.generateNotificationId();
        Notification notification = new Notification(id, userId, emergencyId, message, type);
        notificationStorage.addNotification(notification);
    }

    private void notifyDepartmentAdmins(Emergency emergency, String message, String notificationType) {
        if (emergency == null || emergency.getDepartmentId() <= 0) {
            return;
        }
        Set<Integer> adminIds = new LinkedHashSet<>(departmentStorage.getAdminUserIdsByDepartment(emergency.getDepartmentId()));
        for (Integer adminId : adminIds) {
            if (adminId != null && adminId != emergency.getUserId()) {
                createNotification(adminId, emergency.getEmergencyId(), message, notificationType);
            }
        }
    }

    public void notifyEmergencyRequested(Emergency emergency) {
        if (emergency != null) {
            createNotification(emergency.getUserId(), emergency.getEmergencyId(),
                    "Your emergency request #" + emergency.getEmergencyId() + " has been submitted and queued for department review.",
                    "REQUEST_SUBMITTED");

            // Notify only admins belonging to the responsible service department
            int deptId = emergency.getDepartmentId();
            if (deptId > 0) {
                ServiceDepartment dept = departmentStorage.findDepartmentById(deptId);
                String deptLabel = dept != null ? dept.getDepartmentName() : ("Department #" + deptId);
                String alertMsg;
                if (emergency.getEmergencyType() == EmergencyType.WOMEN_HELPLINE) {
                    alertMsg = "New " + emergency.getPriority() + " confidential Women Helpline request #"
                            + emergency.getEmergencyId() + " received. Open your department dashboard to review.";
                } else {
                    alertMsg = "New " + emergency.getPriority() + " " + emergency.getEmergencyType()
                            + " emergency request #" + emergency.getEmergencyId() + " at " + emergency.getLocation()
                            + " routed to " + deptLabel + ".";
                }
                notifyDepartmentAdmins(emergency, alertMsg, "NEW_EMERGENCY_ALERT");
            }
        }
    }

    public void notifyEmergencyReported(Emergency emergency) {
        notifyEmergencyRequested(emergency);
    }

    public void notifyEmergencyAccepted(Emergency emergency) {
        if (emergency != null) {
            ServiceDepartment dept = departmentStorage.findDepartmentById(emergency.getDepartmentId());
            boolean reqRes = dept == null || dept.isRequiresResource();
            String msg;
            if (reqRes) {
                msg = "Your emergency request #" + emergency.getEmergencyId() + " has been accepted. A response unit is being assigned.";
            } else {
                String deptLabel = dept.getDepartmentName();
                msg = "Your emergency request #" + emergency.getEmergencyId() + " has been accepted by " + deptLabel + ". Assistance is underway.";
            }
            createNotification(emergency.getUserId(), emergency.getEmergencyId(), msg, "REQUEST_ACCEPTED");
        }
    }

    public void notifyEmergencyRejected(Emergency emergency) {
        if (emergency != null) {
            createNotification(emergency.getUserId(), emergency.getEmergencyId(),
                    "Your emergency request #" + emergency.getEmergencyId() + " has been declined by the department administrator.",
                    "REQUEST_REJECTED");
        }
    }

    public void notifyResourceAssigned(Emergency emergency) {
        if (emergency != null) {
            createNotification(emergency.getUserId(), emergency.getEmergencyId(),
                    "A response unit has been assigned and dispatched to emergency #" + emergency.getEmergencyId() + ".",
                    "RESOURCE_ASSIGNED");
        }
    }

    public void notifyStatusChanged(Emergency emergency) {
        if (emergency != null) {
            createNotification(emergency.getUserId(), emergency.getEmergencyId(),
                    "Emergency request #" + emergency.getEmergencyId() + " status updated to " + emergency.getStatus() + ".",
                    "STATUS_CHANGED");
        }
    }

    public void notifyEmergencyResolved(Emergency emergency) {
        if (emergency != null) {
            createNotification(emergency.getUserId(), emergency.getEmergencyId(),
                    "Emergency request #" + emergency.getEmergencyId() + " has been marked as RESOLVED.",
                    "EMERGENCY_RESOLVED");
        }
    }

    public void notifyEmergencyCancelled(Emergency emergency) {
        if (emergency != null) {
            createNotification(emergency.getUserId(), emergency.getEmergencyId(),
                    "Emergency request #" + emergency.getEmergencyId() + " has been CANCELLED.",
                    "EMERGENCY_CANCELLED");
        }
    }

    public void notifyEmergencyCancelledToAdmins(Emergency emergency) {
        if (emergency != null) {
            String reason = emergency.getCancellationReason() != null && !emergency.getCancellationReason().trim().isEmpty()
                    ? emergency.getCancellationReason().trim()
                    : "Cancelled by citizen";
            String msg = "Emergency request #" + emergency.getEmergencyId() + " (" + emergency.getEmergencyType()
                    + ") has been CANCELLED by the citizen. Reason: " + reason;
            notifyDepartmentAdmins(emergency, msg, "EMERGENCY_CANCELLED");
        }
    }

    public void notifyEmergencyUpdatedToAdmins(Emergency emergency) {
        if (emergency != null) {
            String msg;
            if (emergency.getEmergencyType() == EmergencyType.WOMEN_HELPLINE) {
                msg = "Confidential Women Helpline request #" + emergency.getEmergencyId()
                        + " has been updated by the citizen. Open your department dashboard to view the latest details.";
            } else {
                msg = "Emergency request #" + emergency.getEmergencyId() + " (" + emergency.getEmergencyType()
                        + ") has been updated by the citizen. Please review the latest details.";
            }
            notifyDepartmentAdmins(emergency, msg, "REQUEST_UPDATED");
        }
    }

    public void notifyEmergencyEscalatedToAdmins(Emergency emergency, EmergencyEscalation escalation) {
        if (emergency != null && escalation != null) {
            String timeStr = escalation.getEscalatedAt() != null
                    ? escalation.getEscalatedAt().format(ESC_TIME_FMT)
                    : "N/A";
            String msg = "EMERGENCY ESCALATION: Request #" + emergency.getEmergencyId()
                    + " (" + emergency.getEmergencyType() + ") was escalated on " + timeStr
                    + ". Reason: " + escalation.getEscalationReason();
            notifyDepartmentAdmins(emergency, msg, "EMERGENCY_ESCALATED");
        }
    }

    public ArrayList<Notification> getUserNotifications(int userId) {
        return notificationStorage.getNotificationsByUserId(userId);
    }

    public ArrayList<Notification> getUnreadNotifications(int userId) {
        return notificationStorage.getUnreadNotifications(userId);
    }

    public boolean markAsRead(int notificationId, int userId) {
        return notificationStorage.markNotificationAsRead(notificationId, userId);
    }

    public int markAllAsRead(int userId) {
        return notificationStorage.markAllNotificationsAsRead(userId);
    }
}
