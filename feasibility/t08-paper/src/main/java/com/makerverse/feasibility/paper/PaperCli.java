package com.makerverse.feasibility.paper;

import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.security.MessageDigest;
import java.util.*;

public final class PaperCli {
    private PaperCli() { }
    public static void main(String[] args) throws Exception {
        if(args.length!=2) throw new IllegalArgumentException("Usage: PaperCli <frozen-cases.csv> <output-directory>");
        Path fixture=Path.of(args[0]), output=Path.of(args[1]); Files.createDirectories(output);
        var lines=Files.readAllLines(fixture,StandardCharsets.UTF_8); var generator=new PaperGenerator(); int caseCount=0; var manifest=new StringBuilder("T08 experimental artifact manifest\nreference-status=NOT_PROVIDED\nfixture-sha256=").append(hash(Files.readAllBytes(fixture))).append('\n');
        for(int i=1;i<lines.size();i++){if(lines.get(i).isBlank()||lines.get(i).startsWith("#"))continue; caseCount++; var c=lines.get(i).split(",",-1); if(c.length<6)throw new IllegalArgumentException("Malformed fixture row "+(i+1));
            var id=c[0];var family=PaperFamily.valueOf(c[1]);var in=new PaperInput(id,family,Double.parseDouble(c[2]),Double.parseDouble(c[3]),Double.parseDouble(c[4]));
            if(c[5].equals("INVALID")){try{generator.generate(in);throw new IllegalStateException("Fixture expected invalid but generated: "+id);}catch(IllegalArgumentException expected){manifest.append(id).append(" result=REJECTED expected=").append(c.length>6?c[6]:"invalid input").append('\n');}continue;}
            var r=generator.generate(in);var svg=output.resolve(id+".svg");var pdf=output.resolve(id+".pdf");Files.writeString(svg,r.svg(),StandardCharsets.UTF_8);Files.write(pdf,r.pdf());
            var projectId=UUID.nameUUIDFromBytes(("t08-feasibility:"+id).getBytes(StandardCharsets.UTF_8));
            var sheet=new PaperSheetSpec(297,420,5,5,5,5); // Explicit approved ISO_A3 v1 test selection.
            var plan=new PaperSheetPlanner().plan(r,sheet,projectId,1);
            var bundle=output.resolve(id+"-sheet.zip"); if(plan.svgZip()!=null) Files.write(bundle,plan.svgZip());
            manifest.append(id).append(" family=").append(family).append(" faces=").append(r.faces().size()).append(" folds=").append(r.folds().size()).append(" tabs=").append(r.tabs().size()).append(" connected=").append(r.connected()).append(" faceOverlap=").append(r.hasOverlaps()).append(" tabCollision=").append(r.hasTabCollisions()).append(" sheetProfile=ISO_A3-v1 layout=").append(plan.status()).append(" findings=").append(plan.findings().stream().map(PaperFinding::code).toList()).append(" svg-sha256=").append(hash(Files.readAllBytes(svg))).append(" pdf-sha256=").append(hash(Files.readAllBytes(pdf)));
            if(plan.svgZip()!=null) manifest.append(" sheet-zip-sha256=").append(hash(Files.readAllBytes(bundle)));
            manifest.append('\n');
        }
        Files.writeString(output.resolve("manifest.txt"),manifest,StandardCharsets.UTF_8);
        System.out.println("T08 fixtures="+caseCount+" reference-comparison=BLOCKED (independent expected outputs absent) artifacts="+output.toAbsolutePath());
    }
    static String hash(byte[] bytes)throws Exception{return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes));}
}
