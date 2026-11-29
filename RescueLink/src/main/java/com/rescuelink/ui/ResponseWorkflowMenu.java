package com.rescuelink.ui;

import com.rescuelink.dao.ResponseDao;
import com.rescuelink.model.*;
import com.rescuelink.service.ResponseService;
import java.util.List;

/** Console actions shared by the household, incident and request roles. */
final class ResponseWorkflowMenu {
    private final ResponseService service = new ResponseService(new ResponseDao());
    private final ConsoleInput input;
    ResponseWorkflowMenu(ConsoleInput input){this.input=input;}
    void households(User u){
        if(u.hasPermission(Permission.MANAGE_HOUSEHOLDS)){
            int action=input.readInt("1 Register  2 Search  3 Edit  0 List all: ",0,3);
            if(action==2){String purok=input.readLine("Purok/address contains (blank any): ");String level=input.readLine("Vulnerability LOW/MODERATE/HIGH (blank any): ");printHouseholds(service.searchHouseholds(u,purok,level));return;}
            if(action==3){int id=input.readInt("Household ID: ",1,Integer.MAX_VALUE);editHousehold(u,id);return;}
            if(action==0){printHouseholds(service.households(u));return;}
            System.out.println("  Register household");String head=input.readLine("Head name: "),address=input.readLine("Address/purok: "),contact=input.readLine("Contact (optional): ");
            int members=input.readInt("Member count: ",1,1000),s=input.readInt("Seniors: ",0,members),p=input.readInt("PWD members: ",0,members),ch=input.readInt("Children: ",0,members),pr=input.readInt("Pregnant members: ",0,members);
            String level=input.readLine("Vulnerability (LOW/MODERATE/HIGH): ");String link=input.readLine("Linked resident user ID (blank for none): ").trim();Integer resident=link.isEmpty()?null:Integer.valueOf(link);
            System.out.println("Household registered with ID "+service.registerHousehold(u,head,address,contact,members,s,p,ch,pr,level,resident));
        }
        printHouseholds(service.households(u));
    }
    private void editHousehold(User u,int id){String head=input.readLine("Head name: "),address=input.readLine("Address/purok: "),contact=input.readLine("Contact (optional): ");int members=input.readInt("Member count: ",1,1000),s=input.readInt("Seniors: ",0,members),p=input.readInt("PWD members: ",0,members),ch=input.readInt("Children: ",0,members),pr=input.readInt("Pregnant members: ",0,members);String level=input.readLine("Vulnerability (LOW/MODERATE/HIGH): "),link=input.readLine("Linked resident user ID (blank to clear): ").trim();Integer resident=link.isEmpty()?null:Integer.valueOf(link);service.updateHousehold(u,id,head,address,contact,members,s,p,ch,pr,level,resident);System.out.println("Household updated.");}
    private void printHouseholds(List<Household> households){
        if (households.isEmpty()) {
            System.out.println("No household records were found.");
            return;
        }
        ConsoleTable.print(List.of("ID", "HOUSEHOLD HEAD", "ADDRESS / PUROK", "MEMBERS", "VULNERABILITY"),
                households.stream().map(h -> List.of(Integer.toString(h.householdId()), h.headName(), h.addressPurok(),
                        Integer.toString(h.memberCount()), h.vulnerabilityLevel())).toList());
    }
    void incidents(User u){
        System.out.println("1 Report incident  2 List incidents  3 Update incident  4 Search incidents  0 Back");int choice=input.readInt("Select: ",0,4);
        if(choice==1){int id=service.reportIncident(u,input.readLine("Type: "),input.readLine("Priority (LOW/MEDIUM/HIGH/CRITICAL): "),input.readLine("Location: "),input.readLine("Description (optional): "));System.out.println("Incident recorded: #"+id);}
        else if(choice==2)printIncidents(service.incidents(u));
        else if(choice==3){int id=input.readInt("Incident ID: ",1,Integer.MAX_VALUE);String status=input.readLine("Status (OPEN/IN_PROGRESS/RESOLVED/ARCHIVED/VOIDED): "),priority=input.readLine("Priority (LOW/MEDIUM/HIGH/CRITICAL): ");String assignee=input.readLine("Responder user ID (blank unchanged): ").trim();Integer responder=assignee.isEmpty()?null:Integer.valueOf(assignee);String text=input.readLine("Response notes (optional): ");service.updateIncident(u,id,status,priority,responder,text);System.out.println("Incident updated.");}
        else if(choice==4){String from=input.readLine("From date YYYY-MM-DD (blank any): "),to=input.readLine("To date YYYY-MM-DD (blank any): "),location=input.readLine("Location contains (blank any): "),type=input.readLine("Incident type (blank any): "),status=input.readLine("Status (blank any): ");printIncidents(service.searchIncidents(u,from,to,location,type,status));}
    }
    private void printIncidents(List<Incident> incidents){
        if (incidents.isEmpty()) {
            System.out.println("No incident records were found.");
            return;
        }
        ConsoleTable.print(List.of("ID", "STATUS", "PRIORITY", "TYPE", "LOCATION"),
                incidents.stream().map(i -> List.of(Integer.toString(i.incidentId()), i.status(), i.priority(),
                        i.incidentType(), i.location())).toList());
    }
    void requests(User u){
        if(u.hasPermission(Permission.SUBMIT_REQUEST)){String create=input.readLine("Create a request? (y/n): ");if(create.trim().equalsIgnoreCase("y")){int household=input.readInt("Household ID: ",1,Integer.MAX_VALUE);String incident=input.readLine("Related incident ID (blank if none): ").trim();Integer inc=incident.isEmpty()?null:Integer.valueOf(incident);int id=service.submitRequest(u,household,inc,input.readLine("Request type: "),input.readLine("Priority (LOW/MEDIUM/HIGH/CRITICAL): "),input.readLine("Details (optional): "));System.out.println("Request recorded: #"+id);}}
        List<AssistanceRequest> requests=service.requests(u);
        if (requests.isEmpty()) {
            System.out.println("No assistance requests were found.");
        } else {
            ConsoleTable.print(List.of("REQUEST ID", "HOUSEHOLD ID", "STATUS", "PRIORITY", "REQUEST TYPE"),
                    requests.stream().map(r -> List.of(Integer.toString(r.requestId()), Integer.toString(r.householdId()),
                            r.status(), r.priority(), r.requestType())).toList());
        }
        if(u.hasPermission(Permission.MANAGE_REQUESTS)&&!requests.isEmpty()&&input.readYesNo("Update a request?")){int id=input.readInt("Request ID: ",1,Integer.MAX_VALUE);String status=input.readLine("Status: "),priority=input.readLine("Priority: "),assignee=input.readLine("Responder user ID (blank unchanged): ").trim();Integer responder=assignee.isEmpty()?null:Integer.valueOf(assignee);String details=input.readLine("Updated details/notes (optional): ");service.assignRequest(u,id,status,priority,responder,details);System.out.println("Request updated.");}
    }
}
