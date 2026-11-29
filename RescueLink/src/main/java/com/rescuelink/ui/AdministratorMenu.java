package com.rescuelink.ui;

import com.rescuelink.model.User;
import com.rescuelink.dao.ActivityLogDao;
import com.rescuelink.service.UserService;

import java.util.List;

/** Home menu for System Administrator / Barangay Official. */
public class AdministratorMenu extends RoleMenu {

    private final UserManagementMenu userManagementMenu;
    private final AuditLogMenu auditLogMenu;
    private final ResponseWorkflowMenu workflows;
    private final EvacuationMenu evacuationMenu;
    private final ReliefMenu reliefMenu;
    private final ReportsMenu reportsMenu;

    public AdministratorMenu(UserService userService, ConsoleInput input) {
        super(userService, input);
        this.userManagementMenu = new UserManagementMenu(userService, input);
        this.auditLogMenu = new AuditLogMenu(new ActivityLogDao(), input);
        this.workflows = new ResponseWorkflowMenu(input);
        this.evacuationMenu = new EvacuationMenu(input);
        this.reliefMenu = new ReliefMenu(input);
        this.reportsMenu = new ReportsMenu(input);
    }

    @Override
    protected List<String> roleOptions(User user) {
        return List.of("Manage accounts", "View system audit logs", "Households", "Incidents", "Assistance requests", "Evacuation centers and occupancy", "Relief inventory and distributions", "Dashboard and reports");
    }

    @Override
    protected void handleRoleOption(User user, int index) {
        if (index == 0) {
            userManagementMenu.run(user);
        } else if (index == 1) {
            auditLogMenu.run(user);
        } else if(index==2) workflows.households(user);
        else if(index==3) workflows.incidents(user);
        else if(index==4) workflows.requests(user);
        else if(index==5) evacuationMenu.run(user);
        else if(index==6) reliefMenu.run(user);
        else if(index==7) reportsMenu.run(user);
    }
}
