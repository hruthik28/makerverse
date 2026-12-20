package com.makerverse.feasibility.brick;
import java.util.List;
import java.util.Map;
public record BrickInput(String id,List<BrickPart> catalogue,List<BrickPlacement> placements,Map<PartColor,InventoryValue> inventory) {
    public BrickInput { if(id==null||id.isBlank()||catalogue==null||catalogue.isEmpty()||placements==null||placements.isEmpty()||inventory==null)throw new IllegalArgumentException("invalid build input"); catalogue=List.copyOf(catalogue); placements=List.copyOf(placements); inventory=Map.copyOf(inventory); }
}
