package com.example.studynest;

import com.example.studynest.ui.ThoiKhoaBieu;

import org.junit.Test;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

public class ThoiKhoaBieuTimeParserTest {

    @Test
    public void parseTime_withoutColon_convertsCorrectly() {
        int[] t1800 = ThoiKhoaBieu.tachGioPhutChuan("1800");
        assertArrayEquals(new int[]{18, 0}, t1800);
        assertEquals("18:00", ThoiKhoaBieu.dinhDangGioPhut(t1800[0], t1800[1]));

        int[] t830 = ThoiKhoaBieu.tachGioPhutChuan("830");
        assertArrayEquals(new int[]{8, 30}, t830);
        assertEquals("08:30", ThoiKhoaBieu.dinhDangGioPhut(t830[0], t830[1]));

        assertArrayEquals(new int[]{18, 0}, ThoiKhoaBieu.tachGioPhutChuan("18:00"));
        assertNull(ThoiKhoaBieu.tachGioPhutChuan("2500"));
        assertNull(ThoiKhoaBieu.tachGioPhutChuan("1865"));
    }

    @Test
    public void overlapCheck_detectsSameDayConflicts_andAllowsAdjacent() {
        assertTrue(ThoiKhoaBieu.coTrungGio("08:00", "10:00", "08:00", "10:00"));
        assertTrue(ThoiKhoaBieu.coTrungGio("08:00", "10:00", "09:30", "11:00"));
        assertTrue(ThoiKhoaBieu.coTrungGio("08:00", "12:00", "09:00", "10:00"));
        assertTrue(ThoiKhoaBieu.coTrungGio("1800", "2000", "1900", "2100"));

        assertFalse(ThoiKhoaBieu.coTrungGio("08:00", "10:00", "10:00", "12:00"));
        assertFalse(ThoiKhoaBieu.coTrungGio("08:00", "10:00", "13:30", "15:30"));
    }
}
