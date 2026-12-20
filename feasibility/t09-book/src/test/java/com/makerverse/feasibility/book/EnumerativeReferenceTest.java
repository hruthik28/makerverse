package com.makerverse.feasibility.book;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/** Independent page-to-slot enumeration for internal cross-checking; not human-reviewed product policy. */
class EnumerativeReferenceTest {
    private final BookImposition candidate = new BookImposition();

    @Test void everySupportedCountAndBindingHasExactEnumeratedPageSlots() {
        for (BindingStyle binding : BindingStyle.values()) {
            for (int pageCount = 8; pageCount <= 64; pageCount += 4) {
                int capacity = pageCount == 8 ? 8 : 16;
                BookInput input = new BookInput("oracle-" + binding + "-" + pageCount, binding,
                        pageCount, capacity, 148, 210, 297, 210);
                BookResult actual = candidate.generate(input);
                List<List<Integer>> expected = expectedSlots(pageCount, capacity);
                List<Integer> flattened = new ArrayList<>();
                actual.sheets().forEach(sheet -> {
                    flattened.addAll(sheet.front());
                    flattened.addAll(sheet.back());
                });
                List<Integer> expectedFlattened = expected.stream().flatMap(List::stream).filter(p -> p != 0).sorted().toList();
                assertEquals(expected.size(), actual.sheets().size(), binding + " " + pageCount + " sheet count");
                for (int i = 0; i < expected.size(); i++) {
                    BookSheet sheet = actual.sheets().get(i);
                    assertEquals(expected.get(i).subList(0, 2), sheet.front(), binding + " " + pageCount + " front slot " + i);
                    assertEquals(expected.get(i).subList(2, 4), sheet.back(), binding + " " + pageCount + " back slot " + i);
                }
                assertEquals(expectedFlattened, actual.imposedPageSequence().stream().sorted().toList());
                assertEquals(pageCount, flattened.stream().filter(p -> p != 0).distinct().count());
                assertTrue(actual.pageMultiplicityValid());
            }
        }
    }

    @Test void everyAllowedSignatureCapacityPreservesPageMultiplicityAndBoundaries() {
        for (BindingStyle binding : BindingStyle.values()) {
            for (int pageCount = 8; pageCount <= 64; pageCount += 4) {
                for (int capacity = 8; capacity <= 64; capacity += 4) {
                    BookInput input = new BookInput("capacity-" + binding + "-" + pageCount + "-" + capacity,
                            binding, pageCount, capacity, 148, 210, 297, 210);
                    BookResult result = candidate.generate(input);
                    assertTrue(result.pageMultiplicityValid(), input.id());
                    assertEquals((pageCount + capacity - 1) / capacity, result.signatureCount(), input.id());
                    assertEquals(pageCount, result.imposedPageSequence().size(), input.id());
                    assertEquals(pageCount, result.sheets().stream()
                            .flatMap(s -> java.util.stream.Stream.concat(s.front().stream(), s.back().stream()))
                            .filter(page -> page != 0).distinct().count(), input.id());
                    assertEquals((capacity / 4) * result.signatureCount(), result.sheets().size(), input.id());
                    assertTrue(result.sheets().stream().allMatch(sheet -> sheet.marks().equals(
                            binding == BindingStyle.SADDLE_STITCH
                                    ? List.of("CENTER_FOLD", "STAPLE_AT_FOLD")
                                    : List.of("CENTER_FOLD", "SEWING_HOLE_1", "SEWING_HOLE_2", "SEWING_HOLE_3"))), input.id());
                }
            }
        }
    }

    /** Enumerate pages from signature-local positions, then map each leaf to a sheet side. */
    private static List<List<Integer>> expectedSlots(int pageCount, int capacity) {
        int signatures = (pageCount + capacity - 1) / capacity;
        List<List<Integer>> out = new ArrayList<>();
        for (int sig = 0; sig < signatures; sig++) {
            int first = sig * capacity + 1;
            // The candidate fills complete capacity-sized signatures; absent final pages become blank slots.
            int padded = capacity;
            int sheets = padded / 4;
            for (int sheet = 0; sheet < sheets; sheet++) {
                int lowFront = first + 2 * sheet;
                int lowBack = lowFront + 1;
                int highFront = first + padded - 1 - 2 * sheet;
                int highBack = highFront - 1;
                out.add(List.of(blank(highFront, pageCount), blank(lowFront, pageCount),
                        blank(lowBack, pageCount), blank(highBack, pageCount)));
            }
        }
        return out;
    }

    private static int blank(int page, int pageCount) { return page > pageCount ? 0 : page; }
}
