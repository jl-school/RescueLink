package com.rescuelink.ui;

import com.rescuelink.dao.ReportDao;
import com.rescuelink.model.*;
import com.rescuelink.service.ReportService;

import java.util.List;

final class ReportsMenu {
    private final ReportService reports=new ReportService(new ReportDao());
    private final ConsoleInput input;
    ReportsMenu(ConsoleInput input){this.input=input;}
    void run(User actor){
        int pick=input.readInt("1 Dashboard  2 Incident and relief summary  3 Household and evacuation report  0 Back: ",0,3);
        if(pick==0)return;
        SystemReport report=switch(pick){case 1->reports.dashboard(actor);case 2->reports.incidentRelief(actor);default->reports.householdEvacuation(actor);};
        System.out.println("\n" + report.title());
        System.out.println("Generated: " + report.generatedAt() + " | By: " + report.generatedBy());
        for(ReportSection section:report.sections()){
            System.out.println("\n-- " + section.title() + " --");
            if (section.rows().isEmpty()) {
                System.out.println("No records.");
            } else {
                ConsoleTable.print(section.headers(), section.rows());
            }
        }
        if(pick!=1&&input.readYesNo("Export this report?")){String format=input.readLine("Format (CSV/PDF): ");System.out.println("Saved report to "+reports.export(actor,report,format));}
    }
}
