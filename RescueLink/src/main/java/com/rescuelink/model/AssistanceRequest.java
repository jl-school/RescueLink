package com.rescuelink.model;

import java.time.LocalDateTime;

public record AssistanceRequest(int requestId, int householdId, int submittedBy, Integer incidentId,
                                String requestType, String priority, String details,
                                LocalDateTime submittedAt, String status, Integer assignedTo) { }
