package com.rescuelink.model;

import java.time.LocalDateTime;

public record EvacueeRecord(int recordId,int householdId,int centerId,LocalDateTime checkinAt,
                            LocalDateTime checkoutAt,int headcount) { }
