package com.rescuelink.ui;

import com.rescuelink.dao.EvacuationDao;
import com.rescuelink.model.*;
import com.rescuelink.service.EvacuationService;

final class EvacuationMenu {
    private final EvacuationService service=new EvacuationService(new EvacuationDao());
    private final ConsoleInput input;
    EvacuationMenu(ConsoleInput input){this.input=input;}
    void run(User actor){
        if(actor.hasPermission(Permission.MANAGE_EVACUATION)&&input.readYesNo("Create an evacuation center?")){
            int id=service.createCenter(actor,input.readLine("Center name: "),input.readLine("Location: "),input.readInt("Capacity: ",1,100000),input.readLine("Contact person (optional): "));System.out.println("Center created: #"+id);
        }
        var centers = service.centers(actor);
        if (centers.isEmpty()) {
            System.out.println("No evacuation centers have been recorded.");
        } else {
            ConsoleTable.print(java.util.List.of("ID", "CENTER", "LOCATION", "OCCUPANCY", "CAPACITY", "STATUS"),
                    centers.stream().map(c -> java.util.List.of(Integer.toString(c.centerId()), c.centerName(), c.location(),
                            Integer.toString(c.currentOccupancy()), Integer.toString(c.capacity()), c.status())).toList());
        }
        if(actor.hasPermission(Permission.MANAGE_EVACUATION)){
            int option=input.readInt("1 Check in household  2 Check out record  3 Change center details/status  0 Back: ",0,3);
            if(option==1){int id=service.checkIn(actor,input.readInt("Household ID: ",1,Integer.MAX_VALUE),input.readInt("Center ID: ",1,Integer.MAX_VALUE),input.readInt("Headcount: ",1,100000));System.out.println("Evacuees checked in. Record #"+id);}
            else if(option==2){
                var records = service.activeRecords(actor);
                if (records.isEmpty()) {
                    System.out.println("No active evacuee records were found.");
                } else {
                    ConsoleTable.print(java.util.List.of("RECORD ID", "HOUSEHOLD ID", "CENTER ID", "HEADCOUNT"),
                            records.stream().map(r -> java.util.List.of(Integer.toString(r.recordId()),
                                    Integer.toString(r.householdId()), Integer.toString(r.centerId()),
                                    Integer.toString(r.headcount()))).toList());
                }
                int id=input.readInt("Record ID: ",1,Integer.MAX_VALUE);service.checkOut(actor,id);System.out.println("Evacuees checked out.");
            }
            else if(option==3){int id=input.readInt("Center ID: ",1,Integer.MAX_VALUE);String name=input.readLine("Center name: "),location=input.readLine("Location: ");int capacity=input.readInt("Capacity: ",1,100000);String status=input.readLine("Status (OPEN/CLOSED): ");String contact=input.readLine("Contact (optional): ");service.updateCenter(actor,id,name,location,capacity,status,contact);System.out.println("Center updated.");}
        }
    }
}
