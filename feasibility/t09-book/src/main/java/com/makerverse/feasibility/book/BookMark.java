package com.makerverse.feasibility.book;

/** Candidate mark in millimetres on the selected disposable sheet; not owner-approved. */
public record BookMark(int sheet, String side, String id, double xMm, double yMm) { }
