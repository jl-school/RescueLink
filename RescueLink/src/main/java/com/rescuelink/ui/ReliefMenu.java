package com.rescuelink.ui;

import com.rescuelink.dao.ReliefDao;
import com.rescuelink.model.*;
import com.rescuelink.service.ReliefService;

final class ReliefMenu {
    private final ReliefService service=new ReliefService(new ReliefDao());
    private final ConsoleInput input;
    ReliefMenu(ConsoleInput input){this.input=input;}
    void run(User actor){
        int action=input.readInt("1 Inventory  2 Add item  3 Record donation/receipt  4 Distribute  5 Transaction history  0 Back: ",0,5);
        if(action==2){int id=service.createItem(actor,input.readLine("Item name: "),input.readLine("Category: "),input.readLine("Unit: "),input.readInt("Reorder level: ",0,1000000));System.out.println("Inventory item created: #"+id);}
        else if(action==3){list(actor);int item=input.readInt("Item ID: ",1,Integer.MAX_VALUE),qty=input.readInt("Quantity received: ",1,1000000);String incident=input.readLine("Related incident ID (blank if none): ").trim();Integer inc=incident.isEmpty()?null:Integer.valueOf(incident);int id=service.receive(actor,item,qty,inc,input.readLine("Donation/source notes (optional): "));System.out.println("Receipt recorded: #"+id);}
        else if(action==4){list(actor);int item=input.readInt("Item ID: ",1,Integer.MAX_VALUE),qty=input.readInt("Quantity to distribute: ",1,1000000);String kind=input.readLine("Destination type (H household / C center): ").trim();Integer household=null,center=null;if(kind.equalsIgnoreCase("H"))household=input.readInt("Household ID: ",1,Integer.MAX_VALUE);else if(kind.equalsIgnoreCase("C"))center=input.readInt("Center ID: ",1,Integer.MAX_VALUE);else throw new IllegalArgumentException("Choose H or C.");String incident=input.readLine("Related incident ID (blank if none): ").trim();Integer inc=incident.isEmpty()?null:Integer.valueOf(incident);int id=service.distribute(actor,item,qty,household,center,inc,input.readLine("Notes (optional): "));System.out.println("Distribution recorded: #"+id);}
        else if(action==1)list(actor);
        else if(action==5){
            var history = service.history(actor);
            if (history.isEmpty()) {
                System.out.println("No relief transactions have been recorded.");
            } else {
                ConsoleTable.print(java.util.List.of("ID", "TYPE", "ITEM", "QUANTITY", "HOUSEHOLD", "CENTER", "RECORDED AT"),
                        history.stream().map(t -> java.util.List.of(
                                Integer.toString(t.transactionId()), t.type(), t.itemName(), Integer.toString(t.quantity()),
                                t.householdId() == null ? "-" : t.householdId().toString(),
                                t.centerId() == null ? "-" : t.centerId().toString(), t.transactionDate().toString())).toList());
            }
        }
    }
    private void list(User actor){
        var items = service.items(actor);
        if (items.isEmpty()) {
            System.out.println("No relief inventory items have been recorded.");
            return;
        }
        ConsoleTable.print(java.util.List.of("ID", "ITEM", "CATEGORY", "STOCK", "UNIT", "REORDER", "ALERT"),
                items.stream().map(i -> java.util.List.of(Integer.toString(i.itemId()), i.itemName(), i.category(),
                        Integer.toString(i.currentQuantity()), i.unit(), Integer.toString(i.reorderLevel()),
                        i.lowStock() ? "LOW STOCK" : "-" )).toList());
    }
}
