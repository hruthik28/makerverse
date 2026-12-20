package com.makerverse.feasibility.paper;

import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.UUID;
import java.util.zip.ZipInputStream;

import static org.junit.jupiter.api.Assertions.*;

class PaperSheetPlannerTest {
    private final PaperGenerator generator = new PaperGenerator();
    private final PaperSheetPlanner planner = new PaperSheetPlanner();

    @Test void exactBoundaryAndAdjacentSheetSizesAreClassifiedWithoutFitEpsilon() {
        PaperResult net = generator.generate(new PaperInput("boundary", PaperFamily.CUBE, 10, 10, 10));
        PaperSheetPlan roomy = planner.plan(net, new PaperSheetSpec(200, 200, 0, 0, 0, 0),
                UUID.fromString("7f8546c9-5a51-4eec-9d43-55ccad957458"), 1);
        var bounds = roomy.contentBounds();
        var exact = new PaperSheetSpec(bounds.widthMm(), bounds.heightMm(), 0, 0, 0, 0);
        assertEquals("READY", planner.plan(net, exact, UUID.fromString("7f8546c9-5a51-4eec-9d43-55ccad957458"), 1).status());
        assertEquals("READY", planner.plan(net, new PaperSheetSpec(bounds.widthMm()+0.1, bounds.heightMm()+0.1, 0,0,0,0),
                UUID.fromString("7f8546c9-5a51-4eec-9d43-55ccad957458"), 1).status());
        assertEquals("BLOCKED", planner.plan(net, new PaperSheetSpec(bounds.widthMm()-0.1, bounds.heightMm(), 0,0,0,0),
                UUID.fromString("7f8546c9-5a51-4eec-9d43-55ccad957458"), 1).status());
    }

    @Test void zeroPrintableAreaAndValidNonfitProduceStableBlockingFindings() {
        PaperResult net = generator.generate(new PaperInput("nonfit", PaperFamily.CUBE, 10, 10, 10));
        var id = UUID.fromString("7f8546c9-5a51-4eec-9d43-55ccad957458");
        assertEquals("ZERO_PRINTABLE_AREA", planner.plan(net, new PaperSheetSpec(20,20,10,0,10,0), id, 1).findings().get(0).code());
        assertEquals("LAYOUT_DOES_NOT_FIT", planner.plan(net, new PaperSheetSpec(10,10,0,0,0,0), id, 1).findings().get(0).code());
    }

    @Test void paperSvgZipPdfAndInstructionTargetsAreDeterministicAndVersioned() throws Exception {
        PaperResult net = generator.generate(new PaperInput("bundle", PaperFamily.TRIANGULAR_PRISM, 40,45,60,80));
        UUID id = UUID.fromString("7f8546c9-5a51-4eec-9d43-55ccad957458");
        var sheet = new PaperSheetSpec(297,420,5,5,5,5);
        PaperSheetPlan first = planner.plan(net,sheet,id,3), repeated = planner.plan(net,sheet,id,3);
        assertEquals("READY", first.status());
        assertEquals(first.instructions(), repeated.instructions());
        assertTrue(first.instructions().stream().allMatch(i -> i.targetIds().stream().allMatch(
                target -> net.faces().stream().anyMatch(face -> face.id().equals(target)))));
        assertTrue(first.svg().contains("width=\"297mm\" height=\"420mm\" viewBox=\"0 0 297 420\""));
        assertArrayEquals(first.pdf(), repeated.pdf());
        assertArrayEquals(first.svgZip(), repeated.svgZip());
        assertEquals("makerverse-paper-7f8546c9-5a51-4eec-9d43-55ccad957458-r3.zip", first.archiveName());
        assertTrue(new String(first.pdf(),StandardCharsets.US_ASCII).contains("/MediaBox [0 0 841.8898 1190.5512]"));
        var entries = new HashMap<String,String>();
        try(var zip = new ZipInputStream(new ByteArrayInputStream(first.svgZip()))) {
            for(var entry=zip.getNextEntry();entry!=null;entry=zip.getNextEntry())
                entries.put(entry.getName(),new String(zip.readAllBytes(),StandardCharsets.UTF_8));
        }
        assertEquals(2,entries.size());
        assertTrue(entries.containsKey("manifest.json"));
        assertTrue(entries.containsKey("makerverse-paper-7f8546c9-5a51-4eec-9d43-55ccad957458-r3-sheet-001.svg"));
        assertTrue(entries.get("manifest.json").contains("\"formatVersion\":1"));
        assertTrue(entries.get("manifest.json").contains("\"revisionVersion\":3"));
        assertTrue(entries.get("manifest.json").contains("\"filename\":\"makerverse-paper-7f8546c9-5a51-4eec-9d43-55ccad957458-r3-sheet-001.svg\""));
    }

    @Test void overlappingTabsBlockExportRatherThanReturningAValidPlan() {
        PaperResult generated = generator.generate(new PaperInput("tabs", PaperFamily.CUBE,10,10,10));
        PaperResult withOverlap = new PaperResult(generated.input(),generated.faces(),generated.folds(),generated.tabs(),
                generated.connected(),generated.hasOverlaps(),true,generated.svg(),generated.pdf(),generated.limitations());
        var plan=planner.plan(withOverlap,new PaperSheetSpec(297,420,0,0,0,0),
                UUID.fromString("7f8546c9-5a51-4eec-9d43-55ccad957458"),1);
        assertEquals("BLOCKED",plan.status());
        assertEquals("TAB_OVERLAP",plan.findings().get(0).code());
        assertNull(plan.svg());
        assertNull(plan.pdf());
        assertNull(plan.svgZip());
    }
}
