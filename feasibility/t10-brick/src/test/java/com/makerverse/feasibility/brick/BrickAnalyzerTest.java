package com.makerverse.feasibility.brick;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import java.util.*;

class BrickAnalyzerTest {
    private final BrickAnalyzer analyzer = new BrickAnalyzer();
    private List<BrickPart> catalogue() { return List.of(new BrickPart("unit",1,1,1,Set.of("red","blue"),Set.of(0,90,180,270),"stud"), new BrickPart("plate2",2,1,1,Set.of("red"),Set.of(0,90),"stud")); }
    private BrickInput valid() { return new BrickInput("valid",catalogue(),List.of(new BrickPlacement("a","unit","red",0,0,0,0,1),new BrickPlacement("b","unit","red",1,0,0,90,2)),Map.of(new PartColor("unit","red"),InventoryValue.known(0))); }

    @Test void connectedPlacedPartsResolveRotationAndProduceOrderedStagesAndBom() {
        var r=analyzer.analyze(valid());
        assertTrue(r.connected()); assertFalse(r.hasCollision()); assertEquals(2,r.bom().get(new PartColor("unit","red")));
        assertEquals(List.of(1,2),r.stages().stream().map(BrickStage::number).toList());
        assertEquals(InventoryState.SHORTAGE,r.inventory().get(new PartColor("unit","red")).state());
        assertTrue(r.csv().contains("rotation")); assertTrue(r.csv().contains(",90,2,")); assertTrue(new String(r.pdf(),java.nio.charset.StandardCharsets.US_ASCII).startsWith("%PDF-1.4"));
    }
    @Test void missingInventoryIsUnknownAndNotZero() {
        var r=analyzer.analyze(new BrickInput("unknown-stock",catalogue(),List.of(new BrickPlacement("a","unit","blue",0,0,0,0,1)),Map.of()));
        assertEquals(InventoryState.UNKNOWN,r.inventory().get(new PartColor("unit","blue")).state());
    }
    @Test void explicitZeroInventoryIsKnownShortage() {
        var r=analyzer.analyze(valid()); assertEquals(0,r.inventory().get(new PartColor("unit","red")).available());
        assertEquals(InventoryState.SHORTAGE,r.inventory().get(new PartColor("unit","red")).state());
    }
    @Test void detectsOverlapAndDisconnectedLayout() {
        var overlap=analyzer.analyze(new BrickInput("overlap",catalogue(),List.of(new BrickPlacement("a","unit","red",0,0,0,0,1),new BrickPlacement("b","unit","red",0,0,0,0,1)),Map.of()));
        assertTrue(overlap.hasCollision()); assertFalse(overlap.valid());
        var disconnected=analyzer.analyze(new BrickInput("gap",catalogue(),List.of(new BrickPlacement("a","unit","red",0,0,0,0,1),new BrickPlacement("b","unit","red",4,0,0,0,2)),Map.of()));
        assertFalse(disconnected.connected()); assertFalse(disconnected.valid());
    }
    @Test void touchingPartsWithDifferentConnectionClassesRemainDisconnected() {
        var parts = List.of(
                new BrickPart("stud-part",1,1,1,Set.of("red"),Set.of(0),"stud"),
                new BrickPart("smooth-part",1,1,1,Set.of("red"),Set.of(0),"smooth"));
        var result = analyzer.analyze(new BrickInput("incompatible-touch", parts, List.of(
                new BrickPlacement("a","stud-part","red",0,0,0,0,1),
                new BrickPlacement("b","smooth-part","red",1,0,0,0,1)), Map.of()));
        assertFalse(result.connected());
        assertFalse(result.hasCollision());
        assertFalse(result.valid());
    }
    @Test void rejectsUnknownPartUnsupportedRotationAndDuplicatePlacementIdentity() {
        assertThrows(IllegalArgumentException.class,()->analyzer.analyze(new BrickInput("unknown",catalogue(),List.of(new BrickPlacement("a","ghost","red",0,0,0,0,1)),Map.of())));
        assertThrows(IllegalArgumentException.class,()->analyzer.analyze(new BrickInput("rotation",catalogue(),List.of(new BrickPlacement("a","unit","red",0,0,0,45,1)),Map.of())));
        assertThrows(IllegalArgumentException.class,()->analyzer.analyze(new BrickInput("duplicate",catalogue(),List.of(new BrickPlacement("a","unit","red",0,0,0,0,1),new BrickPlacement("a","unit","red",1,0,0,0,2)),Map.of())));
    }
    @Test void repeatedAnalysisHasIdenticalArtifacts() {
        var a=analyzer.analyze(valid()); var b=analyzer.analyze(valid());
        assertEquals(a.csv(),b.csv()); assertArrayEquals(a.pdf(),b.pdf());
    }

    @Test void pdfUsesRotatedCatalogueFootprintsAndSeparateStagePages() {
        var unrotated=analyzer.analyze(new BrickInput("plate",catalogue(),List.of(new BrickPlacement("p","plate2","red",0,0,0,0,1)),Map.of()));
        var rotated=analyzer.analyze(new BrickInput("plate-rotated",catalogue(),List.of(new BrickPlacement("p","plate2","red",0,0,0,90,1)),Map.of()));
        String first=new String(unrotated.pdf(),java.nio.charset.StandardCharsets.US_ASCII);
        String second=new String(rotated.pdf(),java.nio.charset.StandardCharsets.US_ASCII);
        assertTrue(first.contains("500.000 250.000 re S"));
        assertTrue(second.contains("350.000 700.000 re S"));
        String multi=new String(analyzer.analyze(valid()).pdf(),java.nio.charset.StandardCharsets.US_ASCII);
        assertTrue(multi.contains("/Count 2"));
        assertEquals(2,multi.split("/Type /Page ",-1).length-1);
        assertTrue(analyzer.analyze(valid()).csv().lines().allMatch(line->line.split(",",-1).length==18));
    }

    @Test void csvEscapesDelimitedCatalogueValues() {
        var part=new BrickPart("unit",1,1,1,Set.of("red,blue"),Set.of(0),"stud");
        var result=analyzer.analyze(new BrickInput("csv",List.of(part),List.of(new BrickPlacement("p","unit","red,blue",0,0,0,0,1)),Map.of()));
        assertTrue(result.csv().contains("\"red,blue\""));
        assertEquals(18,csvFieldCount(result.csv().lines().skip(1).findFirst().orElseThrow()));
    }
    private static int csvFieldCount(String row){int fields=1;boolean quoted=false;for(int i=0;i<row.length();i++){char c=row.charAt(i);if(c=='"'){if(quoted&&i+1<row.length()&&row.charAt(i+1)=='"')i++;else quoted=!quoted;}else if(c==','&&!quoted)fields++;}return fields;}
}
