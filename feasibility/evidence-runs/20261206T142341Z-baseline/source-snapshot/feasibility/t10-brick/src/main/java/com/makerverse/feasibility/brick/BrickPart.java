package com.makerverse.feasibility.brick;
import java.util.Set;
public record BrickPart(String id,int sizeX,int sizeY,int sizeZ,Set<String> colors,Set<Integer> rotations,String connectionClass) {
    public BrickPart { if(id==null||!id.matches("[A-Za-z0-9_-]+")||sizeX<=0||sizeY<=0||sizeZ<=0||colors==null||colors.isEmpty()||rotations==null||rotations.isEmpty()||rotations.stream().anyMatch(r->r!=0&&r!=90&&r!=180&&r!=270)||connectionClass==null||!connectionClass.matches("[A-Za-z0-9_-]+")) throw new IllegalArgumentException("invalid catalogue part"); colors=Set.copyOf(colors); rotations=Set.copyOf(rotations); }
}
