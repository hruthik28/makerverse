package com.makerverse.feasibility.brick;
public record InventoryValue(boolean known,int quantity) {
    public InventoryValue { if(known&&quantity<0)throw new IllegalArgumentException("known inventory cannot be negative"); if(!known&&quantity!=-1)throw new IllegalArgumentException("unknown inventory sentinel must be -1"); }
    public static InventoryValue known(int quantity){return new InventoryValue(true,quantity);}
    public static InventoryValue unknown(){return new InventoryValue(false,-1);}
}
