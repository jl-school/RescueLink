package com.rescuelink.model;

public record Household(int householdId, String headName, String addressPurok, String contactNo,
                        int memberCount, int seniors, int pwd, int children, int pregnant,
                        String vulnerabilityLevel, Integer residentUserId) { }
