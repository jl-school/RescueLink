package com.rescuelink.dao;

import com.rescuelink.model.*;
import com.rescuelink.util.DateTimeUtil;
import java.sql.*;
import java.util.*;

/** Read-only proposal dashboard and analytical report queries. */
public final class ReportDao {
    private final ActivityLogDao audit=new ActivityLogDao();
    public SystemReport dashboard(User actor){return build(actor,Permission.VIEW_DASHBOARD,"RescueLink Operations Dashboard",List.of(
        section("Open assistance requests",List.of("Open requests"),"SELECT COUNT(*) FROM AssistanceRequests WHERE status IN ('OPEN','IN_PROGRESS')"),
        section("Incidents by status",List.of("Status","Incidents"),"SELECT status,COUNT(*) FROM Incidents GROUP BY status ORDER BY status"),
        section("Evacuation center occupancy",List.of("Center","Location","Occupancy","Capacity","Status"),"SELECT center_name,location,current_occupancy,capacity,center_status FROM EvacuationCenters ORDER BY center_name"),
        section("Low-stock alerts",List.of("Item","Category","Quantity","Unit","Reorder level"),"SELECT item_name,category,current_quantity,unit,reorder_level FROM ReliefInventory WHERE current_quantity<=reorder_level ORDER BY item_name")));
    }
    public SystemReport incidentRelief(User actor){return build(actor,Permission.VIEW_REPORTS,"Disaster Incident and Relief Distribution Summary",List.of(
        section("Incidents",List.of("Reported date","Location","Type","Status","Count"),"SELECT date(reported_at),location,incident_type,status,COUNT(*) FROM Incidents GROUP BY date(reported_at),location,incident_type,status ORDER BY date(reported_at) DESC,location"),
        section("Relief received and distributed",List.of("Item","Received","Distributed","Remaining stock","Unit","Low stock"),"SELECT i.item_name,COALESCE(SUM(CASE WHEN t.transaction_type='RECEIVED' THEN t.quantity ELSE 0 END),0),COALESCE(SUM(CASE WHEN t.transaction_type='DISTRIBUTED' THEN t.quantity ELSE 0 END),0),i.current_quantity,i.unit,CASE WHEN i.current_quantity<=i.reorder_level THEN 'YES' ELSE 'NO' END FROM ReliefInventory i LEFT JOIN ReliefTransactions t ON t.item_id=i.item_id GROUP BY i.item_id ORDER BY i.item_name")));
    }
    public SystemReport householdEvacuation(User actor){return build(actor,Permission.VIEW_REPORTS,"Vulnerable Households and Evacuation Occupancy Report",List.of(
        section("Households by purok and vulnerability",List.of("Purok / address","Vulnerability","Households","Members","Seniors","PWD","Children","Pregnant"),"SELECT address_purok,vulnerability_level,COUNT(*),SUM(member_count),SUM(num_seniors),SUM(num_pwd),SUM(num_children),SUM(num_pregnant) FROM Households GROUP BY address_purok,vulnerability_level ORDER BY address_purok,vulnerability_level"),
        section("Households served versus unserved",List.of("Status","Households"),"SELECT CASE WHEN EXISTS(SELECT 1 FROM ReliefTransactions t WHERE t.household_id=h.household_id AND t.transaction_type='DISTRIBUTED') THEN 'SERVED' ELSE 'UNSERVED' END,COUNT(*) FROM Households h GROUP BY 1 ORDER BY 1"),
        section("Evacuation occupancy",List.of("Center","Location","Occupancy","Capacity","Occupancy percent","Status"),"SELECT center_name,location,current_occupancy,capacity,ROUND(100.0*current_occupancy/capacity,1),center_status FROM EvacuationCenters ORDER BY center_name")));
    }
    public void recordExport(User actor,SystemReport report,String format,String filename){DatabaseConnection.inTransaction(c->{User a=require(c,actor,Permission.VIEW_REPORTS);audit.record(c,a.userId(),"REPORT_EXPORTED","Reports",null,report.title()+" exported as "+format+" to "+filename);return null;});}
    private SystemReport build(User actor,Permission permission,String title,List<QuerySection> querySections){return DatabaseConnection.withConnection(c->{User a=require(c,actor,permission);List<ReportSection> sections=new ArrayList<>();for(QuerySection q:querySections)sections.add(run(c,q));return new SystemReport(title,java.time.LocalDateTime.now(),a.fullName(),List.copyOf(sections));});}
    private static QuerySection section(String title,List<String> headers,String sql){return new QuerySection(title,headers,sql);}
    private static ReportSection run(Connection c,QuerySection q)throws SQLException{List<List<String>> rows=new ArrayList<>();try(PreparedStatement p=c.prepareStatement(q.sql);ResultSet r=p.executeQuery()){ResultSetMetaData m=r.getMetaData();while(r.next()){List<String> row=new ArrayList<>();for(int i=1;i<=m.getColumnCount();i++){Object v=r.getObject(i);row.add(v==null?"":v.toString());}rows.add(List.copyOf(row));}}return new ReportSection(q.title,q.headers,List.copyOf(rows));}
    private static User require(Connection c,User actor,Permission permission)throws SQLException{if(actor==null)throw new AccessDeniedException("You are not logged in.");try(PreparedStatement p=c.prepareStatement("SELECT * FROM Users WHERE user_id=?")){p.setInt(1,actor.userId());try(ResultSet r=p.executeQuery()){if(!r.next())throw new AccessDeniedException("Account no longer exists.");User u=new User(r.getInt("user_id"),r.getString("full_name"),r.getString("username"),r.getString("password_hash"),Role.valueOf(r.getString("role")),r.getString("contact_details"),AccountStatus.valueOf(r.getString("account_status")),DateTimeUtil.parse(r.getString("created_at")));if(!u.hasPermission(permission))throw new AccessDeniedException("You do not have permission to view this report.");return u;}}}
    private record QuerySection(String title,List<String> headers,String sql){}
}
