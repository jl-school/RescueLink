package com.rescuelink.ui;

import com.rescuelink.model.User;
import com.rescuelink.service.UserService;

import java.util.List;

/** Home menu for Relief Coordinator. */
public class ReliefCoordinatorMenu extends RoleMenu {
    private final ReliefMenu reliefMenu;

    public ReliefCoordinatorMenu(UserService userService, ConsoleInput input) {
        super(userService, input);
        this.reliefMenu = new ReliefMenu(input);
    }

    @Override
    protected List<String> roleOptions(User user) {
        return List.of("Relief inventory and distributions");
    }

    @Override
    protected void handleRoleOption(User user, int index) {
        if(index==0)reliefMenu.run(user);
    }
}
