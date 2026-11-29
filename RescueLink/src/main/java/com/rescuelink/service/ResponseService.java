package com.rescuelink.service;

import com.rescuelink.dao.ResponseDao;
import com.rescuelink.model.*;
import java.util.List;
import java.util.Locale;

/** Validates response workflow data before delegating to the transactional DAO. */
public final class ResponseService {
    private final ResponseDao dao;
    public ResponseService(ResponseDao dao) { this.dao = dao; }

    public int registerHousehold(User actor,String head,String address,String contact,int members,int seniors,int pwd,int children,int pregnant,String level,Integer residentId) {
        String h=required(head,"Head name",100), a=required(address,"Address/purok",200), l=required(level,"Vulnerability",20).toUpperCase(Locale.ROOT);
        String c=optional(contact,100,"Contact");
        if(!List.of("LOW","MODERATE","HIGH").contains(l))throw new IllegalArgumentException("Vulnerability must be LOW, MODERATE, or HIGH.");
        if(members<1||members>1000||seniors<0||pwd<0||children<0||pregnant<0||seniors>members||pwd>members||children>members||pregnant>members)throw new IllegalArgumentException("Member count must be 1–1000 and each vulnerability count must be between 0 and the member count.");
        return dao.createHousehold(actor,h,a,c,members,seniors,pwd,children,pregnant,l,residentId);
    }
    public List<Household> households(User actor){return dao.households(actor);}
    public List<Household> searchHouseholds(User actor,String purok,String vulnerability){String v=optional(vulnerability,20);if(v!=null){v=v.toUpperCase(Locale.ROOT);if(!List.of("LOW","MODERATE","HIGH").contains(v))throw new IllegalArgumentException("Invalid vulnerability level.");}return dao.searchHouseholds(actor,optional(purok,200),v);}
    public void updateHousehold(User actor,int id,String head,String address,String contact,int members,int seniors,int pwd,int children,int pregnant,String level,Integer residentId){if(id<1)throw new IllegalArgumentException("Invalid household ID.");String h=required(head,"Head name",100),a=required(address,"Address/purok",200),l=required(level,"Vulnerability",20).toUpperCase(Locale.ROOT);if(!List.of("LOW","MODERATE","HIGH").contains(l))throw new IllegalArgumentException("Invalid vulnerability level.");if(members<1||members>1000||seniors<0||pwd<0||children<0||pregnant<0||seniors>members||pwd>members||children>members||pregnant>members)throw new IllegalArgumentException("Invalid household member counts.");dao.updateHousehold(actor,id,h,a,optional(contact,100,"Contact"),members,seniors,pwd,children,pregnant,l,residentId);}
    public int reportIncident(User actor,String type,String location,String description){return reportIncident(actor,type,"MEDIUM",location,description);}
    public int reportIncident(User actor,String type,String priority,String location,String description){String p=required(priority,"Priority",20).toUpperCase(Locale.ROOT);if(!List.of("LOW","MEDIUM","HIGH","CRITICAL").contains(p))throw new IllegalArgumentException("Invalid incident priority.");return dao.createIncident(actor,required(type,"Incident type",80),p,required(location,"Location",200),optional(description,1000,"Description"));}
    public List<Incident> incidents(User actor){return dao.incidents(actor);}
    public List<Incident> searchIncidents(User actor,String from,String to,String location,String type,String status){String f=date(from),t=date(to);if(f!=null&&t!=null&&f.compareTo(t)>0)throw new IllegalArgumentException("Start date must not follow end date.");String s=optional(status,20);if(s!=null){s=s.toUpperCase(Locale.ROOT);if(!List.of("OPEN","IN_PROGRESS","RESOLVED","ARCHIVED","VOIDED").contains(s))throw new IllegalArgumentException("Invalid incident status.");}return dao.searchIncidents(actor,f,t,optional(location,200),optional(type,80),s);}
    public void updateIncident(User actor,int id,String status,Integer responder,String notes){String current=incidents(actor).stream().filter(i->i.incidentId()==id).map(Incident::priority).findFirst().orElse("MEDIUM");updateIncident(actor,id,status,current,responder,notes);}
    public void updateIncident(User actor,int id,String status,String priority,Integer responder,String notes){
        if(id<1)throw new IllegalArgumentException("Invalid incident ID.");
        String s=required(status,"Status",20).toUpperCase(Locale.ROOT);
        if(!List.of("OPEN","IN_PROGRESS","RESOLVED","ARCHIVED","VOIDED").contains(s))throw new IllegalArgumentException("Invalid incident status.");
        String p=required(priority,"Priority",20).toUpperCase(Locale.ROOT);if(!List.of("LOW","MEDIUM","HIGH","CRITICAL").contains(p))throw new IllegalArgumentException("Invalid incident priority.");
        dao.updateIncident(actor,id,s,p,responder,optional(notes,1000,"Response notes"));
    }
    public int submitRequest(User actor,int householdId,Integer incidentId,String type,String priority,String details){
        if(householdId<1||incidentId!=null&&incidentId<1)throw new IllegalArgumentException("Invalid household or incident ID.");
        String t=required(type,"Request type",80), p=required(priority,"Priority",20).toUpperCase(Locale.ROOT);
        if(!List.of("LOW","MEDIUM","HIGH","CRITICAL").contains(p))throw new IllegalArgumentException("Priority must be LOW, MEDIUM, HIGH, or CRITICAL.");
        return dao.createRequest(actor,householdId,incidentId,t,p,optional(details,1000,"Details"));
    }
    public List<AssistanceRequest> requests(User actor){return dao.requests(actor);}
    public void updateRequest(User actor,int id,String status,String priority,String details){
        if(id<1)throw new IllegalArgumentException("Invalid request ID.");
        String s=required(status,"Status",20).toUpperCase(Locale.ROOT),p=required(priority,"Priority",20).toUpperCase(Locale.ROOT);
        if(!List.of("OPEN","IN_PROGRESS","FULFILLED","ARCHIVED","VOIDED").contains(s))throw new IllegalArgumentException("Invalid request status.");
        if(!List.of("LOW","MEDIUM","HIGH","CRITICAL").contains(p))throw new IllegalArgumentException("Invalid request priority.");
        dao.updateRequest(actor,id,s,p,optional(details,1000,"Details"));
    }
    public void assignRequest(User actor,int id,String status,String priority,Integer assignee,String details){if(assignee!=null&&assignee<1)throw new IllegalArgumentException("Invalid responder ID.");if(id<1)throw new IllegalArgumentException("Invalid request ID.");String s=required(status,"Status",20).toUpperCase(Locale.ROOT),p=required(priority,"Priority",20).toUpperCase(Locale.ROOT);if(!List.of("OPEN","IN_PROGRESS","FULFILLED","ARCHIVED","VOIDED").contains(s)||!List.of("LOW","MEDIUM","HIGH","CRITICAL").contains(p))throw new IllegalArgumentException("Invalid status or priority.");dao.updateRequest(actor,id,s,p,assignee,optional(details,1000,"Details"));}
    private static String required(String v,String field,int max){String s=v==null?"":v.trim();if(s.isEmpty()||s.length()>max)throw new IllegalArgumentException(field+" is required and must be at most "+max+" characters.");return s;}
    private static String optional(String v,int max,String field){String s=v==null?"":v.trim();if(s.length()>max)throw new IllegalArgumentException(field+" must be at most "+max+" characters.");return s.isEmpty()?null:s;}
    private static String optional(String v,int max){return optional(v,max,"Filter");}
    private static String date(String value){String s=optional(value,10,"Date");if(s==null)return null;try{return java.time.LocalDate.parse(s).toString();}catch(java.time.format.DateTimeParseException e){throw new IllegalArgumentException("Dates must use YYYY-MM-DD.");}}
}
