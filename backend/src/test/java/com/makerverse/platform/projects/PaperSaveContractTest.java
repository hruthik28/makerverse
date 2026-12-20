package com.makerverse.platform.projects;

import org.junit.jupiter.api.Test;
import tools.jackson.databind.ObjectMapper;

import java.time.Duration;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PaperSaveContractTest {
    private final ObjectMapper mapper=new ObjectMapper();
    private final PaperProjectPersistence persistence=new PaperProjectPersistence(
            new org.springframework.jdbc.datasource.DriverManagerDataSource("jdbc:postgresql://127.0.0.1:1/unused","unused","unused"),mapper,Duration.ofSeconds(1));

    @Test void acceptsEachApprovedFamilyAndCustomStockSheetShape(){
        for(String params:new String[]{"\"width\":\"1.0\",\"depth\":\"10000.0\",\"height\":\"2.1\"","\"a\":\"1.0\",\"b\":\"1.0\",\"c\":\"1.0\",\"length\":\"2.0\"","\"baseEdge\":\"1.0\",\"height\":\"2.0\"","\"edge\":\"1.00\""}){
            String family=params.contains("width")?"CUBOID":params.contains("\"a\"")?"TRIANGULAR_PRISM":params.contains("baseEdge")?"SQUARE_PYRAMID":"CUBE";
            assertDoesNotThrow(()->persistence.validateSave(request(family,params,"\"stock\":{\"source\":\"CUSTOM\",\"category\":\"CARD\",\"gsm\":\"500\",\"thickness\":{\"value\":\"5.00\",\"unit\":\"mm\"}},\"sheet\":{\"source\":\"CUSTOM\",\"width\":\"1200\",\"height\":\"1\",\"unit\":\"mm\",\"orientation\":\"LANDSCAPE\",\"margins\":{\"unit\":\"mm\",\"top\":\"0\",\"left\":\"100\"}}")));
        }
    }

    @Test void rejectsInvalidBoundsPrecisionTokensTriangleAndUnknownKeys(){
        assertBad("CUBE","\"edge\":\"0.9\"", "");
        assertBad("CUBE","\"edge\":\"1.01\"", "");
        assertBad("CUBE","\"edge\":\"10000000000000000\"", "");
        assertBad("TRIANGULAR_PRISM","\"a\":\"1\",\"b\":\"1\",\"c\":\"2\",\"length\":\"3\"", "");
        assertBad("CUBE","\"edge\":\"1.0\"", "\"stock\":{\"source\":\"CUSTOM\",\"category\":\"PAPER\",\"gsm\":\"19.9\"}");
        assertBad("CUBE","\"edge\":\"1.0\"", "\"stock\":{\"source\":\"CUSTOM\",\"category\":\"PAPER\",\"gsm\":\"500.1\"}");
        assertBad("CUBE","\"edge\":\"1.0\"", "\"stock\":{\"source\":\"CUSTOM\",\"category\":\"PAPER\",\"gsm\":\"20\",\"thickness\":{\"value\":\"0.009\",\"unit\":\"mm\"}}");
        assertBad("CUBE","\"edge\":\"1.0\"", "\"stock\":{\"source\":\"CUSTOM\",\"category\":\"PAPER\",\"gsm\":\"20\",\"thickness\":{\"value\":\"5.01\",\"unit\":\"mm\"}}");
        assertBad("CUBE","\"edge\":\"1.0\"", "\"sheet\":{\"source\":\"CUSTOM\",\"width\":\"1200.1\",\"unit\":\"mm\"}");
        assertBad("CUBE","\"edge\":\"1.0\"", "\"sheet\":{\"source\":\"CUSTOM\",\"unit\":\"mm\",\"margins\":{\"unit\":\"mm\",\"top\":\"100.1\"}}");
        assertBad("CUBE","\"edge\":\"1.0\"", "\"copies\":101");
        assertBad("CUBE","\"edge\":\"1.0\",\"face\":\"unsupported\"", "");
    }

    @Test void calculatesPrintableRectangleAndReportsZeroAreaWithoutInferringNetFit() throws Exception {
        var zeroConfig=mapper.readTree("""
                {"sheet":{"source":"CUSTOM","width":"20.0","height":"30.0","orientation":"PORTRAIT",
                "margins":{"top":"15.0","bottom":"15.0","left":"0","right":"0"}}}
                """);
        var zero=PaperPrintableArea.assess(zeroConfig,mapper.createArrayNode());
        assertTrue(zero.printableAreaCalculated());
        assertFalse(zero.positivePrintableArea());
        assertEquals("ZERO_PRINTABLE_AREA",zero.findings().getFirst().code());
        assertEquals("ERROR",zero.findings().getFirst().severity());
        assertFalse(zero.layoutFitCalculated());
        assertNull(zero.layoutFits());

        var positiveConfig=mapper.readTree("""
                {"sheet":{"source":"CUSTOM","width":"210.0","height":"297.0","orientation":"PORTRAIT",
                "margins":{"top":"10.0","bottom":"10.0","left":"5.0","right":"5.0"}}}
                """);
        var positive=PaperPrintableArea.assess(positiveConfig,mapper.createArrayNode());
        assertTrue(positive.printableAreaCalculated());
        assertTrue(positive.positivePrintableArea());
        assertTrue(positive.findings().isEmpty());
        assertFalse(positive.layoutFitCalculated());
        assertNull(positive.layoutFits());
        var partialMargins=mapper.readTree("""
                {"sheet":{"source":"CUSTOM","width":"210.0","height":"297.0","unit":"mm",
                 "margins":{"unit":"mm","top":"0"}}}
                """);
        assertFalse(PaperPrintableArea.assess(partialMargins,mapper.createArrayNode()).printableAreaCalculated(),
                "an omitted margin edge is not silently defaulted to zero");
    }

    @Test void generatesApprovedNetsAndAssessesFitForEveryFamilyDeterministically() throws Exception {
        String[][] cases={
                {"CUBE","\"edge\":\"25.0\"","6","5","7","3750.0"},
                {"CUBOID","\"width\":\"100.0\",\"depth\":\"60.0\",\"height\":\"30.0\"","6","5","7","21600.0"},
                {"TRIANGULAR_PRISM","\"a\":\"30.0\",\"b\":\"30.0\",\"c\":\"30.0\",\"length\":\"50.0\"","5","4","5","5279.422863405995"},
                {"SQUARE_PYRAMID","\"baseEdge\":\"40.0\",\"height\":\"60.0\"","5","4","4","6659.644256269407"}
        };
        for(String[] testCase:cases){
            var config=layoutConfiguration(testCase[0],testCase[1],"1200.0","1200.0","0","0","0","0","PORTRAIT");
            var metrics=PaperPrintableArea.inspectNet(config);
            assertEquals(Integer.parseInt(testCase[2]),metrics.faceCount());
            assertEquals(Integer.parseInt(testCase[3]),metrics.foldCount());
            assertEquals(Integer.parseInt(testCase[4]),metrics.tabCount());
            assertEquals(8d,metrics.tabWidthMm());
            assertEquals(Double.parseDouble(testCase[5]),metrics.faceAreaMm2(),1e-6);
            assertTrue(metrics.tabAreaMm2()>0d);
            var first=PaperPrintableArea.assess(config,mapper.createArrayNode());
            var second=PaperPrintableArea.assess(mapper.readTree(config.toString()),mapper.createArrayNode());
            assertEquals(first,second,"assessment must reproduce from the saved JSON shape");
            assertTrue(first.layoutFits(),testCase[0]);
            assertTrue(first.findings().isEmpty());
        }
        var rotated=layoutConfiguration("CUBE","\"edge\":\"25.0\"","108.0","75.0","0","0","0","0","PORTRAIT");
        assertTrue(PaperPrintableArea.assess(rotated,mapper.createArrayNode()).layoutFits(),"whole-net 90 degree rotation should fit");
        var exact=layoutConfiguration("CUBE","\"edge\":\"25.0\"","108.0","75.0","0","0","0","0","PORTRAIT");
        assertTrue(PaperPrintableArea.assess(exact,mapper.createArrayNode()).layoutFits(),"exact boundary is inclusive");
        var justOutside=layoutConfiguration("CUBE","\"edge\":\"25.0\"","107.9","75.0","0","0","0","0","PORTRAIT");
        assertEquals("LAYOUT_DOES_NOT_FIT",PaperPrintableArea.assess(justOutside,mapper.createArrayNode()).findings().getFirst().code());
        var justInside=layoutConfiguration("CUBE","\"edge\":\"25.0\"","108.1","75.0","0","0","0","0","PORTRAIT");
        assertTrue(PaperPrintableArea.assess(justInside,mapper.createArrayNode()).layoutFits());
        var irrational=layoutConfiguration("SQUARE_PYRAMID","\"baseEdge\":\"40.0\",\"height\":\"60.0\"","1200.0","1200.0","0","0","0","0","PORTRAIT");
        var irrationalNet=PaperPrintableArea.net(irrational);PaperPrintableArea.validateNet(irrationalNet);
        var irrationalBounds=PaperPrintableArea.bounds(irrationalNet);
        assertTrue(PaperPrintableArea.fits(irrationalNet,irrationalBounds.width(),irrationalBounds.height()),"irrational derived dimensions fit on their exact computed boundary");
        assertFalse(PaperPrintableArea.fits(irrationalNet,Math.nextDown(irrationalBounds.width()),irrationalBounds.height()),"one representable step below an irrational boundary must not fit");
        assertTrue(PaperPrintableArea.fits(irrationalNet,Math.nextUp(irrationalBounds.width()),irrationalBounds.height()),"one representable step above an irrational boundary must fit");
        var landscape=mapper.readTree("""
                {"studio":"PAPER","modelFamily":"CUBE","dimensions":{"unit":"mm","parameters":{"edge":"25.0"}},
                 "sheet":{"source":"PROFILE","profile":{"code":"ISO_A4","version":1},"orientation":"LANDSCAPE",
                 "margins":{"unit":"mm","top":"0","right":"0","bottom":"0","left":"0"}}}
                """);
        var snapshots=mapper.readTree("""
                [{"kind":"SHEET","code":"ISO_A4","version":1,"values":{"width":"210","height":"297","unit":"mm","orientations":["LANDSCAPE","PORTRAIT"]}}]
                """);
        assertTrue(PaperPrintableArea.assess(landscape,snapshots).layoutFits());
        var marginLimited=layoutConfiguration("CUBE","\"edge\":\"25.0\"","100.0","120.0","0","35.0","0","35.0","PORTRAIT");
        assertEquals("LAYOUT_DOES_NOT_FIT",PaperPrintableArea.assess(marginLimited,mapper.createArrayNode()).findings().getFirst().code());
        var invalidNet=new PaperPrintableArea.Net(
                java.util.List.of(
                        new PaperPrintableArea.Face("f1",java.util.List.of(new PaperPrintableArea.Point(0,0),new PaperPrintableArea.Point(10,0),new PaperPrintableArea.Point(10,10),new PaperPrintableArea.Point(0,10))),
                        new PaperPrintableArea.Face("f2",java.util.List.of(new PaperPrintableArea.Point(20,0),new PaperPrintableArea.Point(30,0),new PaperPrintableArea.Point(30,10),new PaperPrintableArea.Point(20,10)))),
                java.util.List.of(new PaperPrintableArea.Fold(0,1,1,3)),
                java.util.List.of(new PaperPrintableArea.TabRef(0,0),new PaperPrintableArea.TabRef(0,0)));
        assertThrows(IllegalArgumentException.class,()->PaperPrintableArea.validateNet(invalidNet),"duplicate overlapping generated tabs must invalidate the net");
    }

    @Test void validNonfittingGeometryRemainsSaveableAndReturnsBlockingFinding() throws Exception {
        var config=layoutConfiguration("CUBE","\"edge\":\"25.0\"","20.0","20.0","0","0","0","0","PORTRAIT");
        var assessment=PaperPrintableArea.assess(config,mapper.createArrayNode());
        assertTrue(assessment.layoutFitCalculated());
        assertEquals(false,assessment.layoutFits());
        assertEquals("LAYOUT_DOES_NOT_FIT",assessment.findings().getFirst().code());
        assertDoesNotThrow(()->persistence.validateSave(request("CUBE","\"edge\":\"25.0\"",
                "\"sheet\":{"+"\"source\":\"CUSTOM\",\"width\":\"20.0\",\"height\":\"20.0\",\"unit\":\"mm\",\"orientation\":\"PORTRAIT\"}")));
    }

    @Test void demonstrationConfigurationsAreSaveableAndFitTheirSelectedSheet() {
        String stockAndSheet = """
                "stock":{"source":"CUSTOM","category":"CARD","gsm":"180","thickness":{"value":"0.25","unit":"mm"}},
                "sheet":{"source":"CUSTOM","width":"297","height":"420","unit":"mm","orientation":"PORTRAIT",
                "margins":{"unit":"mm","top":"10","right":"10","bottom":"10","left":"10"}}
                """;
        String[][] demos = {
                {"Cube", "CUBE", "\"edge\":\"25.0\""},
                {"Rectangular box", "CUBOID", "\"width\":\"80.0\",\"depth\":\"50.0\",\"height\":\"40.0\""},
                {"Triangular tent", "TRIANGULAR_PRISM", "\"a\":\"30.0\",\"b\":\"40.0\",\"c\":\"50.0\",\"length\":\"70.0\""},
                {"Square pyramid", "SQUARE_PYRAMID", "\"baseEdge\":\"40.0\",\"height\":\"60.0\""}
        };
        for (String[] demo : demos) {
            var save = request(demo[1], demo[2], stockAndSheet);
            persistence.validateSave(save);
            var assessment = PaperPrintableArea.assess(save.path("configuration"), mapper.createArrayNode());
            assertTrue(assessment.layoutFits(), demo[0]);
            assertTrue(assessment.findings().isEmpty(), demo[0]);
        }
    }

    @Test void saveProjectionUsesTheSameGeometryAsExportForEveryFamily() throws Exception {
        String[][] cases = {
                {"CUBE", "\"edge\":\"25.0\""},
                {"CUBOID", "\"width\":\"100.0\",\"depth\":\"60.0\",\"height\":\"30.0\""},
                {"TRIANGULAR_PRISM", "\"a\":\"30.0\",\"b\":\"40.0\",\"c\":\"50.0\",\"length\":\"70.0\""},
                {"SQUARE_PYRAMID", "\"baseEdge\":\"40.0\",\"height\":\"60.0\""}
        };
        for (String[] sample : cases) {
            var config = layoutConfiguration(sample[0], sample[1], "1200", "1200", "0", "0", "0", "0", "PORTRAIT");
            var net = PaperPrintableArea.net(config);
            PaperPrintableArea.validateNet(net);
            var metrics = PaperPrintableArea.inspectNet(config);
            var model = switch (sample[0]) {
                case "CUBE" -> new com.makerverse.paper.PaperSolidGenerator.Cube(new java.math.BigDecimal("25.0"));
                case "CUBOID" -> new com.makerverse.paper.PaperSolidGenerator.Cuboid(new java.math.BigDecimal("100"), new java.math.BigDecimal("60"), new java.math.BigDecimal("30"));
                case "TRIANGULAR_PRISM" -> new com.makerverse.paper.PaperSolidGenerator.TriangularPrism(new java.math.BigDecimal("30"), new java.math.BigDecimal("40"), new java.math.BigDecimal("50"), new java.math.BigDecimal("70"));
                default -> new com.makerverse.paper.PaperSolidGenerator.SquarePyramid(new java.math.BigDecimal("40"), new java.math.BigDecimal("60"));
            };
            var authoritative = com.makerverse.paper.PaperNetGenerator.generate(model);
            assertEquals(authoritative.faces().stream().map(f -> f.id()).toList(), net.faces().stream().map(f -> f.name()).toList());
            assertEquals(authoritative.tabs().size(), metrics.tabCount());
            assertEquals(authoritative.cutBounds().maxX() - authoritative.cutBounds().minX(), PaperPrintableArea.bounds(net).width(), 1e-8);
            assertEquals(authoritative.cutBounds().maxY() - authoritative.cutBounds().minY(), PaperPrintableArea.bounds(net).height(), 1e-8);
            assertTrue(PaperPrintableArea.assess(config, mapper.createArrayNode()).layoutFits());
        }
    }

    private tools.jackson.databind.JsonNode layoutConfiguration(String family,String params,String width,String height,
                                                                  String top,String right,String bottom,String left,String orientation)throws Exception{
        return mapper.readTree("""
                {"studio":"PAPER","modelFamily":"%s","dimensions":{"unit":"mm","parameters":{%s}},
                 "sheet":{"source":"CUSTOM","width":"%s","height":"%s","unit":"mm","orientation":"%s",
                 "margins":{"unit":"mm","top":"%s","right":"%s","bottom":"%s","left":"%s"}}}
                """.formatted(family,params,width,height,orientation,top,right,bottom,left));
    }

    private void assertBad(String family,String params,String optional){assertThrows(IllegalArgumentException.class,()->persistence.validateSave(request(family,params,optional)));}
    private tools.jackson.databind.JsonNode request(String family,String params,String optional){
        String suffix=optional.isBlank()?"":","+optional;
        String json="{\"requestId\":\""+UUID.randomUUID()+"\",\"expectedVersion\":1,\"studioSchemaVersion\":1,\"derivationVersion\":\"PAPER-GEOMETRY-NET-1\",\"configuration\":{\"studio\":\"PAPER\",\"modelFamily\":\""+family+"\",\"dimensions\":{\"unit\":\"mm\",\"parameters\":{"+params+"}}"+suffix+"}}";
        try{return mapper.readTree(json);}catch(Exception e){throw new IllegalStateException(e);}
    }
}
