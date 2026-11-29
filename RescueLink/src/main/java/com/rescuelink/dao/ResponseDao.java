package com.rescuelink.dao;

import com.rescuelink.model.*;
import com.rescuelink.util.DateTimeUtil;

import java.sql.*;
import java.util.*;

/** Persistence and transaction boundaries for households, incidents and assistance requests. */
public final class ResponseDao {
    private final ActivityLogDao audit = new ActivityLogDao();

    public int createHousehold(User actor, String head, String address, String contact, int members,
                               int seniors, int pwd, int children, int pregnant, String vulnerability,
                               Integer residentUserId) {
        return DatabaseConnection.inTransaction(c -> {
            User a = require(c, actor, Permission.MANAGE_HOUSEHOLDS);
            if (residentUserId != null) {
                try (PreparedStatement p = c.prepareStatement("SELECT 1 FROM Users WHERE user_id=? AND role='RESIDENT' AND account_status='ACTIVE'")) {
                    p.setInt(1, residentUserId);
                    try (ResultSet r = p.executeQuery()) { if (!r.next()) throw new IllegalArgumentException("Linked account must be an active resident."); }
                }
            }
            try (PreparedStatement p = c.prepareStatement("INSERT INTO Households(head_name,address_purok,contact_no,member_count,num_seniors,num_pwd,num_children,num_pregnant,vulnerability_level,registered_by,resident_user_id) VALUES(?,?,?,?,?,?,?,?,?,?,?)", Statement.RETURN_GENERATED_KEYS)) {
                p.setString(1, head); p.setString(2, address); p.setString(3, contact); p.setInt(4, members);
                p.setInt(5, seniors); p.setInt(6, pwd); p.setInt(7, children); p.setInt(8, pregnant);
                p.setString(9, vulnerability); p.setInt(10, a.userId());
                if (residentUserId == null) p.setNull(11, Types.INTEGER); else p.setInt(11, residentUserId);
                p.executeUpdate();
                try (ResultSet r = p.getGeneratedKeys()) { if (!r.next()) throw new SQLException("Missing household ID");
                    int id = r.getInt(1); audit.record(c, a.userId(), "HOUSEHOLD_CREATED", "Households", id, "Registered household '"+head+"' at "+address+"; members="+members+", vulnerability="+vulnerability); return id; }
            }
        });
    }

    public List<Household> households(User actor) {
        return DatabaseConnection.withConnection(c -> {
            User a = require(c, actor, Permission.VIEW_HOUSEHOLDS);
            String q = "SELECT * FROM Households" + (a.role() == Role.RESIDENT ? " WHERE resident_user_id=?" : "") + " ORDER BY household_id";
            List<Household> out = new ArrayList<>();
            try (PreparedStatement p = c.prepareStatement(q)) {
                if (a.role() == Role.RESIDENT) p.setInt(1, a.userId());
                try (ResultSet r = p.executeQuery()) { while (r.next()) out.add(new Household(r.getInt("household_id"),r.getString("head_name"),r.getString("address_purok"),r.getString("contact_no"),r.getInt("member_count"),r.getInt("num_seniors"),r.getInt("num_pwd"),r.getInt("num_children"),r.getInt("num_pregnant"),r.getString("vulnerability_level"),nullableInt(r,"resident_user_id"))); }
            } return out;
        });
    }

    public List<Household> searchHouseholds(User actor,String purok,String vulnerability){
        return DatabaseConnection.withConnection(c->{User a=require(c,actor,Permission.VIEW_HOUSEHOLDS);StringBuilder q=new StringBuilder("SELECT * FROM Households WHERE 1=1");if(a.role()==Role.RESIDENT)q.append(" AND resident_user_id=?");if(purok!=null&&!purok.isBlank())q.append(" AND address_purok LIKE ?");if(vulnerability!=null&&!vulnerability.isBlank())q.append(" AND vulnerability_level=?");q.append(" ORDER BY address_purok,household_id");List<Household> out=new ArrayList<>();try(PreparedStatement p=c.prepareStatement(q.toString())){int i=1;if(a.role()==Role.RESIDENT)p.setInt(i++,a.userId());if(purok!=null&&!purok.isBlank())p.setString(i++,"%"+purok.trim()+"%");if(vulnerability!=null&&!vulnerability.isBlank())p.setString(i,vulnerability.trim().toUpperCase(Locale.ROOT));try(ResultSet r=p.executeQuery()){while(r.next())out.add(mapHousehold(r));}}return out;});
    }

    public void updateHousehold(User actor,int id,String head,String address,String contact,int members,int seniors,int pwd,int children,int pregnant,String vulnerability,Integer residentId){DatabaseConnection.inTransaction(c->{User a=require(c,actor,Permission.MANAGE_HOUSEHOLDS);try(PreparedStatement p=c.prepareStatement("SELECT COALESCE(SUM(headcount),0) FROM EvacueeRecords WHERE household_id=? AND checkout_at IS NULL")){p.setInt(1,id);try(ResultSet r=p.executeQuery()){r.next();if(members<r.getInt(1))throw new IllegalArgumentException("Member count cannot be lower than this household's active evacuation headcount.");}}if(residentId!=null)try(PreparedStatement p=c.prepareStatement("SELECT 1 FROM Users WHERE user_id=? AND role='RESIDENT' AND account_status='ACTIVE'")){p.setInt(1,residentId);try(ResultSet r=p.executeQuery()){if(!r.next())throw new IllegalArgumentException("Linked account must be an active resident.");}}try(PreparedStatement p=c.prepareStatement("UPDATE Households SET head_name=?,address_purok=?,contact_no=?,member_count=?,num_seniors=?,num_pwd=?,num_children=?,num_pregnant=?,vulnerability_level=?,resident_user_id=? WHERE household_id=?")){p.setString(1,head);p.setString(2,address);p.setString(3,contact);p.setInt(4,members);p.setInt(5,seniors);p.setInt(6,pwd);p.setInt(7,children);p.setInt(8,pregnant);p.setString(9,vulnerability);if(residentId==null)p.setNull(10,Types.INTEGER);else p.setInt(10,residentId);p.setInt(11,id);if(p.executeUpdate()!=1)throw new IllegalArgumentException("Household not found.");}audit.record(c,a.userId(),"HOUSEHOLD_UPDATED","Households",id,"Updated household '"+head+"' at "+address+"; vulnerability="+vulnerability);return null;});}

    public int createIncident(User actor, String type, String priority, String location, String description) {
        return DatabaseConnection.inTransaction(c -> {
            User a = require(c, actor, Permission.MANAGE_INCIDENTS);
            try (PreparedStatement p = c.prepareStatement("INSERT INTO Incidents(reported_by,incident_type,priority,location,description) VALUES(?,?,?,?,?)", Statement.RETURN_GENERATED_KEYS)) {
                p.setInt(1,a.userId()); p.setString(2,type); p.setString(3,priority); p.setString(4,location); p.setString(5,description); p.executeUpdate();
            try (ResultSet r=p.getGeneratedKeys()) { r.next(); int id=r.getInt(1); audit.record(c,a.userId(),"INCIDENT_CREATED","Incidents",id,"Created "+priority+" "+type+" incident at "+location); return id; }
            }
        });
    }

    public List<Incident> incidents(User actor) {
        return DatabaseConnection.withConnection(c -> { require(c,actor,Permission.MANAGE_INCIDENTS); List<Incident> out=new ArrayList<>();
            try(PreparedStatement p=c.prepareStatement("SELECT * FROM Incidents ORDER BY reported_at DESC,incident_id DESC"); ResultSet r=p.executeQuery()) { while(r.next()) out.add(mapIncident(r)); } return out; });
    }

    public List<Incident> searchIncidents(User actor,String from,String to,String location,String type,String status){return DatabaseConnection.withConnection(c->{require(c,actor,Permission.MANAGE_INCIDENTS);StringBuilder q=new StringBuilder("SELECT * FROM Incidents WHERE 1=1");List<String> params=new ArrayList<>();if(from!=null){q.append(" AND date(reported_at)>=date(?)");params.add(from);}if(to!=null){q.append(" AND date(reported_at)<=date(?)");params.add(to);}if(location!=null&&!location.isBlank()){q.append(" AND location LIKE ?");params.add("%"+location.trim()+"%");}if(type!=null&&!type.isBlank()){q.append(" AND incident_type=?");params.add(type.trim());}if(status!=null&&!status.isBlank()){q.append(" AND status=?");params.add(status.trim().toUpperCase(Locale.ROOT));}q.append(" ORDER BY reported_at DESC,incident_id DESC");List<Incident> out=new ArrayList<>();try(PreparedStatement p=c.prepareStatement(q.toString())){for(int i=0;i<params.size();i++)p.setString(i+1,params.get(i));try(ResultSet r=p.executeQuery()){while(r.next())out.add(mapIncident(r));}}return out;});}

    public void updateIncident(User actor,int id,String status,String priority,Integer responder,String notes) {
        DatabaseConnection.inTransaction(c->{User a=require(c,actor,Permission.MANAGE_INCIDENTS);String old;
            try(PreparedStatement p=c.prepareStatement("SELECT status,priority FROM Incidents WHERE incident_id=?")){p.setInt(1,id);try(ResultSet r=p.executeQuery()){if(!r.next())throw new IllegalArgumentException("Incident not found.");old=r.getString(1)+"/"+r.getString(2);}}
            if(responder!=null)try(PreparedStatement p=c.prepareStatement("SELECT 1 FROM Users WHERE user_id=? AND role='RESPONSE_PERSONNEL' AND account_status='ACTIVE'")){p.setInt(1,responder);try(ResultSet r=p.executeQuery()){if(!r.next())throw new IllegalArgumentException("Assigned account must be active response personnel.");}}
            try(PreparedStatement p=c.prepareStatement("UPDATE Incidents SET status=?,priority=?,assigned_responder=COALESCE(?,assigned_responder),response_notes=? WHERE incident_id=?")){p.setString(1,status);p.setString(2,priority);if(responder==null)p.setNull(3,Types.INTEGER);else p.setInt(3,responder);p.setString(4,notes);p.setInt(5,id);p.executeUpdate();}
            audit.record(c,a.userId(),"INCIDENT_UPDATED","Incidents",id,"Incident status/priority changed from "+old+" to "+status+"/"+priority+(responder==null?"":"; responder="+responder));return null;});
    }

    public int createRequest(User actor,int householdId,Integer incidentId,String type,String priority,String details) {
        return DatabaseConnection.inTransaction(c -> { User a=require(c,actor,Permission.SUBMIT_REQUEST);
            if(a.role()==Role.RESIDENT) try(PreparedStatement p=c.prepareStatement("SELECT 1 FROM Households WHERE household_id=? AND resident_user_id=?")){p.setInt(1,householdId);p.setInt(2,a.userId());try(ResultSet r=p.executeQuery()){if(!r.next())throw new AccessDeniedException("Residents may submit requests only for their linked household.");}}
            try(PreparedStatement p=c.prepareStatement("INSERT INTO AssistanceRequests(household_id,submitted_by,incident_id,request_type,priority,details) VALUES(?,?,?,?,?,?)",Statement.RETURN_GENERATED_KEYS)){
                p.setInt(1,householdId);p.setInt(2,a.userId());if(incidentId==null)p.setNull(3,Types.INTEGER);else p.setInt(3,incidentId);p.setString(4,type);p.setString(5,priority);p.setString(6,details);p.executeUpdate();
                try(ResultSet r=p.getGeneratedKeys()){r.next();int id=r.getInt(1);audit.record(c,a.userId(),"REQUEST_CREATED","AssistanceRequests",id,"Created "+priority+" "+type+" request for household "+householdId);return id;}
            }
        });
    }

    public List<AssistanceRequest> requests(User actor) {
        return DatabaseConnection.withConnection(c -> { User a=require(c,actor,aPermission(actor)); List<AssistanceRequest> out=new ArrayList<>();
            String q="SELECT * FROM AssistanceRequests"+(a.role()==Role.RESIDENT?" WHERE submitted_by=?":"")+" ORDER BY submitted_at DESC,request_id DESC";
            try(PreparedStatement p=c.prepareStatement(q)){if(a.role()==Role.RESIDENT)p.setInt(1,a.userId());try(ResultSet r=p.executeQuery()){while(r.next())out.add(new AssistanceRequest(r.getInt("request_id"),r.getInt("household_id"),r.getInt("submitted_by"),nullableInt(r,"incident_id"),r.getString("request_type"),r.getString("priority"),r.getString("details"),DateTimeUtil.parse(r.getString("submitted_at")),r.getString("status"),nullableInt(r,"assigned_to")));}} return out; });
    }

    public void updateRequest(User actor,int id,String status,String priority,String notes) { updateRequest(actor,id,status,priority,null,notes); }
    public void updateRequest(User actor,int id,String status,String priority,Integer assignee,String notes) {
        DatabaseConnection.inTransaction(c->{User a=require(c,actor,Permission.MANAGE_REQUESTS);String old;
            try(PreparedStatement p=c.prepareStatement("SELECT status,priority,details FROM AssistanceRequests WHERE request_id=?")){p.setInt(1,id);try(ResultSet r=p.executeQuery()){if(!r.next())throw new IllegalArgumentException("Request not found.");old=r.getString("status")+"/"+r.getString("priority");}}
            if(assignee!=null)try(PreparedStatement p=c.prepareStatement("SELECT 1 FROM Users WHERE user_id=? AND role='RESPONSE_PERSONNEL' AND account_status='ACTIVE'")){p.setInt(1,assignee);try(ResultSet r=p.executeQuery()){if(!r.next())throw new IllegalArgumentException("Assignee must be active response personnel.");}}
            try(PreparedStatement p=c.prepareStatement("UPDATE AssistanceRequests SET status=?,priority=?,details=?,assigned_to=COALESCE(?,assigned_to) WHERE request_id=?")){p.setString(1,status);p.setString(2,priority);p.setString(3,notes);if(assignee==null)p.setNull(4,Types.INTEGER);else p.setInt(4,assignee);p.setInt(5,id);p.executeUpdate();}
            audit.record(c,a.userId(),"REQUEST_UPDATED","AssistanceRequests",id,"Request changed from "+old+" to "+status+"/"+priority);return null;});
    }

    private static Permission aPermission(User u){return u!=null&&u.role()==Role.RESIDENT?Permission.VIEW_OWN_REQUESTS:Permission.MANAGE_REQUESTS;}
    private static User require(Connection c,User actor,Permission permission)throws SQLException{
        if(actor==null)throw new AccessDeniedException("You are not logged in.");
        try(PreparedStatement p=c.prepareStatement("SELECT * FROM Users WHERE user_id=?")){p.setInt(1,actor.userId());try(ResultSet r=p.executeQuery()){if(!r.next())throw new AccessDeniedException("Account no longer exists.");User fresh=new User(r.getInt("user_id"),r.getString("full_name"),r.getString("username"),r.getString("password_hash"),Role.valueOf(r.getString("role")),r.getString("contact_details"),AccountStatus.valueOf(r.getString("account_status")),DateTimeUtil.parse(r.getString("created_at")));if(fresh.accountStatus()!=AccountStatus.ACTIVE||!fresh.hasPermission(permission))throw new AccessDeniedException("You do not have permission to perform this action.");return fresh;}}
    }
    private static Integer nullableInt(ResultSet r,String col)throws SQLException{int v=r.getInt(col);return r.wasNull()?null:v;}
    private static Household mapHousehold(ResultSet r)throws SQLException{return new Household(r.getInt("household_id"),r.getString("head_name"),r.getString("address_purok"),r.getString("contact_no"),r.getInt("member_count"),r.getInt("num_seniors"),r.getInt("num_pwd"),r.getInt("num_children"),r.getInt("num_pregnant"),r.getString("vulnerability_level"),nullableInt(r,"resident_user_id"));}
    private static Incident mapIncident(ResultSet r)throws SQLException{return new Incident(r.getInt("incident_id"),r.getInt("reported_by"),r.getString("incident_type"),r.getString("priority"),r.getString("location"),r.getString("description"),DateTimeUtil.parse(r.getString("reported_at")),r.getString("status"),nullableInt(r,"assigned_responder"),r.getString("response_notes"));}
}
