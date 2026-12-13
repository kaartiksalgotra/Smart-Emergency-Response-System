package com.emergency;

import com.emergency.console.ConsoleApp;
import com.emergency.storage.DepartmentStorage;
import com.emergency.storage.UserStorage;
import com.emergency.storage.EmergencyStorage;
import com.emergency.storage.ResourceStorage;
import com.emergency.storage.AllocationStorage;
import com.emergency.storage.NotificationStorage;

import com.emergency.service.DepartmentService;
import com.emergency.service.UserService;
import com.emergency.service.AuthenticationService;
import com.emergency.service.EmergencyService;
import com.emergency.service.ResourceService;
import com.emergency.service.AllocationService;
import com.emergency.service.NotificationService;
import com.emergency.service.DashboardService;

import com.emergency.threading.EmergencyQueue;
import com.emergency.threading.EmergencyProcessor;

public class Main {

        public static void main(String[] args) {

                // 1. Creating storage objects (with resilient in-memory fallback)
                DepartmentStorage departmentStorage = new DepartmentStorage();
                UserStorage userStorage = new UserStorage(departmentStorage);
                EmergencyStorage emergencyStorage = new EmergencyStorage();
                ResourceStorage resourceStorage = new ResourceStorage(departmentStorage);
                AllocationStorage allocationStorage = new AllocationStorage();
                NotificationStorage notificationStorage = new NotificationStorage();

                // 2. Creating service objects
                DepartmentService departmentService = new DepartmentService(departmentStorage);
                UserService userService = new UserService(userStorage, departmentStorage);
                AuthenticationService authenticationService = new AuthenticationService(userStorage);
                EmergencyService emergencyService = new EmergencyService(emergencyStorage, departmentStorage);
                ResourceService resourceService = new ResourceService(resourceStorage, departmentStorage);
                AllocationService allocationService = new AllocationService(
                                emergencyStorage,
                                resourceStorage,
                                allocationStorage,
                                departmentStorage);
                NotificationService notificationService = new NotificationService(notificationStorage,
                                departmentStorage);
                DashboardService dashboardService = new DashboardService(
                                emergencyStorage,
                                resourceStorage);

                // 3. Creating multithreading queue & background worker
                EmergencyQueue emergencyQueue = new EmergencyQueue();
                emergencyQueue.loadPendingFromStorage(emergencyStorage);

                EmergencyProcessor emergencyProcessor = new EmergencyProcessor(
                                emergencyQueue,
                                allocationService);
                emergencyProcessor.startProcessing();

                // 4. Starting Console Application
                ConsoleApp consoleApp = new ConsoleApp(
                                userService,
                                authenticationService,
                                emergencyService,
                                resourceService,
                                allocationService,
                                notificationService,
                                dashboardService,
                                departmentService,
                                emergencyStorage,
                                resourceStorage,
                                allocationStorage,
                                notificationStorage,
                                emergencyQueue,
                                emergencyProcessor);

                consoleApp.start();
        }
}
