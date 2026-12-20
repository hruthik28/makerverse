package com.makerverse.feasibility.book;

/** Formula-driven disposable estimate using explicit synthetic stock assumptions only. */
public record BookMaterialEstimate(String candidateBasis, int bodySheetCount, double stockGsm,
                                   double stockThicknessMm, double bodyPaperMassGrams,
                                   double spineWidthMm, double coverWidthMm, double coverHeightMm,
                                   double coverMassGrams, int stapleCount, double candidateThreadLengthMm) { }
