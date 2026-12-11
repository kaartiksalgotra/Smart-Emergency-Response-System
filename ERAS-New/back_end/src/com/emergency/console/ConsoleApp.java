package com.emergency.console;

import com.emergency.enums.EmergencyStatus;
import com.emergency.enums.EmergencyType;
import com.emergency.enums.PriorityLevel;
import com.emergency.enums.ResourceStatus;
import com.emergency.enums.ResourceType;
import com.emergency.enums.UserRole;
import com.emergency.model.Allocation;
import com.emergency.model.Ambulance;
import com.emergency.model.Emergency;
import com.emergency.model.EmergencyEscalation;
import com.emergency.model.EmergencyStatusHistory;
import com.emergency.model.FireTruck;
import com.emergency.model.Notification;
import com.emergency.model.RescueTeam;
import com.emergency.model.Resource;
import com.emergency.model.ServiceDepartment;
import com.emergency.model.User;
import com.emergency.service.AllocationService;
import com.emergency.service.AuthenticationService;
import com.emergency.service.DashboardService;
import com.emergency.service.DepartmentService;
import com.emergency.service.EmergencyService;
import com.emergency.service.NotificationService;
import com.emergency.service.ResourceService;
import com.emergency.service.UserService;
import com.emergency.storage.AllocationStorage;
import com.emergency.storage.DepartmentStorage;
import com.emergency.storage.EmergencyStorage;
import com.emergency.storage.NotificationStorage;
import com.emergency.storage.ResourceStorage;
import com.emergency.threading.EmergencyProcessor;
import com.emergency.threading.EmergencyQueue;
import com.emergency.util.DatabaseConnection;

import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Scanner;

/**
 * Interactive Console Interface for the Smart Emergency Response and Resource
 * Allocation System (ERAS).
 * Provides full feature parity with the previous graphical user interface in a
 * smooth, terminal-friendly experience.
 */
public class ConsoleApp {

    private final UserService userService;
    private final AuthenticationService authenticationService;
    private final EmergencyService emergencyService;
    private final ResourceService resourceService;
    private final AllocationService allocationService;
    private final NotificationService notificationService;
    private final DashboardService dashboardService;
    private final DepartmentService departmentService;
    private final EmergencyStorage emergencyStorage;
    private final ResourceStorage resourceStorage;
    private final AllocationStorage allocationStorage;
    private final NotificationStorage notificationStorage;

    private final EmergencyQueue emergencyQueue;
    private final EmergencyProcessor emergencyProcessor;

    private final Scanner scanner;
    private User currentUser = null;
    private boolean isRunning = true;

    private static final DateTimeFormatter DATE_FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    public ConsoleApp(
            UserService userService,
            AuthenticationService authenticationService,
            EmergencyService emergencyService,
            ResourceService resourceService,
            AllocationService allocationService,
            NotificationService notificationService,
            DashboardService dashboardService,
            EmergencyStorage emergencyStorage,
            ResourceStorage resourceStorage,
            AllocationStorage allocationStorage,
            NotificationStorage notificationStorage,
            EmergencyQueue emergencyQueue,
            EmergencyProcessor emergencyProcessor) {
        this(userService, authenticationService, emergencyService, resourceService, allocationService,
                notificationService, dashboardService, new DepartmentService(new DepartmentStorage()),
                emergencyStorage, resourceStorage, allocationStorage, notificationStorage,
                emergencyQueue, emergencyProcessor);
    }

    public ConsoleApp(
            UserService userService,
            AuthenticationService authenticationService,
            EmergencyService emergencyService,
            ResourceService resourceService,
            AllocationService allocationService,
            NotificationService notificationService,
            DashboardService dashboardService,
            DepartmentService departmentService,
            EmergencyStorage emergencyStorage,
            ResourceStorage resourceStorage,
            AllocationStorage allocationStorage,
            NotificationStorage notificationStorage,
            EmergencyQueue emergencyQueue,
            EmergencyProcessor emergencyProcessor) {

        this.userService = userService;
        this.authenticationService = authenticationService;
        this.emergencyService = emergencyService;
        this.resourceService = resourceService;
        this.allocationService = allocationService;
        this.notificationService = notificationService;
        this.dashboardService = dashboardService;
        this.departmentService = departmentService;
        this.emergencyStorage = emergencyStorage;
        this.resourceStorage = resourceStorage;
        this.allocationStorage = allocationStorage;
        this.notificationStorage = notificationStorage;
        this.emergencyQueue = emergencyQueue;
        this.emergencyProcessor = emergencyProcessor;

        this.scanner = new Scanner(System.in);
    }

    public void start() {
        printBanner();
        while (isRunning) {
            if (currentUser == null) {
                showMainMenu();
            } else if (currentUser.getRole() == UserRole.ADMIN) {
                showAdminMenu();
            } else {
                showCitizenMenu();
            }
        }
        shutdown();
    }

    private void printBanner() {
        System.out.println();
        System.out.println("================================================================================");
        System.out.println("   SMART EMERGENCY RESPONSE AND RESOURCE ALLOCATION SYSTEM (ERAS)");
        System.out.println("================================================================================");
        boolean dbOk = DatabaseConnection.isAvailable();
        System.out.println(" * Storage Engine : "
                + (dbOk ? "[MySQL Database Connected]" : "[Standalone Mode - In-Memory Storage Active]"));
        System.out.println(" * Core Services  : [Authentication, Emergency Routing, Queue, Fleet, Notifications]");
        System.out.println(" * Queue Worker   : [Background Priority Queue Processor Running]");
        System.out.println("================================================================================");
    }

    // ==========================================
    // 1. MAIN / AUTHENTICATION MENU
    // ==========================================

    private void showMainMenu() {
        System.out.println("\n----------------- [ MAIN MENU ] -----------------");
        System.out.println(" 1. Account Login");
        System.out.println(" 2. Registration");
        System.out.println(" 3. Default Credentials & System Guide");
        System.out.println(" 4. Exit Application");
        System.out.println("-------------------------------------------------");
        System.out.print("Select an option (1-4): ");

        String choice = scanner.nextLine().trim();
        switch (choice) {
            case "1":
                handleLogin();
                break;
            case "2":
                handleRegister();
                break;
            case "3":
                showCredentialsHelp();
                break;
            case "4":
                System.out.println("\nExiting Emergency Response and Resource Allocation System. Goodbye.");
                isRunning = false;
                break;
            default:
                System.out.println("[!] Invalid selection. Please enter a number from 1 to 4.");
        }
    }

    private void handleLogin() {
        System.out.println("\n--- [ ACCOUNT LOGIN ] ---");
        System.out.println("Select Login Type:");
        System.out.println(" 1. Citizen Login");
        System.out.println(" 2. Administrator Login");
        System.out.println(" 0. Back to Main Menu");
        System.out.print("Select an option (0-2): ");
        String roleInput = scanner.nextLine().trim();

        if (isBackInput(roleInput)) {
            return;
        }
        if (!roleInput.equals("1") && !roleInput.equals("2")) {
            System.out.println(
                    "[!] Invalid selection. Please enter 1 for Citizen Login, 2 for Administrator Login, or 0 to go back.");
            return;
        }

        UserRole selectedRole = roleInput.equals("2") ? UserRole.ADMIN : UserRole.USER;
        String roleLabel = selectedRole == UserRole.ADMIN ? "Administrator" : "Citizen";
        System.out.println("Selected role: " + roleLabel);

        System.out.print("Enter User ID or Email (0 to Back): ");
        String identifier = scanner.nextLine().trim();
        if (isBackInput(identifier)) {
            return;
        }
        if (identifier.isEmpty()) {
            System.out.println("[!] User ID or Email cannot be empty.");
            return;
        }

        System.out.print("Enter Password (0 to Back): ");
        String password = scanner.nextLine();
        if (isBackInput(password)) {
            return;
        }

        String validationError = authenticationService.validateLogin(identifier, password, selectedRole);
        if (validationError != null) {
            System.out.println("\n[ERROR] " + validationError);
            return;
        }

        User user = authenticationService.login(identifier, password, selectedRole);
        if (user != null) {
            currentUser = user;
            if (user.getRole() == UserRole.ADMIN) {
                System.out.println("\n[SUCCESS] Login successful. Welcome, " + user.getName()
                        + " (" + user.getUserCode() + ") | Department: " + getCurrentAdminDepartmentName());
            } else {
                System.out.println(
                        "\n[SUCCESS] Login successful. Welcome, " + user.getName() + " (" + user.getUserCode() + ")");
            }
        } else {
            System.out.println("\n[ERROR] Invalid credentials. Please try again.");
        }
    }

    private void handleRegister() {
        System.out.println("\n--- [ ACCOUNT REGISTRATION ] ---");
        System.out.print("Enter Full Name (0 to Back): ");
        String name = scanner.nextLine().trim();
        if (isBackInput(name)) {
            System.out.println("[!] Registration cancelled. Returning to Main Menu.");
            return;
        }

        System.out.print("Enter Email Address (0 to Back): ");
        String email = scanner.nextLine().trim();
        if (isBackInput(email)) {
            System.out.println("[!] Registration cancelled. Returning to Main Menu.");
            return;
        }

        System.out.print("Enter Phone Number (10 digits, 0 to Back): ");
        String phone = scanner.nextLine().trim();
        if (isBackInput(phone)) {
            System.out.println("[!] Registration cancelled. Returning to Main Menu.");
            return;
        }

        System.out.print("Enter Password (min 6 characters, 0 to Back): ");
        String password = scanner.nextLine();
        if (isBackInput(password)) {
            System.out.println("[!] Registration cancelled. Returning to Main Menu.");
            return;
        }

        System.out.print("Confirm Password (0 to Back): ");
        String confirmPassword = scanner.nextLine();
        if (isBackInput(confirmPassword)) {
            System.out.println("[!] Registration cancelled. Returning to Main Menu.");
            return;
        }

        if (!password.equals(confirmPassword)) {
            System.out.println("\n[ERROR] Passwords do not match. Please try again.");
            return;
        }

        System.out.println("Select Account Type:");
        System.out.println(" 1. Citizen");
        System.out.println(" 2. Administrator");
        System.out.println(" 0. Back to Main Menu");
        System.out.print("Select an option (0-2) [default 1]: ");
        String roleChoice = scanner.nextLine().trim();

        if (isBackInput(roleChoice)) {
            System.out.println("[!] Registration cancelled. Returning to Main Menu.");
            return;
        }

        UserRole role;
        if (roleChoice.isEmpty() || roleChoice.equals("1")) {
            role = UserRole.USER;
        } else if (roleChoice.equals("2")) {
            role = UserRole.ADMIN;
        } else {
            System.out.println("\n[ERROR] Invalid account type. Please enter 1, 2, or 0.");
            return;
        }

        int departmentId = 0;
        if (role == UserRole.ADMIN) {
            ArrayList<ServiceDepartment> departments = departmentService.getAllDepartments();
            if (departments.isEmpty()) {
                System.out.println("\n[ERROR] No service departments are available in the system.");
                return;
            }
            System.out.println("\nSelect Administrator Department:");
            for (int i = 0; i < departments.size(); i++) {
                System.out.println(" " + (i + 1) + ". " + departments.get(i).getDepartmentName());
            }
            System.out.println(" 0. Back to Main Menu");
            System.out.print("Select department (0-" + departments.size() + "): ");
            String deptChoice = scanner.nextLine().trim();
            if (isBackInput(deptChoice)) {
                System.out.println("[!] Administrator registration cancelled. Returning to Main Menu.");
                return;
            }
            int deptIdx;
            try {
                deptIdx = Integer.parseInt(deptChoice);
                if (deptIdx < 1 || deptIdx > departments.size()) {
                    System.out.println("\n[ERROR] Invalid department selection. Registration cancelled.");
                    return;
                }
                departmentId = departments.get(deptIdx - 1).getDepartmentId();
            } catch (NumberFormatException e) {
                System.out.println("\n[ERROR] Invalid department selection. Please enter a valid number.");
                return;
            }
        }

        try {
            User newUser = userService.registerUser(name, email, phone, password, role, departmentId);
            System.out.println("\n[SUCCESS] Account registered successfully.");
            System.out.println(" User ID    : " + newUser.getUserCode());
            if (newUser.getRole() == UserRole.ADMIN) {
                System.out.println(" Department : " + newUser.getDepartmentName());
            }
            System.out.println(" You may now sign in using your User ID or Email.");
        } catch (IllegalArgumentException e) {
            System.out.println("\n[ERROR] Registration failed: " + e.getMessage());
        }
    }

    private void showCredentialsHelp() {
        System.out.println("\n========================================================");
        System.out.println("         DEFAULT CREDENTIALS & SYSTEM GUIDE");
        System.out.println("========================================================");
        System.out.println(" 1. Administrator Account:");
        System.out.println("    - User ID    : ADMIN001  or  admin@emergency.com");
        System.out.println("    - Password   : Admin123");
        System.out.println("    - Role       : Administrator");
        System.out.println("    - Department : Hospital / Ambulance Service");
        System.out.println(" 2. Citizen Account:");
        System.out.println("    - User ID    : USER001   or  user@emergency.com");
        System.out.println("    - Password   : User123");
        System.out.println("    - Role       : Citizen");
        System.out.println("--------------------------------------------------------");
        System.out.println(" Note: You can also register new Citizen or Department");
        System.out.println("       Administrator accounts (Hospital / Ambulance");
        System.out.println("       Service, Fire Department, Rescue Team, Police");
        System.out.println("       Department, Women Helpline, or Senior Citizen");
        System.out.println("       Helpline) from Main Menu -> Registration.");
        System.out.println("========================================================");
        waitForBack("Main Menu");
    }

    // ==========================================
    // 2. CITIZEN USER MENU & FEATURES
    // ==========================================

    private void showCitizenMenu() {
        int unread = notificationService.getUnreadNotifications(currentUser.getUserId()).size();
        String notifBadge = unread > 0 ? " (" + unread + " unread)" : "";

        System.out.println("\n========================================================");
        System.out.println(" CITIZEN PORTAL | User: " + currentUser.getName() + " [" + currentUser.getUserCode() + "]");
        System.out.println("========================================================");
        System.out.println(" 1. Citizen Dashboard");
        System.out.println(" 2. Report New Emergency");
        System.out.println(" 3. My Emergency Requests");
        System.out.println(" 4. Track Emergency Status");
        System.out.println(" 5. Notifications" + notifBadge);
        System.out.println(" 6. Mark Notifications as Read");
        System.out.println(" 7. Cancel Emergency Request");
        System.out.println(" 8. Edit Emergency Request");
        System.out.println(" 9. My Profile");
        System.out.println(" 10. Logout");
        System.out.println("--------------------------------------------------------");
        System.out.print("Select an option (1-10): ");

        String choice = scanner.nextLine().trim();
        switch (choice) {
            case "1":
                showCitizenDashboardSummary();
                break;
            case "2":
                handleReportEmergency();
                break;
            case "3":
                showCitizenEmergencies();
                break;
            case "4":
                showEmergencyDetailsPrompt("Citizen Menu");
                break;
            case "5":
                showCitizenNotifications();
                break;
            case "6":
                handleMarkNotificationsRead();
                break;
            case "7":
                handleCancelEmergency();
                break;
            case "8":
                handleEditEmergency();
                break;
            case "9":
                showUserProfile();
                break;
            case "10":
                System.out.println("\nYou have been logged out from the Citizen session.");
                currentUser = null;
                break;
            default:
                System.out.println("[!] Invalid selection. Please enter a number from 1 to 10.");
        }
    }

    private void showCitizenDashboardSummary() {
        ArrayList<Emergency> myEmergencies = emergencyService.getEmergenciesByUserId(currentUser.getUserId());
        int total = myEmergencies.size();
        int pending = 0;
        int inProgress = 0;
        int resolved = 0;
        int cancelled = 0;

        for (Emergency em : myEmergencies) {
            if (em.getStatus() == EmergencyStatus.REQUESTED || em.getStatus() == EmergencyStatus.ACCEPTED) {
                pending++;
            } else if (em.getStatus() == EmergencyStatus.ASSIGNED || em.getStatus() == EmergencyStatus.IN_PROGRESS) {
                inProgress++;
            } else if (em.getStatus() == EmergencyStatus.RESOLVED) {
                resolved++;
            } else if (em.getStatus() == EmergencyStatus.CANCELLED) {
                cancelled++;
            }
        }

        int unreadNotifs = notificationService.getUnreadNotifications(currentUser.getUserId()).size();

        System.out.println("\n+-------------------------------------------------------------+");
        System.out.println("|                      CITIZEN DASHBOARD                      |");
        System.out.println("+-------------------------------------------------------------+");
        System.out.printf("| Total Requests Submitted     : %-28d |\n", total);
        System.out.printf("| Pending Department Review    : %-28d |\n", pending);
        System.out.printf("| Active / In-Progress         : %-28d |\n", inProgress);
        System.out.printf("| Resolved                     : %-28d |\n", resolved);
        System.out.printf("| Cancelled                    : %-28d |\n", cancelled);
        System.out.printf("| Unread Notifications         : %-28d |\n", unreadNotifs);
        System.out.println("+-------------------------------------------------------------+");

        if (!myEmergencies.isEmpty()) {
            System.out.println("\n--- Recent Emergency Requests (Latest 3) ---");
            int limit = Math.min(3, myEmergencies.size());
            for (int i = 0; i < limit; i++) {
                Emergency em = myEmergencies.get(i);
                System.out.printf("  #%-3d | %-23s | %-8s | %-12s | %s\n",
                        em.getEmergencyId(), em.getEmergencyType(), em.getPriority(), em.getStatus(), em.getLocation());
            }
        }
        waitForBack("Citizen Menu");
    }

    private void handleReportEmergency() {
        System.out.println("\n========================================================");
        System.out.println("                 REPORT NEW EMERGENCY");
        System.out.println("========================================================");

        System.out.println("Select Emergency Type:");
        System.out.println(" 1. Medical Emergency       (Hospital / Ambulance Service)");
        System.out.println(" 2. Fire Emergency          (Fire Department response)");
        System.out.println(" 3. Rescue Emergency        (Rescue Team response)");
        System.out.println(" 4. Police Assistance       (Police Department response)");
        System.out.println(" 5. Women Helpline          (Confidential Women Helpline support)");
        System.out.println(" 6. Senior Citizen Helpline (Senior Citizen Helpline support)");
        System.out.println(" 7. Other Emergency         (General public distress)");
        System.out.println(" 0. Back to Citizen Menu");
        System.out.print("Select an option (0-7): ");
        String typeChoice = scanner.nextLine().trim();
        if (isBackInput(typeChoice)) {
            System.out.println("[!] Emergency submission cancelled. Returning to Citizen Menu.");
            return;
        }
        EmergencyType type;
        switch (typeChoice) {
            case "1":
                type = EmergencyType.MEDICAL;
                break;
            case "2":
                type = EmergencyType.FIRE;
                break;
            case "3":
                type = EmergencyType.RESCUE;
                break;
            case "4":
                type = EmergencyType.POLICE;
                break;
            case "5":
                type = EmergencyType.WOMEN_HELPLINE;
                break;
            case "6":
                type = EmergencyType.SENIOR_CITIZEN_HELPLINE;
                break;
            case "7":
                type = EmergencyType.OTHER;
                break;
            default:
                System.out.println("[!] Invalid emergency type selection.");
                return;
        }

        System.out.println("\nSelect Priority Level:");
        System.out.println(" 1. LOW        (Minor non-life-threatening situation)");
        System.out.println(" 2. MEDIUM     (Moderate incident needing timely response)");
        System.out.println(" 3. HIGH       (Urgent situation with severe threat)");
        System.out.println(" 4. CRITICAL   (Immediate threat to life or major incident)");
        System.out.println(" 0. Back to Citizen Menu");
        System.out.print("Select an option (0-4): ");
        String prioChoice = scanner.nextLine().trim();
        if (isBackInput(prioChoice)) {
            System.out.println("[!] Emergency submission cancelled. Returning to Citizen Menu.");
            return;
        }
        PriorityLevel priority;
        switch (prioChoice) {
            case "1":
                priority = PriorityLevel.LOW;
                break;
            case "2":
                priority = PriorityLevel.MEDIUM;
                break;
            case "3":
                priority = PriorityLevel.HIGH;
                break;
            case "4":
                priority = PriorityLevel.CRITICAL;
                break;
            default:
                System.out.println("[!] Invalid priority level selection.");
                return;
        }

        System.out.print("\nEnter Incident Location (0 to Back): ");
        String location = scanner.nextLine().trim();
        if (isBackInput(location)) {
            System.out.println("[!] Emergency submission cancelled. Returning to Citizen Menu.");
            return;
        }
        if (location.isEmpty()) {
            System.out.println("[!] Location cannot be empty.");
            return;
        }

        System.out.print("Enter Incident Description (0 to Back): ");
        String description = scanner.nextLine().trim();
        if (isBackInput(description)) {
            System.out.println("[!] Emergency submission cancelled. Returning to Citizen Menu.");
            return;
        }
        if (description.isEmpty()) {
            System.out.println("[!] Description cannot be empty.");
            return;
        }

        System.out.print("Enter Number of Affected People (0 to Back): ");
        String affectedStr = scanner.nextLine().trim();
        if (isBackInput(affectedStr)) {
            System.out.println("[!] Emergency submission cancelled. Returning to Citizen Menu.");
            return;
        }
        int affected;
        try {
            affected = Integer.parseInt(affectedStr);
            if (affected < 1) {
                System.out.println("[!] Number of affected people must be at least 1.");
                return;
            }
        } catch (NumberFormatException e) {
            System.out.println("[!] Invalid input. Please enter a whole number for affected people.");
            return;
        }

        try {
            Emergency emergency = emergencyService.reportEmergency(
                    currentUser, type, priority, location, description, affected);

            notificationService.notifyEmergencyReported(emergency);
            emergencyProcessor.addEmergency(emergency);

            ServiceDepartment routedDept = departmentService.getDepartmentById(emergency.getDepartmentId());
            String deptLabel = routedDept != null ? routedDept.getDepartmentName() : "Assigned Department";

            System.out.println("\n========================================================");
            System.out.println(" [SUCCESS] Emergency request submitted successfully.");
            System.out.println(" Emergency ID : #" + emergency.getEmergencyId());
            System.out.println(" Status       : " + emergency.getStatus() + " (Queued for department review)");
            System.out.println(" Priority     : " + emergency.getPriority());
            System.out.println(" Type         : " + emergency.getEmergencyType());
            System.out.println(" Routed To    : " + deptLabel);
            System.out.println(" Updates will appear in Track Emergency Status and Notifications.");
            System.out.println("========================================================");
            waitForBack("Citizen Menu");
        } catch (Exception e) {
            System.out.println("\n[ERROR] Unable to submit emergency request: " + e.getMessage());
        }
    }

    private void showCitizenEmergencies() {
        ArrayList<Emergency> list = emergencyService.getEmergenciesByUserId(currentUser.getUserId());
        System.out.println(
                "\n==========================================================================================");
        System.out.println("                                MY EMERGENCY REQUESTS");
        System.out
                .println("==========================================================================================");
        if (list.isEmpty()) {
            System.out.println(" No emergency records found for your account.");
            System.out.println(
                    "==========================================================================================");
            waitForBack("Citizen Menu");
            return;
        }

        System.out.printf("%-4s | %-23s | %-9s | %-12s | %-6s | %-16s | %-15s\n",
                "ID", "TYPE", "PRIORITY", "STATUS", "PEOPLE", "REPORTED AT", "RESPONSE UNIT");
        System.out.println(
                "-----+-------------------------+-----------+--------------+--------+------------------+----------------");

        for (Emergency em : list) {
            String assignedUnit = getAssignedResourceDisplay(em);
            String createdAtStr = em.getCreatedAt() != null ? em.getCreatedAt().format(DATE_FMT) : "N/A";
            System.out.printf("#%-3d | %-23s | %-9s | %-12s | %-6d | %-16s | %-15s\n",
                    em.getEmergencyId(),
                    em.getEmergencyType(),
                    em.getPriority(),
                    em.getStatus(),
                    em.getAffectedPeople(),
                    createdAtStr,
                    assignedUnit);
        }
        System.out
                .println("==========================================================================================");
        waitForBack("Citizen Menu");
    }

    private void printCitizenEmergencySummaryTable(ArrayList<Emergency> list) {
        System.out.printf("%-4s | %-23s | %-12s | %-16s | %-28s\n",
                "ID", "TYPE", "STATUS", "SUBMITTED AT", "DESCRIPTION");
        System.out.println(
                "-----+-------------------------+--------------+------------------+-----------------------------");
        for (Emergency em : list) {
            String createdAtStr = em.getCreatedAt() != null ? em.getCreatedAt().format(DATE_FMT) : "N/A";
            System.out.printf("#%-3d | %-23s | %-12s | %-16s | %-28s\n",
                    em.getEmergencyId(),
                    em.getEmergencyType(),
                    em.getStatus(),
                    createdAtStr,
                    truncate(em.getDescription(), 28));
        }
        System.out
                .println("==========================================================================================");
    }

    private void handleCancelEmergency() {
        ArrayList<Emergency> list = emergencyService.getEmergenciesByUserId(currentUser.getUserId());
        System.out.println(
                "\n==========================================================================================");
        System.out.println("                                CANCEL EMERGENCY REQUEST");
        System.out
                .println("==========================================================================================");
        if (list.isEmpty()) {
            System.out.println(" No emergency requests found for your account.");
            System.out.println(
                    "==========================================================================================");
            waitForBack("Citizen Menu");
            return;
        }
        printCitizenEmergencySummaryTable(list);

        System.out.print("Enter Emergency ID to cancel (0 to Back): ");
        String idInput = scanner.nextLine().trim();
        if (isBackInput(idInput)) {
            return;
        }

        int emergencyId;
        try {
            emergencyId = Integer.parseInt(idInput);
        } catch (NumberFormatException e) {
            System.out.println("[!] Invalid ID format. Please enter a numeric Emergency ID.");
            waitForBack("Citizen Menu");
            return;
        }

        String errorMsg = emergencyService.validateCancellation(emergencyId, currentUser.getUserId());
        if (errorMsg != null) {
            System.out.println("[!] " + errorMsg);
            waitForBack("Citizen Menu");
            return;
        }

        Emergency target = emergencyService.getEmergencyById(emergencyId);
        System.out.println("\nSelected Emergency #" + target.getEmergencyId() + " (" + target.getEmergencyType() + ")");
        System.out.println(" Current Status : " + target.getStatus());
        System.out.println(" Description    : " + target.getDescription());

        String reason;
        while (true) {
            System.out.print("Enter Cancellation Reason (0 to Back): ");
            reason = scanner.nextLine().trim();
            if (isBackInput(reason)) {
                System.out.println("[!] Cancellation aborted. Returning to Citizen Menu.");
                return;
            }
            if (!reason.isEmpty()) {
                break;
            }
            System.out.println("[!] Cancellation reason cannot be empty. Please enter a valid reason.");
        }

        System.out.print("Are you sure you want to cancel emergency #" + emergencyId + "? (Y/N, 0 to Back): ");
        String confirm = scanner.nextLine().trim().toUpperCase();
        if (isBackInput(confirm) || !confirm.equals("Y")) {
            System.out.println("[!] Cancellation aborted. Emergency #" + emergencyId + " remains active.");
            waitForBack("Citizen Menu");
            return;
        }

        if (emergencyService.cancelEmergency(emergencyId, currentUser.getUserId(), reason)) {
            emergencyQueue.removeEmergency(emergencyId);
            Emergency cancelled = emergencyService.getEmergencyById(emergencyId);
            notificationService.notifyEmergencyCancelled(cancelled);
            notificationService.notifyEmergencyCancelledToAdmins(cancelled);
            System.out.println("\n[SUCCESS] Emergency request #" + emergencyId + " has been cancelled.");
        } else {
            System.out.println("\n[ERROR] Unable to cancel emergency request #" + emergencyId + ".");
        }
        waitForBack("Citizen Menu");
    }

    private void handleEditEmergency() {
        ArrayList<Emergency> list = emergencyService.getEmergenciesByUserId(currentUser.getUserId());
        System.out.println(
                "\n==========================================================================================");
        System.out.println("                                EDIT EMERGENCY REQUEST");
        System.out
                .println("==========================================================================================");
        if (list.isEmpty()) {
            System.out.println(" No emergency requests found for your account.");
            System.out.println(
                    "==========================================================================================");
            waitForBack("Citizen Menu");
            return;
        }
        printCitizenEmergencySummaryTable(list);

        System.out.print("Enter Emergency ID to edit (0 to Back): ");
        String idInput = scanner.nextLine().trim();
        if (isBackInput(idInput)) {
            return;
        }

        int emergencyId;
        try {
            emergencyId = Integer.parseInt(idInput);
        } catch (NumberFormatException e) {
            System.out.println("[!] Invalid ID format. Please enter a numeric Emergency ID.");
            waitForBack("Citizen Menu");
            return;
        }

        String errorMsg = emergencyService.validateEdit(emergencyId, currentUser.getUserId());
        if (errorMsg != null) {
            System.out.println("[!] " + errorMsg);
            waitForBack("Citizen Menu");
            return;
        }

        Emergency current = emergencyService.getEmergencyById(emergencyId);
        System.out.println("\n--- Current Emergency Details #" + current.getEmergencyId() + " ---");
        System.out.println(" Emergency Type  : " + current.getEmergencyType() + " (Locked)");
        System.out.println(" Priority Level  : " + current.getPriority() + " (Locked)");
        System.out.println(" Current Status  : " + current.getStatus() + " (Locked)");
        System.out.println(" Location        : " + current.getLocation());
        System.out.println(" Description     : " + current.getDescription());
        System.out.println(" Affected People : " + current.getAffectedPeople());
        System.out.println("--------------------------------------------------------");

        String newLocation;
        while (true) {
            System.out.print("Enter Updated Location (0 to Back): ");
            newLocation = scanner.nextLine().trim();
            if (isBackInput(newLocation)) {
                System.out.println("[!] Edit cancelled. No changes were saved.");
                return;
            }
            if (!newLocation.isEmpty()) {
                break;
            }
            System.out.println("[!] Location cannot be empty. Please enter a valid location.");
        }

        String newDescription;
        while (true) {
            System.out.print("Enter Updated Description (0 to Back): ");
            newDescription = scanner.nextLine().trim();
            if (isBackInput(newDescription)) {
                System.out.println("[!] Edit cancelled. No changes were saved.");
                return;
            }
            if (!newDescription.isEmpty()) {
                break;
            }
            System.out.println("[!] Description cannot be empty. Please enter a valid description.");
        }

        int newAffectedPeople;
        while (true) {
            System.out.print("Enter Updated Number of Affected People (0 to Back): ");
            String countStr = scanner.nextLine().trim();
            if (isBackInput(countStr)) {
                System.out.println("[!] Edit cancelled. No changes were saved.");
                return;
            }
            try {
                newAffectedPeople = Integer.parseInt(countStr);
                if (newAffectedPeople >= 1) {
                    break;
                }
                System.out.println("[!] Affected people count must be at least 1.");
            } catch (NumberFormatException e) {
                System.out.println("[!] Invalid number. Please enter a whole number (1 or greater).");
            }
        }

        if (emergencyService.editEmergencyRequest(emergencyId, currentUser.getUserId(), newLocation, newDescription,
                newAffectedPeople)) {
            Emergency updated = emergencyService.getEmergencyById(emergencyId);
            if (updated != null) {
                emergencyQueue.removeEmergency(emergencyId);
                emergencyQueue.addEmergency(updated);
                notificationService.notifyEmergencyUpdatedToAdmins(updated);
            }
            System.out.println("\n[SUCCESS] Emergency request #" + emergencyId + " updated successfully.");
        } else {
            System.out.println("\n[ERROR] Failed to update emergency request #" + emergencyId + ".");
        }
        waitForBack("Citizen Menu");
    }

    private void showEmergencyDetailsPrompt(String previousMenuLabel) {
        System.out.println("\n--- [ TRACK EMERGENCY STATUS ] ---");
        System.out.print("Enter Emergency ID to track status and timeline (0 to Back): ");
        String input = scanner.nextLine().trim();
        if (isBackInput(input)) {
            return;
        }
        try {
            int id = Integer.parseInt(input);
            Emergency em;
            if (currentUser.getRole() == UserRole.ADMIN) {
                em = emergencyService.getEmergencyByIdForDepartment(id, currentUser.getDepartmentId());
                if (em == null) {
                    if (emergencyService.getEmergencyById(id) != null) {
                        System.out.println(
                                "[!] Access denied. Emergency request #" + id + " belongs to another department.");
                    } else {
                        System.out.println("[!] Emergency request #" + id + " was not found.");
                    }
                    waitForBack(previousMenuLabel);
                    return;
                }
            } else {
                em = emergencyService.getEmergencyById(id);
                if (em == null) {
                    System.out.println("[!] Emergency request #" + id + " was not found.");
                    waitForBack(previousMenuLabel);
                    return;
                }
                if (em.getUserId() != currentUser.getUserId()) {
                    System.out.println("[!] Access denied. You may only view your own emergency requests.");
                    waitForBack(previousMenuLabel);
                    return;
                }
            }
            displayEmergencyDetails(em);
            waitForBack(previousMenuLabel);
        } catch (NumberFormatException e) {
            System.out.println("[!] Invalid ID format. Please enter a numeric ID.");
            waitForBack(previousMenuLabel);
        }
    }

    private void displayEmergencyDetails(Emergency em) {
        ServiceDepartment dept = departmentService.getDepartmentById(em.getDepartmentId());
        String deptName = dept != null ? dept.getDepartmentName() : "N/A";
        System.out.println("\n========================================================");
        System.out.println("            EMERGENCY DETAILS #" + em.getEmergencyId());
        System.out.println("========================================================");
        System.out.println(" Emergency ID    : #" + em.getEmergencyId());
        System.out.println(" Reporter User ID: " + em.getUserId());
        System.out.println(" Emergency Type  : " + em.getEmergencyType());
        System.out.println(" Department      : " + deptName);
        System.out.println(" Priority Level  : " + em.getPriority());
        System.out.println(" Current Status  : " + em.getStatus());
        System.out.println(" Location        : " + em.getLocation());
        System.out.println(" Description     : " + em.getDescription());
        System.out.println(" Affected People : " + em.getAffectedPeople());
        System.out.println(
                " Reported At     : " + (em.getCreatedAt() != null ? em.getCreatedAt().format(DATE_FMT) : "N/A"));
        System.out.println(
                " Last Updated    : " + (em.getUpdatedAt() != null ? em.getUpdatedAt().format(DATE_FMT) : "N/A"));
        if (em.getStatus() == EmergencyStatus.CANCELLED) {
            String reason = em.getCancellationReason() != null && !em.getCancellationReason().isEmpty()
                    ? em.getCancellationReason()
                    : "N/A";
            String cTime = em.getCancelledAt() != null ? em.getCancelledAt().format(DATE_FMT) : "N/A";
            System.out.println(" Cancelled At    : " + cTime);
            System.out.println(" Cancel Reason   : " + reason);
        }
        EmergencyEscalation esc = emergencyService.getEscalationByEmergencyId(em.getEmergencyId());
        if (esc != null) {
            String escState = esc.isReviewed() ? "Reviewed by Admin" : "Pending Admin Review";
            System.out.println(
                    " Escalation      : YES (" + escState + " on " + esc.getEscalatedAt().format(DATE_FMT) + ")");
            System.out.println(" Escalate Reason : " + esc.getEscalationReason());
        }

        // Allocation details
        ArrayList<Allocation> allocs = allocationStorage.getAllocationsByEmergencyId(em.getEmergencyId());
        System.out.println("\n--- Assigned Resource / Service Handling ---");
        if (dept != null && !dept.isRequiresResource()) {
            System.out
                    .println(" Handled directly by " + deptName + " (no physical vehicle or resource unit required).");
        } else if (allocs.isEmpty()) {
            System.out.println(" No physical response unit has been assigned yet.");
        } else {
            for (Allocation a : allocs) {
                Resource res = resourceService.getResourceById(a.getResourceId());
                String statusStr = a.isActive() ? "[DISPATCHED / ACTIVE]" : "[RELEASED / RETURNED]";
                if (res != null) {
                    System.out.printf("  * %s - %s (%s) | Contact: %s | Location: %s\n",
                            statusStr, res.getResourceName(), res.getResourceType(), res.getContactNumber(),
                            res.getLocation());
                } else {
                    System.out.printf("  * %s - Resource #%d\n", statusStr, a.getResourceId());
                }
            }
        }

        // Timeline / Status History
        ArrayList<EmergencyStatusHistory> history = emergencyStorage.getStatusHistoryByEmergencyId(em.getEmergencyId());
        System.out.println("\n--- Status History & Audit Log ---");
        if (history.isEmpty()) {
            System.out.println(" No status transitions recorded yet.");
        } else {
            for (EmergencyStatusHistory h : history) {
                System.out.printf("  [%s] Status changed: %s -> %s\n",
                        h.getChangedAt().format(DATE_FMT), h.getPreviousStatus(), h.getNewStatus());
            }
        }
        System.out.println("========================================================");
    }

    private void showCitizenNotifications() {
        ArrayList<Notification> notifs = notificationService.getUserNotifications(currentUser.getUserId());
        int unreadCount = notificationService.getUnreadNotifications(currentUser.getUserId()).size();
        System.out.println(
                "\n==========================================================================================");
        System.out.println("                           NOTIFICATIONS & ALERTS (Unread: " + unreadCount + ")");
        System.out
                .println("==========================================================================================");
        if (notifs.isEmpty()) {
            System.out.println(" No notifications found.");
            System.out.println(
                    "==========================================================================================");
            waitForBack("Citizen Menu");
            return;
        }

        for (Notification n : notifs) {
            String badge = n.isRead() ? "[READ]  " : "[UNREAD]";
            String dateStr = n.getCreatedAt() != null ? n.getCreatedAt().format(DATE_FMT) : "N/A";
            System.out.printf(" %s #%-3d (%s) [%s]\n    Message: %s\n\n",
                    badge, n.getNotificationId(), dateStr, n.getNotificationType(), n.getMessage());
        }
        System.out
                .println("==========================================================================================");
        waitForBack("Citizen Menu");
    }

    private void handleMarkNotificationsRead() {
        while (true) {
            System.out.println("\n--- [ MARK NOTIFICATIONS AS READ ] ---");
            System.out.println(" 1. Mark a specific notification as read by ID");
            System.out.println(" 2. Mark all unread notifications as read");
            System.out.println(" 0. Back to Citizen Menu");
            System.out.print("Select an option (0-2): ");
            String choice = scanner.nextLine().trim();

            if (isBackInput(choice)) {
                return;
            } else if (choice.equals("1")) {
                System.out.print("Enter Notification ID (0 to Back): ");
                String idStr = scanner.nextLine().trim();
                if (isBackInput(idStr)) {
                    continue;
                }
                try {
                    int id = Integer.parseInt(idStr);
                    boolean ok = notificationService.markAsRead(id, currentUser.getUserId());
                    if (ok) {
                        System.out.println("[SUCCESS] Notification #" + id + " marked as read.");
                    } else {
                        System.out.println("[!] Notification #" + id + " was not found or is already marked as read.");
                    }
                } catch (NumberFormatException e) {
                    System.out.println("[!] Invalid ID format. Please enter a numeric ID.");
                }
            } else if (choice.equals("2")) {
                int count = notificationService.markAllAsRead(currentUser.getUserId());
                System.out.println("[SUCCESS] Marked " + count + " notification(s) as read.");
            } else {
                System.out.println("[!] Invalid selection. Please enter 0, 1, or 2.");
            }
        }
    }

    private void showUserProfile() {
        System.out.println("\n========================================================");
        System.out.println("                    MY PROFILE");
        System.out.println("========================================================");
        System.out.println(" User ID Code : " + currentUser.getUserCode());
        System.out.println(" Full Name    : " + currentUser.getName());
        System.out.println(" Email        : " + currentUser.getEmail());
        System.out.println(" Phone Number : " + currentUser.getPhone());
        System.out.println(" Role         : " + currentUser.getRole());
        if (currentUser.getRole() == UserRole.ADMIN) {
            System.out.println(" Department   : " + getCurrentAdminDepartmentName());
        }
        System.out.println(" Registered At: "
                + (currentUser.getCreatedAt() != null ? currentUser.getCreatedAt().format(DATE_FMT) : "N/A"));
        System.out.println("========================================================");
        waitForBack(currentUser.getRole() == UserRole.ADMIN ? "Administrator Menu" : "Citizen Menu");
    }

    // ==========================================
    // 3. ADMINISTRATOR MENU & COMMAND CENTER
    // ==========================================

    private void showAdminMenu() {
        int deptId = currentUser.getDepartmentId();
        String deptName = getCurrentAdminDepartmentName();
        int pendingReview = emergencyService.getRequestedEmergenciesByDepartment(deptId).size();
        String pendingBadge = pendingReview > 0 ? " (" + pendingReview + " pending)" : "";
        int unread = notificationService.getUnreadNotifications(currentUser.getUserId()).size();
        String notifBadge = unread > 0 ? " (" + unread + " unread)" : "";

        System.out.println("\n========================================================");
        System.out.println(
                " ADMINISTRATOR COMMAND CENTER | " + currentUser.getName() + " [" + currentUser.getUserCode() + "]");
        System.out.println(" Service Department           | " + deptName);
        System.out.println("========================================================");
        System.out.println(" 1. Administrator Dashboard");
        System.out.println(" 2. Incoming Emergency Requests" + pendingBadge);
        System.out.println(" 3. Emergency Resource Allocation");
        System.out.println(" 4. Emergency Monitoring & Status Control");
        System.out.println(" 5. Resource Fleet Management");
        System.out.println(" 6. Emergency Priority Queue");
        System.out.println(" 7. Department Status History");
        System.out.println(" 8. Notifications" + notifBadge);
        System.out.println(" 9. Cancelled Emergency Requests");
        System.out.println(" 10. My Profile");
        System.out.println(" 11. Logout");
        System.out.println("--------------------------------------------------------");
        System.out.print("Select an option (1-11): ");

        String choice = scanner.nextLine().trim();
        switch (choice) {
            case "1":
                showAdminDashboardOverview();
                break;
            case "2":
                handleReviewIncomingRequests();
                break;
            case "3":
                handleResourceAllocationCenter();
                break;
            case "4":
                handleEmergencyMonitoring();
                break;
            case "5":
                handleFleetManagement();
                break;
            case "6":
                showPriorityQueueStatus();
                break;
            case "7":
                showGlobalAuditLog();
                break;
            case "8":
                handleAdminNotifications();
                break;
            case "9":
                handleCancelledRequests();
                break;
            case "10":
                showUserProfile();
                break;
            case "11":
                System.out.println("\nYou have been logged out from the Administrator Command Center.");
                currentUser = null;
                break;
            default:
                System.out.println("[!] Invalid selection. Please enter a number from 1 to 11.");
        }
    }

    private void showAdminDashboardOverview() {
        int deptId = currentUser.getDepartmentId();
        String deptName = getCurrentAdminDepartmentName();
        System.out.println("\n+-------------------------------------------------------------+");
        System.out.println("|            ADMINISTRATOR DASHBOARD - LIVE METRICS           |");
        System.out.printf("| Department: %-47s |\n", truncate(deptName, 47));
        System.out.println("+-------------------------------------------------------------+");
        System.out.printf("| Total Emergency Requests     : %-28d |\n", dashboardService.getTotalEmergencies(deptId));
        System.out.printf("| Pending Review (REQUESTED)   : %-28d |\n",
                dashboardService.getRequestedEmergencies(deptId));
        System.out.printf("| Accepted (Awaiting Action)   : %-28d |\n",
                dashboardService.getAcceptedEmergencies(deptId));
        System.out.printf("| Resource Assigned (ASSIGNED) : %-28d |\n",
                dashboardService.getAssignedEmergencies(deptId));
        System.out.printf("| In Progress                  : %-28d |\n",
                dashboardService.getInProgressEmergencies(deptId));
        System.out.printf("| Resolved                     : %-28d |\n",
                dashboardService.getResolvedEmergencies(deptId));
        System.out.printf("| Declined (REJECTED)          : %-28d |\n",
                dashboardService.getRejectedEmergencies(deptId));
        System.out.printf("| Cancelled                    : %-28d |\n",
                dashboardService.getCancelledEmergencies(deptId));
        System.out.println("+-------------------------------------------------------------+");
        if (departmentService.requiresPhysicalResource(deptId)) {
            System.out.printf("| Total Department Fleet Units : %-28d |\n", dashboardService.getTotalResources(deptId));
            System.out.printf("| Available Fleet Units        : %-28d |\n",
                    dashboardService.getAvailableResources(deptId));
            System.out.printf("| Allocated Fleet Units        : %-28d |\n",
                    dashboardService.getAllocatedResources(deptId));
        } else {
            System.out.printf("| Service Handling Mode        : %-28s |\n", "Direct Assistance / Helpline");
        }
        System.out.println("+-------------------------------------------------------------+");
        waitForBack("Administrator Menu");
    }

    private void handleReviewIncomingRequests() {
        int deptId = currentUser.getDepartmentId();
        while (true) {
            ArrayList<Emergency> requested = emergencyService.getRequestedEmergenciesByDepartment(deptId);
            System.out.println(
                    "\n==========================================================================================");
            System.out.println("              INCOMING EMERGENCY REQUESTS (" + getCurrentAdminDepartmentName() + ")");
            System.out.println(
                    "==========================================================================================");
            if (requested.isEmpty()) {
                System.out.println(" No pending emergency requests found for your department.");
                System.out.println(
                        "==========================================================================================");
                waitForBack("Administrator Menu");
                return;
            }

            System.out.printf("%-4s | %-23s | %-14s | %-6s | %-22s | %-16s\n",
                    "ID", "TYPE", "PRIORITY", "PEOPLE", "LOCATION", "REPORTED AT");
            System.out.println(
                    "-----+-------------------------+----------------+--------+------------------------+-----------------");

            for (Emergency em : requested) {
                String dateStr = em.getCreatedAt() != null ? em.getCreatedAt().format(DATE_FMT) : "N/A";
                EmergencyEscalation esc = emergencyService.getEscalationByEmergencyId(em.getEmergencyId());
                String prioStr = em.getPriority().name() + (esc != null && !esc.isReviewed() ? " [ESC]" : "");
                System.out.printf("#%-3d | %-23s | %-14s | %-6d | %-22s | %-16s\n",
                        em.getEmergencyId(), em.getEmergencyType(), prioStr,
                        em.getAffectedPeople(), truncate(em.getLocation(), 22), dateStr);
            }
            System.out.println(
                    "==========================================================================================");

            System.out.println("Actions:");
            System.out.println(" [A] Accept Request  (Approve request for handling or resource allocation)");
            System.out.println(" [R] Reject Request  (Decline invalid or duplicate request)");
            System.out.println(" [V] View Details    (Inspect full emergency description & history)");
            System.out.println(" [0] Back to Administrator Menu");
            System.out.print("Select an action (A, R, V, or 0): ");
            String action = scanner.nextLine().trim().toUpperCase();

            if (isBackInput(action) || action.equals("B")) {
                return;
            } else if (action.equals("V")) {
                showEmergencyDetailsPrompt("Incoming Emergency Requests");
            } else if (action.equals("A")) {
                System.out.print("Enter Emergency ID to accept (0 to Back): ");
                String idStr = scanner.nextLine().trim();
                if (isBackInput(idStr)) {
                    continue;
                }
                try {
                    int id = Integer.parseInt(idStr);
                    Emergency em = emergencyService.getEmergencyByIdForDepartment(id, deptId);
                    if (em == null) {
                        if (emergencyService.getEmergencyById(id) != null) {
                            System.out.println("[ERROR] Access denied. Emergency request #" + id
                                    + " belongs to another department.");
                        } else {
                            System.out.println("[ERROR] Emergency request #" + id + " was not found.");
                        }
                        continue;
                    }
                    if (emergencyService.acceptEmergency(id, deptId)) {
                        emergencyQueue.removeEmergency(id);
                        notificationService.notifyEmergencyAccepted(em);
                        if (departmentService.requiresPhysicalResource(deptId)) {
                            System.out.println("[SUCCESS] Emergency request #" + id
                                    + " accepted. Proceed to Emergency Resource Allocation to assign a unit.");
                        } else {
                            System.out.println("[SUCCESS] Emergency request #" + id
                                    + " accepted. Manage its progress in Emergency Monitoring & Status Control.");
                        }
                    } else {
                        System.out.println("[ERROR] Unable to accept emergency request #" + id
                                + ". Verify that its status is REQUESTED.");
                    }
                } catch (NumberFormatException e) {
                    System.out.println("[!] Invalid ID format. Please enter a numeric ID.");
                }
            } else if (action.equals("R")) {
                System.out.print("Enter Emergency ID to decline (0 to Back): ");
                String idStr = scanner.nextLine().trim();
                if (isBackInput(idStr)) {
                    continue;
                }
                try {
                    int id = Integer.parseInt(idStr);
                    Emergency em = emergencyService.getEmergencyByIdForDepartment(id, deptId);
                    if (em == null) {
                        if (emergencyService.getEmergencyById(id) != null) {
                            System.out.println("[ERROR] Access denied. Emergency request #" + id
                                    + " belongs to another department.");
                        } else {
                            System.out.println("[ERROR] Emergency request #" + id + " was not found.");
                        }
                        continue;
                    }
                    if (emergencyService.rejectEmergency(id, deptId)) {
                        emergencyQueue.removeEmergency(id);
                        notificationService.notifyEmergencyRejected(em);
                        System.out.println("[SUCCESS] Emergency request #" + id + " has been declined.");
                    } else {
                        System.out.println("[ERROR] Unable to decline emergency request #" + id
                                + ". Verify that its status is REQUESTED.");
                    }
                } catch (NumberFormatException e) {
                    System.out.println("[!] Invalid ID format. Please enter a numeric ID.");
                }
            } else {
                System.out.println("[!] Invalid selection. Please enter A, R, V, or 0.");
            }
        }
    }

    private void handleCancelledRequests() {
        int deptId = currentUser.getDepartmentId();
        while (true) {
            ArrayList<Emergency> cancelledList = emergencyService.getCancelledEmergenciesByDepartment(deptId);
            System.out.println(
                    "\n==========================================================================================");
            System.out.println("             CANCELLED EMERGENCY REQUESTS (" + getCurrentAdminDepartmentName() + ")");
            System.out.println(
                    "==========================================================================================");
            if (cancelledList.isEmpty()) {
                System.out.println(" No cancelled emergency requests found for your department.");
                System.out.println(
                        "==========================================================================================");
                waitForBack("Administrator Menu");
                return;
            }

            System.out.printf("%-4s | %-23s | %-16s | %-18s | %-28s\n",
                    "ID", "TYPE", "CANCELLED AT", "LOCATION", "CANCELLATION REASON");
            System.out.println(
                    "-----+-------------------------+------------------+--------------------+-----------------------------");

            for (Emergency em : cancelledList) {
                String cTime = em.getCancelledAt() != null
                        ? em.getCancelledAt().format(DATE_FMT)
                        : (em.getUpdatedAt() != null ? em.getUpdatedAt().format(DATE_FMT) : "N/A");
                String reason = em.getCancellationReason() != null && !em.getCancellationReason().isEmpty()
                        ? em.getCancellationReason()
                        : "N/A";
                System.out.printf("#%-3d | %-23s | %-16s | %-18s | %-28s\n",
                        em.getEmergencyId(),
                        em.getEmergencyType(),
                        cTime,
                        truncate(em.getLocation(), 18),
                        truncate(reason, 28));
            }
            System.out.println(
                    "==========================================================================================");
            System.out.println("Options:");
            System.out.println(" 1. View Full Cancelled Emergency Details");
            System.out.println(" 0. Back to Administrator Menu");
            System.out.print("Select an option (0-1): ");
            String choice = scanner.nextLine().trim();
            if (isBackInput(choice)) {
                return;
            } else if (choice.equals("1")) {
                showEmergencyDetailsPrompt("Cancelled Emergency Requests");
            } else {
                System.out.println("[!] Invalid selection. Please enter 0 or 1.");
            }
        }
    }

    private void handleResourceAllocationCenter() {
        int deptId = currentUser.getDepartmentId();
        if (!departmentService.requiresPhysicalResource(deptId)) {
            System.out.println(
                    "\n==========================================================================================");
            System.out.println("              EMERGENCY RESOURCE ALLOCATION (" + getCurrentAdminDepartmentName() + ")");
            System.out.println(
                    "==========================================================================================");
            System.out.println(" [INFO] " + getCurrentAdminDepartmentName() + " is an assistance-based service.");
            System.out.println("        Physical vehicle or fleet allocation is not required for this department.");
            System.out.println(
                    "        Use Incoming Emergency Requests and Emergency Monitoring & Status Control to handle cases.");
            System.out.println(
                    "==========================================================================================");
            waitForBack("Administrator Menu");
            return;
        }

        while (true) {
            System.out.println(
                    "\n==========================================================================================");
            System.out.println("              EMERGENCY RESOURCE ALLOCATION (" + getCurrentAdminDepartmentName() + ")");
            System.out.println(
                    "==========================================================================================");

            ArrayList<Emergency> accepted = emergencyService.getAcceptedEmergenciesByDepartment(deptId);
            ArrayList<Resource> available = resourceService.getAvailableResourcesByDepartment(deptId);
            ArrayList<Allocation> activeAllocations = allocationService.getActiveAllocationsByDepartment(deptId);

            System.out.println(
                    "--- 1. Accepted Emergency Requests Awaiting Resource Allocation (" + accepted.size() + ") ---");
            if (accepted.isEmpty()) {
                System.out.println(" No accepted emergency requests awaiting allocation.");
            } else {
                for (Emergency em : accepted) {
                    System.out.printf("  * Emergency #%-3d | %-16s | Priority: %-8s | Location: %s\n",
                            em.getEmergencyId(), em.getEmergencyType(), em.getPriority(), em.getLocation());
                }
            }

            System.out.println("\n--- 2. Available Response Units (" + available.size() + ") ---");
            if (available.isEmpty()) {
                System.out.println(" No response units are currently available in this department.");
            } else {
                for (Resource r : available) {
                    System.out.printf("  * Resource #%-3d | %-24s | Type: %-12s | Base: %s\n",
                            r.getResourceId(), r.getResourceName(), r.getResourceType(), r.getLocation());
                }
            }

            System.out.println("\n--- 3. Active Resource Allocations (" + activeAllocations.size() + ") ---");
            if (activeAllocations.isEmpty()) {
                System.out.println(" No active resource allocations found.");
            } else {
                for (Allocation a : activeAllocations) {
                    Resource r = resourceService.getResourceById(a.getResourceId());
                    String rName = r != null ? r.getResourceName() : "Resource #" + a.getResourceId();
                    System.out.printf("  * Allocation #%-3d | Emergency #%-3d -> %s (Assigned: %s)\n",
                            a.getAllocationId(), a.getEmergencyId(), rName, a.getAssignedAt().format(DATE_FMT));
                }
            }
            System.out.println(
                    "==========================================================================================");

            System.out.println("Allocation Options:");
            System.out.println(" 1. Automatic Resource Allocation (Match and assign next available unit)");
            System.out.println(" 2. Manual Resource Allocation    (Specify Emergency ID and Resource ID)");
            System.out.println(" 3. Release Assigned Resource     (Return unit to available fleet)");
            System.out.println(" 0. Back to Administrator Menu");
            System.out.print("Select an option (0-3): ");

            String choice = scanner.nextLine().trim();
            if (isBackInput(choice)) {
                return;
            }
            switch (choice) {
                case "1":
                    if (accepted.isEmpty()) {
                        System.out.println("[!] No accepted emergency requests are awaiting allocation.");
                        break;
                    }
                    System.out.print("Enter Emergency ID for automatic allocation (0 to Back): ");
                    String autoEmInput = scanner.nextLine().trim();
                    if (isBackInput(autoEmInput)) {
                        break;
                    }
                    try {
                        int emId = Integer.parseInt(autoEmInput);
                        Emergency em = emergencyService.getEmergencyByIdForDepartment(emId, deptId);
                        if (em == null) {
                            if (emergencyService.getEmergencyById(emId) != null) {
                                System.out.println("[!] Access denied. Emergency request #" + emId
                                        + " belongs to another department.");
                            } else {
                                System.out.println("[!] Emergency request #" + emId + " was not found.");
                            }
                            break;
                        }
                        if (em.getStatus() != EmergencyStatus.ACCEPTED) {
                            System.out.println("[!] Emergency request must be in ACCEPTED status before allocation.");
                            break;
                        }
                        if (allocationService.allocateResource(emId, deptId)) {
                            notificationService.notifyResourceAssigned(em);
                            String assignedUnit = getAssignedResourceName(emId);
                            System.out.println("\n[SUCCESS] Resource '" + assignedUnit
                                    + "' automatically allocated to Emergency #" + emId + ".");
                            System.out.println(" Emergency status updated to ASSIGNED.");
                        } else {
                            System.out.println(
                                    "\n[ERROR] Automatic allocation failed: No available units match emergency type "
                                            + em.getEmergencyType() + ".");
                        }
                    } catch (NumberFormatException e) {
                        System.out.println("[!] Invalid ID format. Please enter a numeric Emergency ID.");
                    }
                    break;

                case "2":
                    System.out.print("Enter Emergency ID (0 to Back): ");
                    String manEmInput = scanner.nextLine().trim();
                    if (isBackInput(manEmInput)) {
                        break;
                    }
                    System.out.print("Enter Resource ID to assign (0 to Back): ");
                    String manResInput = scanner.nextLine().trim();
                    if (isBackInput(manResInput)) {
                        break;
                    }
                    try {
                        int emId = Integer.parseInt(manEmInput);
                        int resId = Integer.parseInt(manResInput);

                        Emergency em = emergencyService.getEmergencyByIdForDepartment(emId, deptId);
                        if (em == null) {
                            if (emergencyService.getEmergencyById(emId) != null) {
                                System.out.println("[!] Access denied. Emergency request #" + emId
                                        + " belongs to another department.");
                            } else {
                                System.out.println("[!] Emergency request #" + emId + " was not found.");
                            }
                            break;
                        }
                        Resource res = resourceService.getResourceByIdForDepartment(resId, deptId);
                        if (res == null) {
                            if (resourceService.getResourceById(resId) != null) {
                                System.out.println(
                                        "[!] Access denied. Resource #" + resId + " belongs to another department.");
                            } else {
                                System.out.println("[!] Resource #" + resId + " was not found.");
                            }
                            break;
                        }

                        if (allocationService.manualAllocation(emId, resId, deptId)) {
                            notificationService.notifyResourceAssigned(em);
                            System.out.println(
                                    "\n[SUCCESS] Resource #" + resId + " assigned to Emergency #" + emId + ".");
                        } else {
                            System.out.println(
                                    "\n[ERROR] Manual allocation failed. Ensure the emergency is ACCEPTED and the selected resource is AVAILABLE.");
                        }
                    } catch (NumberFormatException e) {
                        System.out.println("[!] Invalid input. Please enter numeric IDs.");
                    }
                    break;

                case "3":
                    System.out.print("Enter Emergency ID to release resource from (0 to Back): ");
                    String relEmInput = scanner.nextLine().trim();
                    if (isBackInput(relEmInput)) {
                        break;
                    }
                    try {
                        int emId = Integer.parseInt(relEmInput);
                        Emergency em = emergencyService.getEmergencyByIdForDepartment(emId, deptId);
                        if (em == null) {
                            if (emergencyService.getEmergencyById(emId) != null) {
                                System.out.println("[!] Access denied. Emergency request #" + emId
                                        + " belongs to another department.");
                            } else {
                                System.out.println("[!] Emergency request #" + emId + " was not found.");
                            }
                            break;
                        }
                        if (allocationService.releaseResource(emId, deptId)) {
                            System.out.println("\n[SUCCESS] Resource released and returned to AVAILABLE status.");
                        } else {
                            System.out.println(
                                    "\n[ERROR] No active resource allocation found for Emergency #" + emId + ".");
                        }
                    } catch (NumberFormatException e) {
                        System.out.println("[!] Invalid ID format. Please enter a numeric Emergency ID.");
                    }
                    break;

                default:
                    System.out.println("[!] Invalid selection. Please enter 0, 1, 2, or 3.");
            }
        }
    }

    private void handleEmergencyMonitoring() {
        int deptId = currentUser.getDepartmentId();
        System.out.println(
                "\n==========================================================================================");
        System.out
                .println("           EMERGENCY MONITORING & STATUS CONTROL (" + getCurrentAdminDepartmentName() + ")");
        System.out
                .println("==========================================================================================");
        System.out.println("Filter Emergency Requests:");
        System.out.println(" 1. All Department Requests");
        System.out.println(" 2. Active Requests Only (REQUESTED, ACCEPTED, ASSIGNED, IN_PROGRESS)");
        System.out.println(" 3. Closed Requests Only (RESOLVED, CANCELLED, REJECTED)");
        System.out.println(" 0. Back to Administrator Menu");
        System.out.print("Select an option (0-3) [default 1]: ");
        String filter = scanner.nextLine().trim();
        if (isBackInput(filter)) {
            return;
        }

        while (true) {
            ArrayList<Emergency> all = emergencyService.getEmergenciesByDepartment(deptId);
            ArrayList<Emergency> displayed = new ArrayList<>();

            for (Emergency em : all) {
                if (filter.equals("2")) {
                    if (em.getStatus() != EmergencyStatus.RESOLVED && em.getStatus() != EmergencyStatus.CANCELLED
                            && em.getStatus() != EmergencyStatus.REJECTED) {
                        displayed.add(em);
                    }
                } else if (filter.equals("3")) {
                    if (em.getStatus() == EmergencyStatus.RESOLVED || em.getStatus() == EmergencyStatus.CANCELLED
                            || em.getStatus() == EmergencyStatus.REJECTED) {
                        displayed.add(em);
                    }
                } else {
                    displayed.add(em);
                }
            }

            if (displayed.isEmpty()) {
                System.out.println(" No emergency records found matching the selected filter.");
                waitForBack("Administrator Menu");
                return;
            }

            System.out.println();
            System.out.printf("%-4s | %-23s | %-8s | %-12s | %-18s | %-16s | %-14s\n",
                    "ID", "TYPE", "PRIORITY", "STATUS", "LOCATION", "REPORTED AT", "RESPONSE UNIT");
            System.out.println(
                    "-----+-------------------------+----------+--------------+--------------------+------------------+---------------");

            for (Emergency em : displayed) {
                String dateStr = em.getCreatedAt() != null ? em.getCreatedAt().format(DATE_FMT) : "N/A";
                String unit = getAssignedResourceDisplay(em);
                System.out.printf("#%-3d | %-23s | %-8s | %-12s | %-18s | %-16s | %-14s\n",
                        em.getEmergencyId(), em.getEmergencyType(), em.getPriority(),
                        em.getStatus(), truncate(em.getLocation(), 18), dateStr, unit);
            }
            System.out.println(
                    "==========================================================================================");

            System.out.println("Options:");
            System.out.println(" 1. Update Emergency Status");
            System.out.println(" 2. View Emergency Details & Timeline");
            System.out.println(" 0. Back to Administrator Menu");
            System.out.print("Select an option (0-2): ");
            String action = scanner.nextLine().trim();

            if (isBackInput(action)) {
                return;
            } else if (action.equals("1")) {
                System.out.print("Enter Emergency ID to update (0 to Back): ");
                String idInput = scanner.nextLine().trim();
                if (isBackInput(idInput)) {
                    continue;
                }
                try {
                    int id = Integer.parseInt(idInput);
                    Emergency em = emergencyService.getEmergencyByIdForDepartment(id, deptId);
                    if (em == null) {
                        if (emergencyService.getEmergencyById(id) != null) {
                            System.out.println(
                                    "[!] Access denied. Emergency request #" + id + " belongs to another department.");
                        } else {
                            System.out.println("[!] Emergency request #" + id + " was not found.");
                        }
                        continue;
                    }

                    boolean reqRes = departmentService.requiresPhysicalResource(deptId);
                    System.out.println("\nCurrent Status: " + em.getStatus());
                    System.out.println("Select New Status:");
                    System.out.println(" 1. REQUESTED");
                    System.out.println(" 2. ACCEPTED");
                    System.out.println(" 3. ASSIGNED" + (reqRes ? "" : " (Optional - no physical unit required)"));
                    System.out.println(" 4. IN_PROGRESS");
                    System.out
                            .println(" 5. RESOLVED" + (reqRes ? "   (Automatically releases any assigned unit)" : ""));
                    System.out
                            .println(" 6. CANCELLED" + (reqRes ? "  (Automatically releases any assigned unit)" : ""));
                    System.out.println(" 0. Back (Cancel status update)");
                    System.out.print("Select an option (0-6): ");
                    String stChoice = scanner.nextLine().trim();
                    if (isBackInput(stChoice)) {
                        System.out.println("[!] Status update cancelled.");
                        continue;
                    }
                    EmergencyStatus newStatus = null;
                    switch (stChoice) {
                        case "1":
                            newStatus = EmergencyStatus.REQUESTED;
                            break;
                        case "2":
                            newStatus = EmergencyStatus.ACCEPTED;
                            break;
                        case "3":
                            newStatus = EmergencyStatus.ASSIGNED;
                            break;
                        case "4":
                            newStatus = EmergencyStatus.IN_PROGRESS;
                            break;
                        case "5":
                            newStatus = EmergencyStatus.RESOLVED;
                            break;
                        case "6":
                            newStatus = EmergencyStatus.CANCELLED;
                            break;
                        default:
                            System.out.println("[!] Invalid status selection.");
                            continue;
                    }

                    if (emergencyService.updateEmergencyStatus(id, newStatus, deptId)) {
                        em.setStatus(newStatus);
                        if (newStatus != EmergencyStatus.REQUESTED) {
                            emergencyQueue.removeEmergency(id);
                        }
                        if (newStatus == EmergencyStatus.RESOLVED || newStatus == EmergencyStatus.CANCELLED) {
                            allocationService.releaseResource(id, deptId);
                        }
                        notificationService.notifyStatusChanged(em);
                        System.out.println(
                                "\n[SUCCESS] Emergency request #" + id + " status updated to " + newStatus + ".");
                    } else {
                        System.out.println(
                                "\n[ERROR] Failed to update status. The emergency may already have that status or be closed.");
                    }
                } catch (NumberFormatException e) {
                    System.out.println("[!] Invalid ID format. Please enter a numeric ID.");
                }
            } else if (action.equals("2")) {
                showEmergencyDetailsPrompt("Emergency Monitoring");
            } else {
                System.out.println("[!] Invalid selection. Please enter 0, 1, or 2.");
            }
        }
    }

    private void handleFleetManagement() {
        int deptId = currentUser.getDepartmentId();
        if (!departmentService.requiresPhysicalResource(deptId)) {
            System.out.println(
                    "\n==========================================================================================");
            System.out.println("                  RESOURCE FLEET MANAGEMENT (" + getCurrentAdminDepartmentName() + ")");
            System.out.println(
                    "==========================================================================================");
            System.out.println(
                    " [INFO] " + getCurrentAdminDepartmentName() + " does not manage physical fleet vehicles.");
            System.out.println(
                    "        Requests for this department are handled directly in Emergency Monitoring & Status Control.");
            System.out.println(
                    "==========================================================================================");
            waitForBack("Administrator Menu");
            return;
        }

        while (true) {
            System.out.println(
                    "\n==========================================================================================");
            System.out.println("                  RESOURCE FLEET MANAGEMENT (" + getCurrentAdminDepartmentName() + ")");
            System.out.println(
                    "==========================================================================================");

            ArrayList<Resource> all = resourceService.getResourcesByDepartment(deptId);
            System.out.printf("%-4s | %-24s | %-12s | %-10s | %-12s | %-20s | %-10s\n",
                    "ID", "RESOURCE NAME", "TYPE", "STATUS", "CONTACT", "BASE LOCATION", "CAPACITY");
            System.out.println(
                    "-----+--------------------------+--------------+------------+--------------+----------------------+-----------");

            for (Resource r : all) {
                String capacity = getCapacityString(r);
                System.out.printf("#%-3d | %-24s | %-12s | %-10s | %-12s | %-20s | %-10s\n",
                        r.getResourceId(), r.getResourceName(), r.getResourceType(),
                        r.getResourceStatus(), r.getContactNumber(), truncate(r.getLocation(), 20), capacity);
            }
            System.out.println(
                    "==========================================================================================");

            System.out.println("Fleet Options:");
            System.out.println(" 1. Add Response Unit");
            System.out.println(" 2. Update Response Unit");
            System.out.println(" 3. Remove Response Unit");
            System.out.println(" 0. Back to Administrator Menu");
            System.out.print("Select an option (0-3): ");

            String choice = scanner.nextLine().trim();
            if (isBackInput(choice)) {
                return;
            }
            switch (choice) {
                case "1":
                    handleAddResource();
                    break;
                case "2":
                    handleUpdateResource();
                    break;
                case "3":
                    handleRemoveResource();
                    break;
                default:
                    System.out.println("[!] Invalid selection. Please enter 0, 1, 2, or 3.");
            }
        }
    }

    private void handleAddResource() {
        int deptId = currentUser.getDepartmentId();
        ResourceType type = departmentService.getResourceTypeForDepartment(deptId);
        if (type == null) {
            System.out.println("[ERROR] No physical resource type is configured for your department.");
            return;
        }

        System.out.println("\n--- [ ADD RESPONSE UNIT ] ---");
        System.out.println("Department    : " + getCurrentAdminDepartmentName());
        System.out.println("Resource Type : " + type);

        System.out.print("Enter Resource Name (0 to Back): ");
        String name = scanner.nextLine().trim();
        if (isBackInput(name)) {
            System.out.println("[!] Operation cancelled. Returning to Resource Fleet Management.");
            return;
        }

        System.out.print("Enter Contact Number (0 to Back): ");
        String contact = scanner.nextLine().trim();
        if (isBackInput(contact)) {
            System.out.println("[!] Operation cancelled. Returning to Resource Fleet Management.");
            return;
        }

        System.out.print("Enter Base Station / Location (0 to Back): ");
        String location = scanner.nextLine().trim();
        if (isBackInput(location)) {
            System.out.println("[!] Operation cancelled. Returning to Resource Fleet Management.");
            return;
        }

        int capacity;
        if (type == ResourceType.AMBULANCE) {
            System.out.print("Enter Patient Capacity (beds, 0 to Back): ");
        } else if (type == ResourceType.FIRE_TRUCK) {
            System.out.print("Enter Water Capacity (liters, 0 to Back): ");
        } else {
            System.out.print("Enter Number of Team Members (0 to Back): ");
        }
        String capStr = scanner.nextLine().trim();
        if (isBackInput(capStr)) {
            System.out.println("[!] Operation cancelled. Returning to Resource Fleet Management.");
            return;
        }
        try {
            capacity = Integer.parseInt(capStr);
            if (capacity <= 0) {
                System.out.println("[!] Capacity must be greater than zero.");
                return;
            }
        } catch (NumberFormatException e) {
            System.out.println("[!] Invalid input. Please enter a whole number for capacity.");
            return;
        }

        try {
            Resource res;
            if (type == ResourceType.AMBULANCE) {
                res = new Ambulance(0, name, ResourceStatus.AVAILABLE, contact, location, capacity);
            } else if (type == ResourceType.FIRE_TRUCK) {
                res = new FireTruck(0, name, ResourceStatus.AVAILABLE, contact, location, capacity);
            } else {
                res = new RescueTeam(0, name, ResourceStatus.AVAILABLE, contact, location, capacity);
            }

            resourceService.addResourceForDepartment(res, deptId);
            System.out.println("\n[SUCCESS] Response unit '" + name + "' added successfully with ID #"
                    + res.getResourceId() + ".");
        } catch (Exception e) {
            System.out.println("\n[ERROR] Failed to add response unit: " + e.getMessage());
        }
    }

    private void handleUpdateResource() {
        int deptId = currentUser.getDepartmentId();
        System.out.print("\nEnter Resource ID to update (0 to Back): ");
        String idInput = scanner.nextLine().trim();
        if (isBackInput(idInput)) {
            return;
        }
        try {
            int id = Integer.parseInt(idInput);
            Resource res = resourceService.getResourceByIdForDepartment(id, deptId);
            if (res == null) {
                if (resourceService.getResourceById(id) != null) {
                    System.out.println("[!] Access denied. Resource #" + id + " belongs to another department.");
                } else {
                    System.out.println("[!] Resource #" + id + " was not found.");
                }
                return;
            }
            if (res.getResourceStatus() == ResourceStatus.ALLOCATED) {
                System.out.println("[!] Cannot update an actively allocated response unit. Release it first.");
                return;
            }

            System.out.println("Updating Resource: " + res.getResourceName() + " (" + res.getResourceType() + ")");
            System.out.print("New Name [current: " + res.getResourceName() + "] (Enter to keep, 0 to Back): ");
            String name = scanner.nextLine().trim();
            if (isBackInput(name)) {
                System.out.println("[!] Update cancelled. Returning to Resource Fleet Management.");
                return;
            }

            System.out.print("New Contact [current: " + res.getContactNumber() + "] (Enter to keep, 0 to Back): ");
            String contact = scanner.nextLine().trim();
            if (isBackInput(contact)) {
                System.out.println("[!] Update cancelled. Returning to Resource Fleet Management.");
                return;
            }

            System.out.print("New Location [current: " + res.getLocation() + "] (Enter to keep, 0 to Back): ");
            String loc = scanner.nextLine().trim();
            if (isBackInput(loc)) {
                System.out.println("[!] Update cancelled. Returning to Resource Fleet Management.");
                return;
            }

            Integer newCapacity = null;
            if (res instanceof Ambulance) {
                System.out.print("New Patient Capacity [current: " + ((Ambulance) res).getPatientCapacity()
                        + "] (Enter to keep, 0 to Back): ");
            } else if (res instanceof FireTruck) {
                System.out.print("New Water Capacity [current: " + ((FireTruck) res).getWaterCapacity()
                        + "] (Enter to keep, 0 to Back): ");
            } else if (res instanceof RescueTeam) {
                System.out.print("New Team Members [current: " + ((RescueTeam) res).getTeamMembers()
                        + "] (Enter to keep, 0 to Back): ");
            }
            String capStr = scanner.nextLine().trim();
            if (isBackInput(capStr)) {
                System.out.println("[!] Update cancelled. Returning to Resource Fleet Management.");
                return;
            }
            if (!capStr.isEmpty()) {
                newCapacity = Integer.parseInt(capStr);
                if (newCapacity <= 0) {
                    System.out.println("[!] Capacity must be greater than zero. Update cancelled.");
                    return;
                }
            }

            if (!name.isEmpty())
                res.setResourceName(name);
            if (!contact.isEmpty())
                res.setContactNumber(contact);
            if (!loc.isEmpty())
                res.setLocation(loc);
            if (newCapacity != null) {
                if (res instanceof Ambulance) {
                    ((Ambulance) res).setPatientCapacity(newCapacity);
                } else if (res instanceof FireTruck) {
                    ((FireTruck) res).setWaterCapacity(newCapacity);
                } else if (res instanceof RescueTeam) {
                    ((RescueTeam) res).setTeamMembers(newCapacity);
                }
            }

            if (resourceService.updateResource(res, deptId)) {
                System.out.println("\n[SUCCESS] Resource #" + id + " updated successfully.");
            } else {
                System.out.println("\n[ERROR] Failed to update resource. Please verify all fields.");
            }
        } catch (NumberFormatException e) {
            System.out.println("[!] Invalid input. Please enter a valid whole number.");
        }
    }

    private void handleRemoveResource() {
        int deptId = currentUser.getDepartmentId();
        System.out.print("\nEnter Resource ID to remove (0 to Back): ");
        String idInput = scanner.nextLine().trim();
        if (isBackInput(idInput)) {
            return;
        }
        try {
            int id = Integer.parseInt(idInput);
            Resource res = resourceService.getResourceByIdForDepartment(id, deptId);
            if (res == null) {
                if (resourceService.getResourceById(id) != null) {
                    System.out.println("[!] Access denied. Resource #" + id + " belongs to another department.");
                } else {
                    System.out.println("[!] Resource #" + id + " was not found.");
                }
                return;
            }
            if (res.getResourceStatus() == ResourceStatus.ALLOCATED) {
                System.out.println("[!] Cannot remove an actively allocated response unit. Release it first.");
                return;
            }

            System.out.print("Confirm permanent removal of '" + res.getResourceName() + "'? (Y/N, or 0 to Back): ");
            String conf = scanner.nextLine().trim().toUpperCase();
            if (isBackInput(conf) || !conf.equals("Y")) {
                System.out.println("[!] Removal cancelled.");
                return;
            }
            if (resourceService.removeResource(id, deptId)) {
                System.out.println("\n[SUCCESS] Resource #" + id + " removed from the fleet.");
            } else {
                System.out.println("\n[ERROR] Failed to remove resource.");
            }
        } catch (NumberFormatException e) {
            System.out.println("[!] Invalid ID format. Please enter a numeric ID.");
        }
    }

    private void showPriorityQueueStatus() {
        int deptId = currentUser.getDepartmentId();
        ArrayList<Emergency> sortedList = emergencyQueue.getQueueAsSortedListByDepartment(deptId);
        System.out.println("\n========================================================");
        System.out.println("     EMERGENCY PRIORITY QUEUE (" + getCurrentAdminDepartmentName() + ")");
        System.out.println("========================================================");
        System.out.println(" Pending Queue Count : " + sortedList.size());

        if (sortedList.isEmpty()) {
            System.out.println(" No pending emergency requests are currently in the queue.");
        } else {
            System.out.println("\nQueue Order (Highest Priority First, Older Requests First):");
            int rank = 1;
            for (Emergency em : sortedList) {
                System.out.printf("  #%-2d | Emergency #%-3d | Priority: %-8s | Type: %-23s | Location: %s\n",
                        rank++, em.getEmergencyId(), em.getPriority(), em.getEmergencyType(), em.getLocation());
            }
        }
        System.out.println("========================================================");
        waitForBack("Administrator Menu");
    }

    private void showGlobalAuditLog() {
        int deptId = currentUser.getDepartmentId();
        ArrayList<EmergencyStatusHistory> history = emergencyService.getStatusHistoryByDepartment(deptId);
        System.out.println(
                "\n==========================================================================================");
        System.out
                .println("           DEPARTMENT STATUS HISTORY & AUDIT LOG (" + getCurrentAdminDepartmentName() + ")");
        System.out
                .println("==========================================================================================");
        if (history.isEmpty()) {
            System.out.println(" No status history records found for your department.");
            System.out.println(
                    "==========================================================================================");
            waitForBack("Administrator Menu");
            return;
        }

        System.out.printf("%-4s | %-12s | %-16s | %-16s | %-16s\n",
                "LOG", "EMERGENCY ID", "PREVIOUS STATUS", "NEW STATUS", "TIMESTAMP");
        System.out.println("-----+--------------+------------------+------------------+-----------------");

        for (EmergencyStatusHistory h : history) {
            System.out.printf("#%-3d | Emergency #%-3d | %-16s | %-16s | %-16s\n",
                    h.getHistoryId(), h.getEmergencyId(), h.getPreviousStatus(), h.getNewStatus(),
                    h.getChangedAt().format(DATE_FMT));
        }
        System.out
                .println("==========================================================================================");
        waitForBack("Administrator Menu");
    }

    private void handleAdminNotifications() {
        while (true) {
            System.out.println(
                    "\n==========================================================================================");
            System.out.println("            ADMINISTRATOR NOTIFICATIONS (" + getCurrentAdminDepartmentName() + ")");
            System.out.println(
                    "==========================================================================================");
            System.out.println(" 1. View All Notifications");
            System.out.println(" 2. View Unread Notifications");
            System.out.println(" 3. Mark One Notification as Read");
            System.out.println(" 4. Mark All Notifications as Read");
            System.out.println(" 0. Back to Administrator Menu");
            System.out.print("Select an option (0-4): ");

            String choice = scanner.nextLine().trim();
            if (isBackInput(choice)) {
                return;
            }
            switch (choice) {
                case "1":
                    displayNotificationList(notificationService.getUserNotifications(currentUser.getUserId()),
                            "ALL DEPARTMENT NOTIFICATIONS");
                    waitForBack("Notifications Menu");
                    break;
                case "2":
                    displayNotificationList(notificationService.getUnreadNotifications(currentUser.getUserId()),
                            "UNREAD DEPARTMENT NOTIFICATIONS");
                    waitForBack("Notifications Menu");
                    break;
                case "3":
                    System.out.print("Enter Notification ID (0 to Back): ");
                    String idStr = scanner.nextLine().trim();
                    if (isBackInput(idStr)) {
                        break;
                    }
                    try {
                        int id = Integer.parseInt(idStr);
                        if (notificationService.markAsRead(id, currentUser.getUserId())) {
                            System.out.println("[SUCCESS] Notification #" + id + " marked as read.");
                        } else {
                            System.out.println(
                                    "[!] Notification #" + id + " was not found or is already marked as read.");
                        }
                    } catch (NumberFormatException e) {
                        System.out.println("[!] Invalid ID format. Please enter a numeric ID.");
                    }
                    break;
                case "4":
                    int count = notificationService.markAllAsRead(currentUser.getUserId());
                    System.out.println("[SUCCESS] Marked " + count + " notification(s) as read.");
                    break;
                default:
                    System.out.println("[!] Invalid selection. Please enter a number from 0 to 4.");
            }
        }
    }

    private void displayNotificationList(ArrayList<Notification> notifs, String title) {
        System.out.println(
                "\n------------------------------------------------------------------------------------------");
        System.out.println(" " + title + " (" + notifs.size() + ")");
        System.out
                .println("------------------------------------------------------------------------------------------");
        if (notifs.isEmpty()) {
            System.out.println(" No notifications found.");
        } else {
            for (Notification n : notifs) {
                String badge = n.isRead() ? "[READ]  " : "[UNREAD]";
                String dateStr = n.getCreatedAt() != null ? n.getCreatedAt().format(DATE_FMT) : "N/A";
                System.out.printf(" %s #%-3d (%s) [%s] (Emergency #%d)\n    Message: %s\n\n",
                        badge, n.getNotificationId(), dateStr, n.getNotificationType(),
                        n.getEmergencyId(), n.getMessage());
            }
        }
        System.out
                .println("------------------------------------------------------------------------------------------");
    }

    private String getCurrentAdminDepartmentName() {
        if (currentUser == null)
            return "N/A";
        if (currentUser.getDepartmentName() != null && !currentUser.getDepartmentName().isEmpty()) {
            return currentUser.getDepartmentName();
        }
        ServiceDepartment dept = departmentService.getDepartmentById(currentUser.getDepartmentId());
        return dept != null ? dept.getDepartmentName() : "Unassigned";
    }

    // ==========================================
    // HELPERS & LIFECYCLE
    // ==========================================

    private String getAssignedResourceDisplay(Emergency em) {
        if (em != null && !departmentService.requiresPhysicalResource(em.getDepartmentId())) {
            if (em.getStatus() == EmergencyStatus.ACCEPTED
                    || em.getStatus() == EmergencyStatus.IN_PROGRESS
                    || em.getStatus() == EmergencyStatus.RESOLVED) {
                return "Direct Support";
            }
            return "Not Required";
        }
        return em != null ? getAssignedResourceName(em.getEmergencyId()) : "None";
    }

    private String getAssignedResourceName(int emergencyId) {
        ArrayList<Allocation> allocs = allocationStorage.getAllocationsByEmergencyId(emergencyId);
        for (Allocation a : allocs) {
            if (a.isActive()) {
                Resource r = resourceService.getResourceById(a.getResourceId());
                return r != null ? r.getResourceName() : "Unit #" + a.getResourceId();
            }
        }
        return "None";
    }

    private String getCapacityString(Resource r) {
        if (r instanceof Ambulance) {
            return ((Ambulance) r).getPatientCapacity() + " beds";
        } else if (r instanceof FireTruck) {
            return ((FireTruck) r).getWaterCapacity() + " L";
        } else if (r instanceof RescueTeam) {
            return ((RescueTeam) r).getTeamMembers() + " members";
        }
        return "N/A";
    }

    private boolean isBackInput(String input) {
        return input != null && input.trim().equals("0");
    }

    private void waitForBack(String previousMenuLabel) {
        while (true) {
            System.out.println("\n 0. Back to " + previousMenuLabel);
            System.out.print("Select an option (0): ");
            String input = scanner.nextLine().trim();
            if (isBackInput(input)) {
                return;
            }
            System.out.println("[!] Invalid selection. Enter 0 to return to " + previousMenuLabel + ".");
        }
    }

    private String truncate(String text, int maxLen) {
        if (text == null)
            return "";
        if (text.length() <= maxLen)
            return text;
        return text.substring(0, maxLen - 3) + "...";
    }

    public void shutdown() {
        System.out.println("[*] Stopping emergency queue processor...");
        if (emergencyProcessor != null) {
            emergencyProcessor.stopProcessing();
        }
        System.out.println("[*] Application closed gracefully.");
    }
}
