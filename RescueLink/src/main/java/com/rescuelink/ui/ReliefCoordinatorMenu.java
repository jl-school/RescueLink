package com.rescuelink.ui;

import com.rescuelink.model.User;
import com.rescuelink.service.UserService;

import java.util.List;

/** Home menu for Relief Coordinator. Role-specific modules will be added in later versions. */
public class ReliefCoordinatorMenu extends RoleMenu {
    private final EvacuationMenu evacuationMenu;
    private final ReliefMenu reliefMenu;

    public ReliefCoordinatorMenu(UserService userService, ConsoleInput input) {
        super(userService, input);
        this.evacuationMenu = new EvacuationMenu(input);
        this.reliefMenu = new ReliefMenu(input);
    }

    @Override
    protected List<String> roleOptions(User user) {
        return List.of("Evacuation center occupancy", "Relief inventory and distributions");
    }

    @Override
    protected void handleRoleOption(User user, int index) {
        if(index==0)evacuationMenu.run(user);else if(index==1)reliefMenu.run(user);
    }
}
