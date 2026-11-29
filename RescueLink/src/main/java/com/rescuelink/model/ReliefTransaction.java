package com.rescuelink.model;

import java.time.LocalDateTime;

public record ReliefTransaction(int transactionId,int itemId,String itemName,String type,int quantity,
                                Integer householdId,Integer centerId,Integer incidentId,int recordedBy,
                                LocalDateTime transactionDate,String notes) { }
