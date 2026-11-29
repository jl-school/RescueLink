package com.rescuelink.dao;

import com.rescuelink.model.*;
import com.rescuelink.util.DateTimeUtil;
import java.sql.*;
import java.util.*;

/** Inventory and stock movements are committed and audited atomically. */
public final class ReliefDao {
    private final ActivityLogDao audit=new ActivityLogDao();

    public int createItem(User actor,String name,String category,String unit,int reorder){
        return DatabaseConnection.inTransaction(c->{User a=require(c,actor,Permission.MANAGE_INVENTORY);
            try(PreparedStatement p=c.prepareStatement("INSERT INTO ReliefInventory(item_name,category,unit,reorder_level) VALUES(?,?,?,?)",Statement.RETURN_GENERATED_KEYS)){p.setString(1,name);p.setString(2,category);p.setString(3,unit);p.setInt(4,reorder);p.executeUpdate();try(ResultSet r=p.getGeneratedKeys()){r.next();int id=r.getInt(1);audit.record(c,a.userId(),"RELIEF_ITEM_CREATED","ReliefInventory",id,"Created inventory item '"+name+"' ("+unit+")");return id;}}
        });
    }
    public List<ReliefItem> items(User actor){return DatabaseConnection.withConnection(c->{require(c,actor,Permission.VIEW_INVENTORY);List<ReliefItem> out=new ArrayList<>();try(PreparedStatement p=c.prepareStatement("SELECT * FROM ReliefInventory ORDER BY item_name");ResultSet r=p.executeQuery()){while(r.next())out.add(new ReliefItem(r.getInt("item_id"),r.getString("item_name"),r.getString("category"),r.getInt("current_quantity"),r.getString("unit"),r.getInt("reorder_level")));}return out;});}
    public int receive(User actor,int item,int quantity,Integer incident,String notes){return move(actor,item,quantity,"RECEIVED",null,null,incident,notes);}
    public int distribute(User actor,int item,int quantity,Integer household,Integer center,Integer incident,String notes){
        if((household==null)==(center==null))throw new IllegalArgumentException("Choose exactly one household or evacuation center as the distribution destination.");
        return move(actor,item,quantity,"DISTRIBUTED",household,center,incident,notes);
    }
    private int move(User actor,int item,int quantity,String type,Integer household,Integer center,Integer incident,String notes){
        return DatabaseConnection.inTransaction(c->{User a=require(c,actor,Permission.MANAGE_INVENTORY);String itemName;int stock;
            try(PreparedStatement p=c.prepareStatement("SELECT item_name,current_quantity FROM ReliefInventory WHERE item_id=?")){p.setInt(1,item);try(ResultSet r=p.executeQuery()){if(!r.next())throw new IllegalArgumentException("Relief item not found.");itemName=r.getString(1);stock=r.getInt(2);}}
            if("RECEIVED".equals(type)&&stock>Integer.MAX_VALUE-quantity)throw new IllegalStateException("Receipt would exceed the supported stock quantity.");
            if("DISTRIBUTED".equals(type)){
                if(quantity>stock)throw new IllegalStateException("Insufficient stock: available "+stock+".");
                if(center!=null)try(PreparedStatement p=c.prepareStatement("SELECT 1 FROM EvacuationCenters WHERE center_id=? AND center_status<>'CLOSED'")){p.setInt(1,center);try(ResultSet r=p.executeQuery()){if(!r.next())throw new IllegalArgumentException("Distribution center does not exist or is closed.");}}
                try(PreparedStatement p=c.prepareStatement("UPDATE ReliefInventory SET current_quantity=current_quantity-?,last_updated=datetime('now','localtime') WHERE item_id=? AND current_quantity>=?")){p.setInt(1,quantity);p.setInt(2,item);p.setInt(3,quantity);if(p.executeUpdate()!=1)throw new IllegalStateException("Stock changed; distribution was not completed.");}
            }else try(PreparedStatement p=c.prepareStatement("UPDATE ReliefInventory SET current_quantity=current_quantity+?,last_updated=datetime('now','localtime') WHERE item_id=?")){p.setInt(1,quantity);p.setInt(2,item);if(p.executeUpdate()!=1)throw new IllegalArgumentException("Relief item not found.");}
            try(PreparedStatement p=c.prepareStatement("INSERT INTO ReliefTransactions(item_id,transaction_type,quantity,household_id,center_id,related_incident_id,recorded_by,notes) VALUES(?,?,?,?,?,?,?,?)",Statement.RETURN_GENERATED_KEYS)){
                p.setInt(1,item);p.setString(2,type);p.setInt(3,quantity);if(household==null)p.setNull(4,Types.INTEGER);else p.setInt(4,household);if(center==null)p.setNull(5,Types.INTEGER);else p.setInt(5,center);if(incident==null)p.setNull(6,Types.INTEGER);else p.setInt(6,incident);p.setInt(7,a.userId());p.setString(8,notes);p.executeUpdate();try(ResultSet r=p.getGeneratedKeys()){r.next();int id=r.getInt(1);audit.record(c,a.userId(),type.equals("RECEIVED")?"RELIEF_RECEIVED":"RELIEF_DISTRIBUTED","ReliefTransactions",id,(type.equals("RECEIVED")?"Received ":"Distributed ")+quantity+" "+itemName+(household!=null?" for household "+household:center!=null?" to center "+center:"")+(incident!=null?" related to incident "+incident:"")+(notes==null?"":"; "+notes));return id;}}
        });
    }
    public List<ReliefTransaction> history(User actor){return DatabaseConnection.withConnection(c->{require(c,actor,Permission.VIEW_INVENTORY);List<ReliefTransaction> out=new ArrayList<>();try(PreparedStatement p=c.prepareStatement("SELECT t.*,i.item_name FROM ReliefTransactions t JOIN ReliefInventory i ON i.item_id=t.item_id ORDER BY t.transaction_date DESC,t.transaction_id DESC");ResultSet r=p.executeQuery()){while(r.next())out.add(new ReliefTransaction(r.getInt("transaction_id"),r.getInt("item_id"),r.getString("item_name"),r.getString("transaction_type"),r.getInt("quantity"),nullable(r,"household_id"),nullable(r,"center_id"),nullable(r,"related_incident_id"),r.getInt("recorded_by"),DateTimeUtil.parse(r.getString("transaction_date")),r.getString("notes")));}return out;});}
    private static Integer nullable(ResultSet r,String col)throws SQLException{int v=r.getInt(col);return r.wasNull()?null:v;}
    private static User require(Connection c,User actor,Permission perm)throws SQLException{if(actor==null)throw new AccessDeniedException("You are not logged in.");try(PreparedStatement p=c.prepareStatement("SELECT * FROM Users WHERE user_id=?")){p.setInt(1,actor.userId());try(ResultSet r=p.executeQuery()){if(!r.next())throw new AccessDeniedException("Account no longer exists.");User fresh=new User(r.getInt("user_id"),r.getString("full_name"),r.getString("username"),r.getString("password_hash"),Role.valueOf(r.getString("role")),r.getString("contact_details"),AccountStatus.valueOf(r.getString("account_status")),DateTimeUtil.parse(r.getString("created_at")));if(!fresh.hasPermission(perm))throw new AccessDeniedException("You do not have permission to perform this action.");return fresh;}}}
}
