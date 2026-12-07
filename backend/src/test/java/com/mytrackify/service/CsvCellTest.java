package com.mytrackify.service;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class CsvCellTest {

    @Test
    void escapesAndNeutralisesFormulas() {
        assertEquals("", AdminUserService.csvCell(null));
        assertEquals("\"Google\"", AdminUserService.csvCell("Google"));
        assertEquals("\"a,b \"\"c\"\"\"", AdminUserService.csvCell("a,b \"c\""));
        assertEquals("\"'=HYPERLINK(\"\"x\"\")\"", AdminUserService.csvCell("=HYPERLINK(\"x\")"));
        assertEquals("\"'@SUM(A1)\"", AdminUserService.csvCell("@SUM(A1)"));
        assertEquals("\"42\"", AdminUserService.csvCell(42));
    }
}
