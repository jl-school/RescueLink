package com.rescuelink.service;

import com.rescuelink.dao.EvacuationDao;
import com.rescuelink.model.*;
import java.util.List;

public final class EvacuationService {
    private final EvacuationDao dao;
    public EvacuationService(EvacuationDao dao){this.dao=dao;}
    public int createCenter(User actor,String name,String location,int capacity,String contact){return dao.createCenter(actor,required(name,"Center name",100),required(location,"Location",200),positive(capacity,"Capacity"),optional(contact,100));}
    public void updateCenter(User actor,int id,String name,String location,int capacity,String status,String contact){
        if(id<1)throw new IllegalArgumentException("Invalid center ID.");String s=required(status,"Status",10).toUpperCase();if(!List.of("OPEN","CLOSED").contains(s))throw new IllegalArgumentException("Center status must be OPEN or CLOSED.");
        dao.updateCenter(actor,id,required(name,"Center name",100),required(location,"Location",200),positive(capacity,"Capacity"),s,optional(contact,100));
    }
    public List<EvacuationCenter> centers(User actor){return dao.centers(actor);}
    public int checkIn(User actor,int household,int center,int headcount){if(household<1||center<1)throw new IllegalArgumentException("Invalid household or center ID.");positive(headcount,"Headcount");return dao.checkIn(actor,household,center,headcount);}
    public void checkOut(User actor,int record){if(record<1)throw new IllegalArgumentException("Invalid evacuee record ID.");dao.checkOut(actor,record);}
    public List<EvacueeRecord> activeRecords(User actor){return dao.activeRecords(actor);}
    private static int positive(int v,String n){if(v<1||v>100000)throw new IllegalArgumentException(n+" must be between 1 and 100000.");return v;}
    private static String required(String v,String n,int max){String s=v==null?"":v.trim();if(s.isEmpty()||s.length()>max)throw new IllegalArgumentException(n+" is required and must be at most "+max+" characters.");return s;}
    private static String optional(String v,int max){String s=v==null?"":v.trim();if(s.length()>max)throw new IllegalArgumentException("Contact must be at most "+max+" characters.");return s.isEmpty()?null:s;}
}
