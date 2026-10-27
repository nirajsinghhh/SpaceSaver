package com.spacesaver.util;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class ByteFormatTest {

    @Test
    void formatsBytesBelowOneKilobyte() {
        assertEquals("0 B", ByteFormat.format(0));
        assertEquals("1023 B", ByteFormat.format(1023));
    }

    @Test
    void formatsLargerUnits() {
        assertEquals("1.0 KB", ByteFormat.format(1024));
        assertEquals("1.5 KB", ByteFormat.format(1536));
        assertEquals("1.0 MB", ByteFormat.format(1024L * 1024));
        assertEquals("1.0 GB", ByteFormat.format(1024L * 1024 * 1024));
        assertEquals("2.0 TB", ByteFormat.format(2L * 1024 * 1024 * 1024 * 1024));
    }

    @Test
    void rejectsNegativeValues() {
        assertThrows(IllegalArgumentException.class, () -> ByteFormat.format(-1));
    }
}