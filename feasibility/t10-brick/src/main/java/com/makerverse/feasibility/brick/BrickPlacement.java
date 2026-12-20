package com.makerverse.feasibility.brick;
public record BrickPlacement(String id,String partId,String color,int x,int y,int z,int rotation,int stage) {
    public BrickPlacement { if(id==null||id.isBlank()||partId==null||partId.isBlank()||color==null||color.isBlank()||x<0||y<0||z<0||stage<1) throw new IllegalArgumentException("invalid placement"); }
}
