package com.rescuelink.model;

public record ReliefItem(int itemId,String itemName,String category,int currentQuantity,String unit,int reorderLevel) {
    public boolean lowStock(){return currentQuantity<=reorderLevel;}
}
