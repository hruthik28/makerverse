package com.makerverse.feasibility.book;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class BookImpositionTest {
    private final BookImposition generator = new BookImposition();

    @Test
    void eightPageSaddleStitchHasExpectedBookletSequence() {
        var result = generator.generate(new BookInput("8-saddle", BindingStyle.SADDLE_STITCH, 8, 8, 148, 210, 297, 210));
        assertEquals(java.util.List.of(8,1,2,7,6,3,4,5), result.imposedPageSequence());
        assertEquals(1, result.signatureCount());
        assertTrue(result.pageMultiplicityValid());
    }

    @Test
    void sixtyFourPagesAreImposedAcrossCandidateSixteenPageSignatures() {
        var result = generator.generate(new BookInput("64-pamphlet", BindingStyle.PAMPHLET_STITCH, 64, 16, 148, 210, 297, 210));
        assertEquals(4, result.signatureCount());
        assertEquals(16, result.sheets().size());
        assertEquals(64, result.imposedPageSequence().size());
        assertTrue(result.pageMultiplicityValid());
    }

    @Test
    void bothBindingStylesHaveDistinctBindingMarks() {
        var saddle = generator.generate(new BookInput("s", BindingStyle.SADDLE_STITCH, 8, 8, 148, 210, 297, 210));
        var pamphlet = generator.generate(new BookInput("p", BindingStyle.PAMPHLET_STITCH, 8, 8, 148, 210, 297, 210));
        assertNotEquals(saddle.sheets().get(0).marks(), pamphlet.sheets().get(0).marks());
    }

    @Test
    void rejectsUnsupportedPageCountAndInsufficientSheetWidth() {
        assertThrows(IllegalArgumentException.class, () -> generator.generate(new BookInput("bad", BindingStyle.SADDLE_STITCH, 10, 16, 148, 210, 297, 210)));
        assertThrows(IllegalArgumentException.class, () -> generator.generate(new BookInput("bad", BindingStyle.SADDLE_STITCH, 8, 16, 148, 210, 280, 210)));
    }

    @Test
    void repeatedImpositionHasIdenticalArtifacts() {
        var input = new BookInput("repeat", BindingStyle.SADDLE_STITCH, 8, 8, 148, 210, 297, 210);
        var a = generator.generate(input); var b = generator.generate(input);
        assertEquals(a.svg(), b.svg()); assertArrayEquals(a.pdf(), b.pdf()); assertEquals(a.csv(), b.csv());
    }

    @Test
    void everySignatureContainsEachOfItsPagesExactlyOnce() {
        var result = generator.generate(new BookInput("32-saddle", BindingStyle.SADDLE_STITCH, 32, 16, 148, 210, 297, 210));
        for (int signature = 0; signature < 2; signature++) {
            int lower = signature * 16 + 1, upper = lower + 15;
            var pages = new java.util.ArrayList<Integer>();
            int signatureNumber = signature + 1;
            result.sheets().stream().filter(s -> s.signature() == signatureNumber).forEach(s -> { pages.addAll(s.front()); pages.addAll(s.back()); });
            pages.sort(Integer::compareTo);
            assertEquals(java.util.stream.IntStream.rangeClosed(lower, upper).boxed().toList(), pages);
        }
    }

    @Test
    void allSupportedCountsImposeExactlyOnceAndPadOnlyTheFinalSignature() {
        for (var style : BindingStyle.values()) for (int count=8;count<=64;count+=4) {
            var result=generator.generate(new BookInput("sweep-"+style+"-"+count,style,count,16,148,210,297,210));
            assertTrue(result.pageMultiplicityValid(),style+" "+count);
            assertEquals((count+15)/16,result.signatureCount());
            assertEquals(count,result.imposedPageSequence().size());
            assertEquals(count,result.sheets().stream().flatMap(s->java.util.stream.Stream.concat(s.front().stream(),s.back().stream())).filter(p->p!=0).count());
        }
    }

    @Test
    void partialFinalSignatureUsesExplicitZeroBlankSlots() {
        var result=generator.generate(new BookInput("20-saddle",BindingStyle.SADDLE_STITCH,20,16,148,210,297,210));
        assertEquals(2,result.signatureCount());
        assertTrue(result.pageMultiplicityValid());
        assertEquals(12,result.sheets().stream().filter(s->s.signature()==2).flatMap(s->java.util.stream.Stream.concat(s.front().stream(),s.back().stream())).filter(p->p==0).count());
        assertTrue(result.csv().contains("PAD_FINAL_SIGNATURE_WITH_ZERO_BLANKS"));
        assertTrue(result.svg().contains("0=blank"));
    }
}
