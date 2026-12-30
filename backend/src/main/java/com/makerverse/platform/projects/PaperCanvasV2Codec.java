package com.makerverse.platform.projects;

import com.makerverse.paper.PaperCanvasDraft;
import com.makerverse.paper.PaperCanvasPreviewExport;
import com.makerverse.paper.PaperSolidGenerator;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.node.ObjectNode;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** Version 2 canvas serialization. Does not register a runtime route. */
public final class PaperCanvasV2Codec {
    public static final String DERIVATION = "PAPER-CANVAS-2";
    private static final ObjectMapper JSON = new ObjectMapper();
    private PaperCanvasV2Codec() { }

    public static PaperCanonicalizer.Result encode(PaperCanvasDraft.Draft draft) {
        if (!PaperCanvasDraft.assess(draft).fits()) throw new IllegalArgumentException("Invalid canvas layout");
        ObjectNode config=JSON.createObjectNode(); config.put("studio", "PAPER");
        var s=draft.sheet(); var sheet=config.putObject("sheet");
        sheet.put("widthUm",s.width()); sheet.put("heightUm",s.height()); sheet.put("topUm",s.top());
        sheet.put("rightUm",s.right()); sheet.put("bottomUm",s.bottom()); sheet.put("leftUm",s.left());
        var objects=config.putArray("objects");
        for (var item : draft.items()) {
            var node=objects.addObject(); node.put("id",item.id().toString());
            var model=item.model(); String family; Map<String, BigDecimal> dimensions;
            if (model instanceof PaperSolidGenerator.Cube m) { family="CUBE"; dimensions=Map.of("edge",m.edge()); }
            else if (model instanceof PaperSolidGenerator.Cuboid m) { family="CUBOID"; dimensions=Map.of("width",m.width(),"depth",m.depth(),"height",m.height()); }
            else if (model instanceof PaperSolidGenerator.TriangularPrism m) { family="TRIANGULAR_PRISM"; dimensions=Map.of("a",m.a(),"b",m.b(),"c",m.c(),"length",m.length()); }
            else if (model instanceof PaperSolidGenerator.SquarePyramid m) { family="SQUARE_PYRAMID"; dimensions=Map.of("baseEdge",m.baseEdge(),"height",m.height()); }
            else throw new IllegalArgumentException("Unsupported model");
            node.put("modelFamily",family); var dim=node.putObject("dimensions"); dim.put("unit","mm");
            var parameters=dim.putObject("parameters"); dimensions.forEach((key,value)->parameters.put(key,value.toPlainString()));
            node.put("centerXUm",item.centerX()); node.put("centerYUm",item.centerY()); node.put("quarterTurns",item.quarterTurns());
            node.put("foldStage",item.foldStage()); node.put("foldDirection",item.foldDirection().name());
        }
        config.remove("studio");
        var envelope=JSON.createObjectNode(); envelope.putNull("catalogueVersion"); envelope.set("configuration",config);
        envelope.put("derivationVersion",DERIVATION); envelope.putArray("profileSnapshots"); envelope.put("studio","PAPER");
        envelope.put("studioSchemaVersion",2); envelope.putNull("template");
        return PaperCanonicalizer.canonicalize(envelope);
    }

    /** Decode only the exact canonical V2 representation. V1 remains on its existing reader. */
    public static PaperCanvasDraft.Draft decode(byte[] snapshot) {
        JsonNode envelope=PaperCanonicalizer.decodeRawJson(snapshot);
        fields(envelope,Set.of("catalogueVersion","configuration","derivationVersion","profileSnapshots","studio","studioSchemaVersion","template"));
        if (integer(envelope,"studioSchemaVersion")!=2 || !DERIVATION.equals(text(envelope,"derivationVersion"))
                || !"PAPER".equals(text(envelope,"studio")) || !envelope.path("catalogueVersion").isNull()
                || !envelope.path("template").isNull() || !envelope.path("profileSnapshots").isArray()
                || envelope.path("profileSnapshots").size()!=0) throw invalid();
        var config=envelope.path("configuration"); fields(config,Set.of("sheet","objects"));
        var s=config.path("sheet"); fields(s,Set.of("widthUm","heightUm","topUm","rightUm","bottomUm","leftUm"));
        var sheet=new PaperCanvasDraft.Sheet(integer(s,"widthUm"),integer(s,"heightUm"),integer(s,"topUm"),
                integer(s,"rightUm"),integer(s,"bottomUm"),integer(s,"leftUm"));
        var objects=config.path("objects"); if (!objects.isArray() || objects.size()<1 || objects.size()>100) throw invalid();
        var items=new ArrayList<PaperCanvasDraft.Item>();
        for (var node : objects) {
            fields(node,Set.of("id","modelFamily","dimensions","centerXUm","centerYUm","quarterTurns","foldStage","foldDirection"));
            String rawId=text(node,"id"); UUID id;
            try { id=UUID.fromString(rawId); } catch (IllegalArgumentException e) { throw invalid(); }
            if (!id.toString().equals(rawId)) throw invalid();
            var dim=node.path("dimensions"); fields(dim,Set.of("unit","parameters"));
            if (!"mm".equals(text(dim,"unit"))) throw invalid();
            var p=dim.path("parameters"); String family=text(node,"modelFamily");
            PaperSolidGenerator.Model model=switch (family) {
                case "CUBE" -> { fields(p,Set.of("edge")); yield new PaperSolidGenerator.Cube(decimal(p,"edge")); }
                case "CUBOID" -> { fields(p,Set.of("width","depth","height")); yield new PaperSolidGenerator.Cuboid(decimal(p,"width"),decimal(p,"depth"),decimal(p,"height")); }
                case "TRIANGULAR_PRISM" -> { fields(p,Set.of("a","b","c","length")); yield new PaperSolidGenerator.TriangularPrism(decimal(p,"a"),decimal(p,"b"),decimal(p,"c"),decimal(p,"length")); }
                case "SQUARE_PYRAMID" -> { fields(p,Set.of("baseEdge","height")); yield new PaperSolidGenerator.SquarePyramid(decimal(p,"baseEdge"),decimal(p,"height")); }
                default -> throw invalid();
            };
            PaperCanvasDraft.FoldDirection direction;
            try { direction=PaperCanvasDraft.FoldDirection.valueOf(text(node,"foldDirection")); }
            catch (IllegalArgumentException e) { throw invalid(); }
            items.add(new PaperCanvasDraft.Item(id,model,integer(node,"centerXUm"),integer(node,"centerYUm"),
                    integer(node,"quarterTurns"),integer(node,"foldStage"),direction));
        }
        var draft=new PaperCanvasDraft.Draft(sheet,items);
        byte[] canonical=encode(draft).canonicalJson().getBytes(StandardCharsets.UTF_8);
        if (!Arrays.equals(snapshot,canonical)) throw new IllegalArgumentException("Noncanonical canvas snapshot");
        return draft;
    }
    /** Verify a persisted snapshot against its separately stored configuration fingerprint. */
    public static PaperCanvasDraft.Draft readRevision(byte[] snapshot, byte[] fingerprint) {
        var draft=decode(snapshot);
        if (fingerprint==null || !Arrays.equals(encode(draft).sha256(),fingerprint))
            throw new IllegalArgumentException("Paper canvas revision fingerprint mismatch");
        return draft;
    }
    /** Internal export from the verified revision content supplied by a persistence caller. */
    public static byte[] pdf(byte[] snapshot, byte[] fingerprint) {
        return PaperCanvasPreviewExport.pdf(readRevision(snapshot,fingerprint));
    }
    public static String svg(byte[] snapshot, byte[] fingerprint) {
        return PaperCanvasPreviewExport.svg(readRevision(snapshot,fingerprint));
    }
    private static void fields(JsonNode node, Set<String> expected) {
        if (!node.isObject()) throw invalid();
        var names=new HashSet<String>(); node.propertyNames().forEach(names::add);
        if (!names.equals(expected)) throw invalid();
    }
    private static String text(JsonNode node,String key) {
        var v=node.path(key); if (!v.isTextual()) throw invalid(); return v.asText();
    }
    private static int integer(JsonNode node,String key) {
        var v=node.path(key); if (!v.isIntegralNumber() || v.bigIntegerValue().bitLength()>31) throw invalid(); return v.intValue();
    }
    private static BigDecimal decimal(JsonNode node,String key) {
        String value=text(node,key); if (!value.matches("[0-9]{1,5}(\\.[0-9]{1,8})?")) throw invalid();
        return new BigDecimal(value);
    }
    private static IllegalArgumentException invalid() { return new IllegalArgumentException("Unsupported or malformed Paper canvas revision"); }
}
