package com.rescuelink.dao;

import com.rescuelink.model.*;
import com.rescuelink.util.DateTimeUtil;
import java.sql.*;
import java.util.*;

/** Transactional evacuation center and occupancy operations. */
public final class EvacuationDao {
    private final ActivityLogDao audit=new ActivityLogDao();

    public int createCenter(User actor,String name,String location,int capacity,String contact){
        return DatabaseConnection.inTransaction(c->{User a=require(c,actor,Permission.MANAGE_EVACUATION);
            try(PreparedStatement p=c.prepareStatement("INSERT INTO EvacuationCenters(center_name,location,capacity,center_status,contact_person) VALUES(?,?,?,'OPEN',?)",Statement.RETURN_GENERATED_KEYS)){
                p.setString(1,name);p.setString(2,location);p.setInt(3,capacity);p.setString(4,contact);p.executeUpdate();try(ResultSet r=p.getGeneratedKeys()){r.next();int id=r.getInt(1);audit.record(c,a.userId(),"EVACUATION_CENTER_CREATED","EvacuationCenters",id,"Created center '"+name+"' with capacity "+capacity);return id;}}
        });
    }
    public void updateCenter(User actor,int id,String name,String location,int capacity,String status,String contact){
        DatabaseConnection.inTransaction(c->{User a=require(c,actor,Permission.MANAGE_EVACUATION);int occupancy;
            try(PreparedStatement p=c.prepareStatement("SELECT current_occupancy FROM EvacuationCenters WHERE center_id=?")){p.setInt(1,id);try(ResultSet r=p.executeQuery()){if(!r.next())throw new IllegalArgumentException("Evacuation center not found.");occupancy=r.getInt(1);}}
            if(capacity<occupancy)throw new IllegalArgumentException("Capacity cannot be lower than current occupancy ("+occupancy+").");
            String newStatus="CLOSED".equals(status)?"CLOSED":(occupancy>=capacity?"FULL":"OPEN");
            try(PreparedStatement p=c.prepareStatement("UPDATE EvacuationCenters SET center_name=?,location=?,capacity=?,center_status=?,contact_person=?,last_updated=datetime('now','localtime') WHERE center_id=?")){p.setString(1,name);p.setString(2,location);p.setInt(3,capacity);p.setString(4,newStatus);p.setString(5,contact);p.setInt(6,id);p.executeUpdate();}
            audit.record(c,a.userId(),"EVACUATION_CENTER_UPDATED","EvacuationCenters",id,"Updated center '"+name+"'; capacity="+capacity+", status="+newStatus);return null;});
    }
    public List<EvacuationCenter> centers(User actor){return DatabaseConnection.withConnection(c->{require(c,actor,Permission.VIEW_EVACUATION);List<EvacuationCenter> out=new ArrayList<>();try(PreparedStatement p=c.prepareStatement("SELECT * FROM EvacuationCenters ORDER BY center_name");ResultSet r=p.executeQuery()){while(r.next())out.add(new EvacuationCenter(r.getInt("center_id"),r.getString("center_name"),r.getString("location"),r.getInt("capacity"),r.getInt("current_occupancy"),r.getString("center_status"),r.getString("contact_person")));}return out;});}
    public int checkIn(User actor,int household,int center,int headcount){return DatabaseConnection.inTransaction(c->{User a=require(c,actor,Permission.MANAGE_EVACUATION);
        try(PreparedStatement p=c.prepareStatement("SELECT capacity,current_occupancy,center_status FROM EvacuationCenters WHERE center_id=?")){p.setInt(1,center);try(ResultSet r=p.executeQuery()){if(!r.next())throw new IllegalArgumentException("Evacuation center not found.");if("CLOSED".equals(r.getString("center_status")))throw new IllegalStateException("This center is closed.");if(headcount>r.getInt("capacity")-r.getInt("current_occupancy"))throw new IllegalStateException("Check-in exceeds the remaining center capacity.");}}
        try(PreparedStatement p=c.prepareStatement("SELECT member_count FROM Households WHERE household_id=?")){p.setInt(1,household);try(ResultSet r=p.executeQuery()){if(!r.next())throw new IllegalArgumentException("Household not found.");if(headcount>r.getInt(1))throw new IllegalArgumentException("Headcount cannot exceed the household member count.");}}
        try(PreparedStatement p=c.prepareStatement("UPDATE EvacuationCenters SET current_occupancy=current_occupancy+?,center_status=CASE WHEN current_occupancy+? >= capacity THEN 'FULL' ELSE 'OPEN' END,last_updated=datetime('now','localtime') WHERE center_id=? AND center_status<>'CLOSED' AND current_occupancy+?<=capacity")){p.setInt(1,headcount);p.setInt(2,headcount);p.setInt(3,center);p.setInt(4,headcount);if(p.executeUpdate()!=1)throw new IllegalStateException("Center capacity changed; check-in was not completed.");}
        try(PreparedStatement p=c.prepareStatement("INSERT INTO EvacueeRecords(household_id,center_id,headcount) VALUES(?,?,?)",Statement.RETURN_GENERATED_KEYS)){p.setInt(1,household);p.setInt(2,center);p.setInt(3,headcount);p.executeUpdate();try(ResultSet r=p.getGeneratedKeys()){r.next();int id=r.getInt(1);audit.record(c,a.userId(),"EVACUEE_CHECKED_IN","EvacueeRecords",id,"Checked in household "+household+" at center "+center+"; headcount="+headcount);return id;}}
    });}
    public void checkOut(User actor,int recordId){DatabaseConnection.inTransaction(c->{User a=require(c,actor,Permission.MANAGE_EVACUATION);int center,count,house;
        try(PreparedStatement p=c.prepareStatement("SELECT household_id,center_id,headcount FROM EvacueeRecords WHERE record_id=? AND checkout_at IS NULL")){p.setInt(1,recordId);try(ResultSet r=p.executeQuery()){if(!r.next())throw new IllegalArgumentException("Active evacuee record not found.");house=r.getInt(1);center=r.getInt(2);count=r.getInt(3);}}
        try(PreparedStatement p=c.prepareStatement("UPDATE EvacueeRecords SET checkout_at=datetime('now','localtime') WHERE record_id=? AND checkout_at IS NULL")){p.setInt(1,recordId);if(p.executeUpdate()!=1)throw new IllegalStateException("Record was already checked out.");}
        try(PreparedStatement p=c.prepareStatement("UPDATE EvacuationCenters SET current_occupancy=MAX(0,current_occupancy-?),center_status=CASE WHEN center_status='CLOSED' THEN 'CLOSED' WHEN current_occupancy-?>=capacity THEN 'FULL' ELSE 'OPEN' END,last_updated=datetime('now','localtime') WHERE center_id=?")){p.setInt(1,count);p.setInt(2,count);p.setInt(3,center);p.executeUpdate();}
        audit.record(c,a.userId(),"EVACUEE_CHECKED_OUT","EvacueeRecords",recordId,"Checked out household "+house+" from center "+center+"; headcount="+count);return null;});}
    public List<EvacueeRecord> activeRecords(User actor){return DatabaseConnection.withConnection(c->{require(c,actor,Permission.VIEW_EVACUATION);List<EvacueeRecord> out=new ArrayList<>();try(PreparedStatement p=c.prepareStatement("SELECT * FROM EvacueeRecords WHERE checkout_at IS NULL ORDER BY checkin_at");ResultSet r=p.executeQuery()){while(r.next())out.add(new EvacueeRecord(r.getInt("record_id"),r.getInt("household_id"),r.getInt("center_id"),DateTimeUtil.parse(r.getString("checkin_at")),null,r.getInt("headcount")));}return out;});}
    private static User require(Connection c,User actor,Permission perm)throws SQLException{if(actor==null)throw new AccessDeniedException("You are not logged in.");try(PreparedStatement p=c.prepareStatement("SELECT * FROM Users WHERE user_id=?")){p.setInt(1,actor.userId());try(ResultSet r=p.executeQuery()){if(!r.next())throw new AccessDeniedException("Account no longer exists.");User fresh=new User(r.getInt("user_id"),r.getString("full_name"),r.getString("username"),r.getString("password_hash"),Role.valueOf(r.getString("role")),r.getString("contact_details"),AccountStatus.valueOf(r.getString("account_status")),DateTimeUtil.parse(r.getString("created_at")));if(!fresh.hasPermission(perm))throw new AccessDeniedException("You do not have permission to perform this action.");return fresh;}}}
}
