package com.makerverse.book;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

/** Pure derivation using only OD-10 documented provisional Book rules. */
public final class BookDesignDeriver {
    private static final BigDecimal TWO = BigDecimal.valueOf(2);
    private static final BigDecimal FOUR = BigDecimal.valueOf(4);
    private static final BigDecimal MILLION = BigDecimal.valueOf(1_000_000);
    private static final BigDecimal CANDIDATE_GSM = BigDecimal.valueOf(80);
    private static final BigDecimal CANDIDATE_THICKNESS_MM = new BigDecimal("0.10");

    private final BookImpositionPlanner planner;

    public BookDesignDeriver() { this(new BookImpositionPlanner()); }

    BookDesignDeriver(BookImpositionPlanner planner) { this.planner = planner; }

    public BookDerivedDesign derive(BookConfiguration input) {
        BookImposition imposition = planner.derive(input);
        int signatureCount = imposition.signatures().size();
        List<BookMark> marks = marks(input, imposition);
        BookMaterialEstimate materials = materials(input, imposition, signatureCount);
        BookSummary summary = summary(imposition);
        return new BookDerivedDesign(imposition, summary, marks, materials,
                instructions(input, imposition, marks), List.of(), BookBindingPlan.forBinding(input.bindingType()).tools());
    }

    private static BookSummary summary(BookImposition imposition) {
        List<BookSummary.SignatureSummary> signatures = imposition.signatures().stream().map(signature -> {
            int printed = 0;
            int blanks = 0;
            for (BookImposition.Sheet sheet : signature.sheets()) {
                for (BookImposition.Side side : sheet.sides()) {
                    for (BookImposition.PageSlot slot : side.slots()) {
                        if (slot.pageNumber() == null) blanks++;
                        else printed++;
                    }
                }
            }
            int sheets = signature.sheets().size();
            return new BookSummary.SignatureSummary(signature.index(), printed, blanks, sheets, sheets * 2);
        }).toList();
        int printed = signatures.stream().mapToInt(BookSummary.SignatureSummary::printedPageCount).sum();
        int blanks = signatures.stream().mapToInt(BookSummary.SignatureSummary::blankPageCount).sum();
        int sheets = signatures.stream().mapToInt(BookSummary.SignatureSummary::physicalSheetCount).sum();
        return new BookSummary(printed, blanks, sheets, sheets * 2, signatures.size(), signatures);
    }

    private static List<BookMark> marks(BookConfiguration input, BookImposition imposition) {
        BigDecimal x = input.sheetWidthMm().subtract(input.trimWidthMm().multiply(TWO)).divide(TWO)
                .add(input.trimWidthMm());
        BigDecimal yBase = input.sheetHeightMm().subtract(input.trimHeightMm()).divide(TWO);
        BookBindingPlan plan = BookBindingPlan.forBinding(input.bindingType());
        List<BookBindingPlan.Offset> fractions = plan.offsets();
        BookMark.MarkKind kind = plan.markKind();
        String prefix = plan.markLabel();
        List<BookMark> marks = new ArrayList<>();
        for (BookImposition.Signature signature : imposition.signatures()) {
            for (BookImposition.Sheet sheet : signature.sheets()) {
                for (BookImposition.Side side : sheet.sides()) {
                    for (int i = 0; i < fractions.size(); i++) {
                        marks.add(new BookMark(signature.index(), sheet.index(), side.name(), kind,
                                "signature-%03d-sheet-%03d-%s-%02d-%s".formatted(signature.index(), sheet.index(),
                                        side.name().name().toLowerCase(java.util.Locale.ROOT), i + 1, prefix),
                                x, yBase, fractions.get(i).numerator(), fractions.get(i).denominator(), input.trimHeightMm()));
                    }
                }
            }
        }
        return List.copyOf(marks);
    }

    private static BookMaterialEstimate materials(BookConfiguration input, BookImposition imposition,
                                                   int signatureCount) {
        int bodySheets = imposition.signatures().stream().mapToInt(signature -> signature.sheets().size()).sum();
        BigDecimal bodyMass = BigDecimal.valueOf(bodySheets).multiply(input.sheetWidthMm())
                .multiply(input.sheetHeightMm()).multiply(CANDIDATE_GSM).divide(MILLION);
        BigDecimal spine = BigDecimal.valueOf(input.printedPageCount()).divide(TWO)
                .multiply(input.stockThicknessMm());
        BigDecimal coverWidth = input.trimWidthMm().multiply(TWO).add(spine);
        BigDecimal coverMass = coverWidth.multiply(input.trimHeightMm()).multiply(CANDIDATE_GSM).divide(MILLION);
        BookBindingPlan plan = BookBindingPlan.forBinding(input.bindingType());
        int staples = plan.stapleCount(signatureCount);
        BigDecimal thread = plan.threadLength(input, spine, signatureCount);
        return new BookMaterialEstimate("OD-10 provisional digital estimate: 80 g/m², configured leaf thickness; physical fit unverified",
                bodySheets, CANDIDATE_GSM, input.stockThicknessMm(), bodyMass, spine,
                coverWidth, input.trimHeightMm(), coverMass, staples, thread);
    }

    private static List<BookInstruction> instructions(BookConfiguration input, BookImposition imposition,
                                                      List<BookMark> marks) {
        List<BookInstruction> steps = new ArrayList<>();
        List<String> allSlotIds = slotIds(imposition.signatures());
        add(steps, "Print each imposed sheet front and back at 100% using the stated dimensions; print scaling is not verified.",
                allSlotIds);
        for (BookImposition.Signature signature : imposition.signatures()) {
            List<String> signatureSlotIds = slotIds(List.of(signature));
            for (BookImposition.Sheet sheet : signature.sheets()) {
                List<String> sheetSlotIds = sheet.sides().stream().flatMap(side -> side.slots().stream())
                        .map(BookImposition.PageSlot::slotId).toList();
                add(steps, "Fold sheet %d of signature %d at its center fold."
                        .formatted(sheet.index(), signature.index()), sheetSlotIds);
            }
            add(steps, "Nest the folded sheets of signature %d in the listed order."
                    .formatted(signature.index()), signatureSlotIds);
            List<String> signatureMarkIds = marks.stream()
                    .filter(mark -> mark.signatureIndex() == signature.index()).map(BookMark::id).toList();
            add(steps, BookBindingPlan.forBinding(input.bindingType()).instruction(signature.index()), signatureMarkIds);
        }
        add(steps, "Fit the candidate cover around the derived spine dimensions; material and physical binding suitability are not validated.",
                List.of());
        return List.copyOf(steps);
    }

    private static List<String> slotIds(List<BookImposition.Signature> signatures) {
        return signatures.stream().flatMap(signature -> signature.sheets().stream())
                .flatMap(sheet -> sheet.sides().stream()).flatMap(side -> side.slots().stream())
                .map(BookImposition.PageSlot::slotId).toList();
    }

    private static void add(List<BookInstruction> steps, String text, List<String> targets) {
        steps.add(new BookInstruction(steps.size() + 1, text, targets));
    }
}
