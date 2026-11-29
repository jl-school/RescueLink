package com.rescuelink.ui;

import com.rescuelink.model.User;
import com.rescuelink.service.UserService;

import java.util.List;

/** Home menu for Resident / Requester. Role-specific modules will be added in later versions. */
public class ResidentMenu extends RoleMenu {
    private final ResponseWorkflowMenu workflows;

    public ResidentMenu(UserService userService, ConsoleInput input) {
        super(userService, input);
        this.workflows = new ResponseWorkflowMenu(input);
    }

    @Override
    protected List<String> roleOptions(User user) {
        return List.of("My assistance requests");
    }

    @Override
    protected void handleRoleOption(User user, int index) {
        if(index==0)workflows.requests(user);
    }
}
