package com.makerverse.book;

/** Reusable tools for one digital construction plan. */
public record BookToolEstimate(String name, int quantity) {
    public BookToolEstimate {
        if (name == null || name.isBlank() || quantity < 1) throw new IllegalArgumentException("invalid tool estimate");
    }
}
