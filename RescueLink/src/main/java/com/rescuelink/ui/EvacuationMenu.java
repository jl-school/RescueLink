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
        for(EvacuationCenter c:service.centers(actor))System.out.printf("#%d %-24s %-22s occupancy=%d/%d %s%n",c.centerId(),c.centerName(),c.location(),c.currentOccupancy(),c.capacity(),c.status());
        if(actor.hasPermission(Permission.MANAGE_EVACUATION)){
            int option=input.readInt("1 Check in household  2 Check out record  3 Change center details/status  0 Back: ",0,3);
            if(option==1){int id=service.checkIn(actor,input.readInt("Household ID: ",1,Integer.MAX_VALUE),input.readInt("Center ID: ",1,Integer.MAX_VALUE),input.readInt("Headcount: ",1,100000));System.out.println("Evacuees checked in. Record #"+id);}
            else if(option==2){for(EvacueeRecord r:service.activeRecords(actor))System.out.printf("Record #%d household=%d center=%d headcount=%d%n",r.recordId(),r.householdId(),r.centerId(),r.headcount());int id=input.readInt("Record ID: ",1,Integer.MAX_VALUE);service.checkOut(actor,id);System.out.println("Evacuees checked out.");}
            else if(option==3){int id=input.readInt("Center ID: ",1,Integer.MAX_VALUE);String name=input.readLine("Center name: "),location=input.readLine("Location: ");int capacity=input.readInt("Capacity: ",1,100000);String status=input.readLine("Status (OPEN/CLOSED): ");String contact=input.readLine("Contact (optional): ");service.updateCenter(actor,id,name,location,capacity,status,contact);System.out.println("Center updated.");}
        }
    }
}
