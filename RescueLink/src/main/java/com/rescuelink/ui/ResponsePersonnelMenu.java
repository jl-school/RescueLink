package com.rescuelink.ui;

import com.rescuelink.model.User;
import com.rescuelink.service.UserService;

import java.util.List;

/** Home menu for Disaster Response Personnel. Role-specific modules will be added in later versions. */
public class ResponsePersonnelMenu extends RoleMenu {
    private final ResponseWorkflowMenu workflows;
    private final EvacuationMenu evacuationMenu;

    public ResponsePersonnelMenu(UserService userService, ConsoleInput input) {
        super(userService, input);
        this.workflows = new ResponseWorkflowMenu(input);
        this.evacuationMenu = new EvacuationMenu(input);
    }

    @Override
    protected List<String> roleOptions(User user) {
        return List.of("Households", "Incidents", "Assistance requests", "Evacuation centers and occupancy");
    }

    @Override
    protected void handleRoleOption(User user, int index) {
        if(index==0)workflows.households(user);else if(index==1)workflows.incidents(user);else if(index==2)workflows.requests(user);else if(index==3)evacuationMenu.run(user);
    }
}
