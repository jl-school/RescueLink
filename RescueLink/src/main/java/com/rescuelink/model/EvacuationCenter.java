package com.rescuelink.model;

public record EvacuationCenter(int centerId,String centerName,String location,int capacity,
                               int currentOccupancy,String status,String contactPerson) { }
