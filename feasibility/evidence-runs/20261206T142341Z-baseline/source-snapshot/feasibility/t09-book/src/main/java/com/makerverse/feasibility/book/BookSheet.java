package com.makerverse.feasibility.book;

import java.util.List;

public record BookSheet(int signature, int sheet, List<Integer> front, List<Integer> back, List<String> marks) {
    public BookSheet { front = List.copyOf(front); back = List.copyOf(back); marks = List.copyOf(marks); }
}
