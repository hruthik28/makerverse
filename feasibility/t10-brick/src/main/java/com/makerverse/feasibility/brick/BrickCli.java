package com.makerverse.feasibility.brick;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.security.MessageDigest;
import java.util.*;

public final class BrickCli {
    public static void main(String[]args)throws Exception{
        Path catalogueFile=Path.of(args.length>0?args[0]:"feasibility/fixtures/t10-brick-catalogue.csv"), casesFile=Path.of(args.length>1?args[1]:"feasibility/fixtures/t10-brick-cases.csv"), out=Path.of(args.length>2?args[2]:"feasibility/evidence/T10");Files.createDirectories(out);
        List<BrickPart> catalogue=new ArrayList<>();for(String line:Files.readAllLines(catalogueFile,StandardCharsets.UTF_8)){if(line.isBlank()||line.startsWith("#")||line.startsWith("partId,"))continue;String[]c=line.split(",",-1);catalogue.add(new BrickPart(c[0],Integer.parseInt(c[1]),Integer.parseInt(c[2]),Integer.parseInt(c[3]),Set.of(c[4].split("\\|")),ints(c[5]),c[6]));}
        String catalogueVersion=Files.readAllLines(catalogueFile,StandardCharsets.UTF_8).stream()
                .filter(line->line.startsWith("# catalogueVersion=")).map(line->line.substring("# catalogueVersion=".length())).findFirst()
                .orElseThrow(()->new IllegalArgumentException("synthetic catalogue version pin is required"));
        List<String>manifest=new ArrayList<>();manifest.add("T10 candidate software prototype; independentReference=NOT_PROVIDED; no comparison passed; physical mapping/build=NOT_AUTHORIZED");manifest.add("catalogueVersion="+catalogueVersion);int count=0;
        for(String line:Files.readAllLines(casesFile,StandardCharsets.UTF_8)){if(line.isBlank()||line.startsWith("#")||line.startsWith("caseId,"))continue;String[]c=line.split(",",-1);List<BrickPlacement>placements=new ArrayList<>();for(String encoded:c[1].split("\\|")){String[]p=encoded.split(":",-1);placements.add(new BrickPlacement(p[0],p[1],p[2],Integer.parseInt(p[3]),Integer.parseInt(p[4]),Integer.parseInt(p[5]),Integer.parseInt(p[6]),Integer.parseInt(p[7])));}
            Map<PartColor,InventoryValue>inventory=new HashMap<>();if(!c[2].isBlank())for(String encoded:c[2].split("\\|")){String[]v=encoded.split(":",-1);PartColor k=new PartColor(v[0],v[1]);inventory.put(k,v[2].equals("UNKNOWN")?InventoryValue.unknown():InventoryValue.known(Integer.parseInt(v[2])));}
            BrickResult r=new BrickAnalyzer().analyze(new BrickInput(c[0],catalogue,placements,inventory));boolean ev=Boolean.parseBoolean(c[3]),ec=Boolean.parseBoolean(c[4]),ex=Boolean.parseBoolean(c[5]);if(r.valid()!=ev||r.connected()!=ec||r.hasCollision()!=ex)throw new IllegalStateException("fixture assertion mismatch: "+c[0]);String id=c[0];Path csv=out.resolve(id+".csv"),pdf=out.resolve(id+".pdf");Files.writeString(csv,r.csv(),StandardCharsets.UTF_8);Files.write(pdf,r.pdf());manifest.add(id+" valid="+r.valid()+" connected="+r.connected()+" collision="+r.hasCollision()+" stages="+r.stages().size()+" csv-sha256="+hash(Files.readAllBytes(csv))+" pdf-sha256="+hash(Files.readAllBytes(pdf)));count++;
        }
        manifest.add("catalogue sha256="+hash(Files.readAllBytes(catalogueFile)));manifest.add("cases sha256="+hash(Files.readAllBytes(casesFile)));Files.write(out.resolve("manifest.txt"),manifest,StandardCharsets.UTF_8);System.out.println("T10 cases="+count+" reference-status=NOT_PROVIDED");
    }
    private static Set<Integer>ints(String s){Set<Integer>r=new HashSet<>();for(String v:s.split("\\|"))r.add(Integer.parseInt(v));return r;}
    private static String hash(byte[]b)throws Exception{return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(b));}
}
