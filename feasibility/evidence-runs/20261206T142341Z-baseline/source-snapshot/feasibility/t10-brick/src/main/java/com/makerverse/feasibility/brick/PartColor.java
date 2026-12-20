package com.makerverse.feasibility.brick;
public record PartColor(String partId,String color) implements Comparable<PartColor> {
    @Override public int compareTo(PartColor o){int c=partId.compareTo(o.partId);return c!=0?c:color.compareTo(o.color);}
}
