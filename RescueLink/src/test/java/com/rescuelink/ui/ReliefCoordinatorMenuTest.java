package com.rescuelink.ui;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

class ReliefCoordinatorMenuTest {
    @Test
    void menuOnlyOffersReliefInventoryWorkflows() {
        ReliefCoordinatorMenu menu = new ReliefCoordinatorMenu(null, null);

        List<String> options = menu.roleOptions(null);

        assertEquals(List.of("Relief inventory and distributions"), options);
        assertFalse(options.stream().anyMatch(option -> option.toLowerCase().contains("evacuation")));
    }
}
