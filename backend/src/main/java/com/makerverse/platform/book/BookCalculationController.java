package com.makerverse.platform.book;

import com.makerverse.book.BookBinding;
import com.makerverse.book.BookConfiguration;
import com.makerverse.book.BookDerivedDesign;
import com.makerverse.book.BookDesignDeriver;
import com.makerverse.book.BookSheetFit;
import com.makerverse.book.BookSheetFitAssessor;
import com.makerverse.book.BookSheetMargins;
import com.makerverse.book.BookValidationException;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Profile;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;

/** Opt-in authenticated calculation boundary; this controller has no persistence dependencies. */
@RestController
@Profile("makerverse-disposable-e2e | acceptance")
@ConditionalOnProperty(name = "makerverse.book.calculation.enabled", havingValue = "true")
public final class BookCalculationController {
    public record Margins(String topMm, String rightMm, String bottomMm, String leftMm) { }
    public record CalculationRequest(String bindingType, Integer printedPageCount, Integer signatureCapacity,
                                     String trimWidthMm, String trimHeightMm,
                                     String sheetWidthMm, String sheetHeightMm, Margins margins,
                                     String stockThicknessMm, @com.fasterxml.jackson.annotation.JsonInclude(com.fasterxml.jackson.annotation.JsonInclude.Include.NON_NULL) java.util.List<Integer> pageOrder) {
        public CalculationRequest(String bindingType, Integer printedPageCount, Integer signatureCapacity,
                                  String trimWidthMm, String trimHeightMm, String sheetWidthMm,
                                  String sheetHeightMm, Margins margins, String stockThicknessMm) {
            this(bindingType, printedPageCount, signatureCapacity, trimWidthMm, trimHeightMm,
                    sheetWidthMm, sheetHeightMm, margins, stockThicknessMm, null);
        }
        public CalculationRequest(String bindingType, Integer printedPageCount, Integer signatureCapacity,
                                  String trimWidthMm, String trimHeightMm, String sheetWidthMm,
                                  String sheetHeightMm, Margins margins) {
            this(bindingType, printedPageCount, signatureCapacity, trimWidthMm, trimHeightMm,
                    sheetWidthMm, sheetHeightMm, margins, "0.10");
        }
    }
    public record CalculationResponse(BookDerivedDesign design, BookSheetFit sheetFit) { }

    private final BookDesignDeriver deriver = new BookDesignDeriver();
    private final BookSheetFitAssessor fitAssessor = new BookSheetFitAssessor();

    @PostMapping("/api/v1/book/calculations")
    public ResponseEntity<CalculationResponse> calculate(@RequestBody CalculationRequest request) {
        if (request == null) throw invalid("CONFIGURATION_REQUIRED", "/configuration");
        BookConfiguration configuration = configuration(request);
        BookSheetMargins margins = margins(request.margins());
        BookDerivedDesign design = design(request);
        BookSheetFit fit = fitAssessor.assess(design.imposition(), margins);
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .body(new CalculationResponse(design, fit));
    }

    /** Imposition positions follow the binding rules. Page identities follow document order. */
    static BookDerivedDesign design(CalculationRequest request) {
        var design = new BookDesignDeriver().derive(configuration(request));
        var order = request.pageOrder();
        if (order == null) return design;
        int count = request.printedPageCount();
        if (order.size() != count || new java.util.HashSet<>(order).size() != count
                || order.stream().anyMatch(n -> n == null || n < 1 || n > count))
            throw invalid("PAGE_ORDER_INVALID", "/pageOrder");
        var original = design.imposition();
        var signatures = original.signatures().stream().map(signature ->
            new com.makerverse.book.BookImposition.Signature(signature.index(), signature.sheets().stream().map(sheet ->
                new com.makerverse.book.BookImposition.Sheet(sheet.index(), sheet.widthMm(), sheet.heightMm(),
                    sheet.sides().stream().map(side -> new com.makerverse.book.BookImposition.Side(side.name(),
                        side.slots().stream().map(slot -> new com.makerverse.book.BookImposition.PageSlot(
                            slot.slotId(), slot.pageNumber() == null ? null : order.get(slot.pageNumber()-1),
                            slot.xMm(), slot.yMm(), slot.widthMm(), slot.heightMm(), slot.rotationDegrees())).toList()
                    )).toList())).toList()
            )).toList();
        var imposition = new com.makerverse.book.BookImposition(original.bindingType(), original.unit(), signatures);
        return new BookDerivedDesign(imposition, design.summary(), design.marks(), design.materials(),
                design.instructions(), design.validationFindings(), design.tools());
    }

    static BookConfiguration configuration(CalculationRequest request) {
        if (request == null) throw invalid("CONFIGURATION_REQUIRED", "/configuration");
        BookBinding binding = binding(request.bindingType());
        if (request.printedPageCount() == null) throw invalid("PAGE_COUNT_REQUIRED", "/printedPageCount");
        if (request.signatureCapacity() == null) throw invalid("SIGNATURE_CAPACITY_REQUIRED", "/signatureCapacity");
        return BookConfiguration.parse(binding, request.printedPageCount(),
                request.signatureCapacity(), request.trimWidthMm(), request.trimHeightMm(),
                request.sheetWidthMm(), request.sheetHeightMm(),
                request.stockThicknessMm() == null ? "0.10" : request.stockThicknessMm());
    }

    private static BookBinding binding(String value) {
        if (value == null) throw invalid("BINDING_REQUIRED", "/binding/type");
        try { return BookBinding.valueOf(value); }
        catch (IllegalArgumentException unknown) { throw invalid("BINDING_INVALID", "/binding/type"); }
    }

    static BookSheetMargins margins(Margins value) {
        if (value == null) throw invalid("SHEET_MARGINS_REQUIRED", "/sheet/margins");
        return new BookSheetMargins(margin(value.topMm(), "top"), margin(value.rightMm(), "right"),
                margin(value.bottomMm(), "bottom"), margin(value.leftMm(), "left"));
    }

    private static BigDecimal margin(String value, String edge) {
        String field = "/sheet/margins/" + edge;
        if (value == null || value.isEmpty()) throw invalid("SHEET_MARGIN_REQUIRED", field);
        if (value.length() > 16 || !value.matches("[0-9]+(\\.[0-9]+)?"))
            throw invalid("SHEET_MARGIN_INVALID", field);
        try { return new BigDecimal(value); }
        catch (NumberFormatException malformed) { throw invalid("SHEET_MARGIN_INVALID", field); }
    }

    private static BookValidationException invalid(String code, String field) {
        return new BookValidationException(code, field);
    }
}
