package com.rescuelink.service;

import com.rescuelink.dao.ReliefDao;
import com.rescuelink.model.*;
import java.util.List;

public final class ReliefService {
    private final ReliefDao dao;
    public ReliefService(ReliefDao dao){this.dao=dao;}
    public int createItem(User actor,String name,String category,String unit,int reorder){return dao.createItem(actor,required(name,"Item name",100),required(category,"Category",60),required(unit,"Unit",30),nonnegative(reorder,"Reorder level"));}
    public List<ReliefItem> items(User actor){return dao.items(actor);}
    public int receive(User actor,int item,int qty,Integer incident,String notes){return dao.receive(actor,positiveId(item,"Item"),positive(qty,"Quantity"),optionalId(incident,"Incident"),optional(notes,500));}
    public int distribute(User actor,int item,int qty,Integer household,Integer center,Integer incident,String notes){
        if((household==null)==(center==null))throw new IllegalArgumentException("Choose exactly one household or center.");
        return dao.distribute(actor,positiveId(item,"Item"),positive(qty,"Quantity"),optionalId(household,"Household"),optionalId(center,"Center"),optionalId(incident,"Incident"),optional(notes,500));
    }
    public List<ReliefTransaction> history(User actor){return dao.history(actor);}
    private static int positive(int v,String n){if(v<1||v>1_000_000)throw new IllegalArgumentException(n+" must be between 1 and 1000000.");return v;}
    private static int nonnegative(int v,String n){if(v<0||v>1_000_000)throw new IllegalArgumentException(n+" must be between 0 and 1000000.");return v;}
    private static int positiveId(int v,String n){if(v<1)throw new IllegalArgumentException(n+" ID must be positive.");return v;}
    private static Integer optionalId(Integer v,String n){if(v!=null&&v<1)throw new IllegalArgumentException(n+" ID must be positive.");return v;}
    private static String required(String v,String n,int max){String s=v==null?"":v.trim();if(s.isEmpty()||s.length()>max)throw new IllegalArgumentException(n+" is required and must be at most "+max+" characters.");return s;}
    private static String optional(String v,int max){String s=v==null?"":v.trim();if(s.length()>max)throw new IllegalArgumentException("Notes must be at most "+max+" characters.");return s.isEmpty()?null:s;}
}
