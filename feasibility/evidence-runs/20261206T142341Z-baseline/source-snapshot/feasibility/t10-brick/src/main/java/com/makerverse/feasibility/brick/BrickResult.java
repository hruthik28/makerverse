package com.makerverse.feasibility.brick;
import java.util.List;
import java.util.Map;
import java.util.Collections;
import java.util.TreeMap;
public record BrickResult(boolean valid,boolean connected,boolean hasCollision,Map<PartColor,Integer> bom,Map<PartColor,InventoryResult> inventory,List<BrickStage> stages,String csv,byte[] pdf) {
    public BrickResult { bom=Collections.unmodifiableMap(new TreeMap<>(bom)); inventory=Collections.unmodifiableMap(new TreeMap<>(inventory)); stages=List.copyOf(stages); pdf=pdf.clone(); }
    @Override public byte[] pdf(){return pdf.clone();}
}
