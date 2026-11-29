package com.rescuelink.model;

import java.time.LocalDateTime;

public record Incident(int incidentId, int reportedBy, String incidentType, String priority, String location,
                       String description, LocalDateTime reportedAt, String status,
                       Integer assignedResponder, String responseNotes) { }
