package com.makerverse.book;

import java.util.List;
import java.util.Objects;

/** Deterministic exact-decimal fit result for all imposition slots against the printable rectangle. */
public record BookSheetFit(Status status, List<String> outOfBoundsSlotIds) {
    public BookSheetFit {
        Objects.requireNonNull(status, "status");
        outOfBoundsSlotIds = List.copyOf(outOfBoundsSlotIds);
        if ((status == Status.FITS) != outOfBoundsSlotIds.isEmpty()) {
            throw new IllegalArgumentException("fit status and out-of-bounds slots disagree");
        }
    }

    public enum Status { FITS, DOES_NOT_FIT }
}
