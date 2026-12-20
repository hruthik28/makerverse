package com.makerverse.feasibility.book;

import java.nio.file.*;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.*;

public final class BookCli {
    public static void main(String[] args) throws Exception {
        Path fixture = Path.of(args.length>0?args[0]:"feasibility/fixtures/t09-book-cases.csv");
        Path out = Path.of(args.length>1?args[1]:"feasibility/evidence/T09"); Files.createDirectories(out);
        List<String> manifest = new ArrayList<>(); int count=0;
        for(String line:Files.readAllLines(fixture, StandardCharsets.UTF_8)) {
            if(line.isBlank()||line.startsWith("#")||line.startsWith("caseId,")) continue;
            String[] c=line.split(",",-1); BookInput in=new BookInput(c[0],BindingStyle.valueOf(c[1]),Integer.parseInt(c[2]),Integer.parseInt(c[3]),Integer.parseInt(c[4]),Integer.parseInt(c[5]),Integer.parseInt(c[6]),Integer.parseInt(c[7]));
            BookResult r=new BookImposition().generate(in); if(!r.pageMultiplicityValid()) throw new IllegalStateException("page multiplicity failed: "+in.id());
            String base=in.id(); Files.writeString(out.resolve(base+".csv"),r.csv(),StandardCharsets.UTF_8); Files.writeString(out.resolve(base+".svg"),r.svg(),StandardCharsets.UTF_8); Files.write(out.resolve(base+".pdf"),r.pdf());
            Path zip=out.resolve(base+".zip"); Files.write(zip,r.svgZip());
            BookMaterialEstimate m=r.materialEstimate();
            Path materials=out.resolve(base+"-materials.csv");
            Files.writeString(materials,"candidate_basis,body_sheet_count,stock_gsm,stock_thickness_mm,body_mass_g,spine_width_mm,cover_width_mm,cover_height_mm,cover_mass_g,staple_count,candidate_thread_length_mm\n"
                    +m.candidateBasis()+","+m.bodySheetCount()+","+m.stockGsm()+","+m.stockThicknessMm()+","+m.bodyPaperMassGrams()+","+m.spineWidthMm()+","+m.coverWidthMm()+","+m.coverHeightMm()+","+m.coverMassGrams()+","+m.stapleCount()+","+m.candidateThreadLengthMm()+"\n",StandardCharsets.UTF_8);
            Path instructions=out.resolve(base+"-instructions.txt");
            Files.writeString(instructions,String.join("\n",r.instructions())+"\n",StandardCharsets.UTF_8); count++;
            for(String ext:List.of("csv","svg","pdf","zip")) { Path f=out.resolve(base+"."+ext); manifest.add(f.getFileName()+" sha256="+sha256(Files.readAllBytes(f))); }
            for(Path f:List.of(materials,instructions)) manifest.add(f.getFileName()+" sha256="+sha256(Files.readAllBytes(f)));
        }
        manifest.add(0,"T09 candidate software prototype; independentReference=NOT_PROVIDED; no comparison passed; physical binding=NOT_AUTHORIZED");
        manifest.add("fixture sha256="+sha256(Files.readAllBytes(fixture))); Files.write(out.resolve("manifest.txt"),manifest,StandardCharsets.UTF_8); System.out.println("T09 cases="+count+" reference-status=NOT_PROVIDED");
    }
    private static String sha256(byte[] bytes)throws Exception {return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes));}
}
