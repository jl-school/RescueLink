package com.rescuelink.ui;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ConsoleTableTest {
    @Test
    void rendersHeadersAndRowsWithMatchingBordersAndWidths() {
        List<String> lines = ConsoleTable.render(
                List.of("ID", "HOUSEHOLD", "OCCUPANCY"),
                List.of(List.of("2", "Community Hall", "2/30"), List.of("11", "Purok 1", "0/20")));

        assertEquals(6, lines.size());
        assertEquals(1, lines.stream().map(String::length).distinct().count());
        assertTrue(lines.get(2).contains("="));
        assertTrue(lines.get(3).contains("Community Hall"));
    }

    @Test
    void boundsWideCellsAndRemovesControlCharactersFromStoredText() {
        String hostile = "Very long item name that should be clipped\n\u001B[31mInjected";
        List<String> lines = ConsoleTable.render(List.of("ITEM", "NOTES"), List.of(List.of(hostile, "safe\ttext")));

        assertTrue(lines.stream().allMatch(line -> line.length() <= 116));
        assertTrue(lines.get(3).contains("..."));
        assertFalse(lines.stream().anyMatch(line -> line.contains("\u001B")));
        assertFalse(lines.get(3).contains("\n"));
    }
}
