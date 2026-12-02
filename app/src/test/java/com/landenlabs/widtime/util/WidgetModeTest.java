// ----------------------------------------------------------------------
// Copyright (c) 2026 LanDen Labs - Dennis Lang
// https://landenlabs.com
// ----------------------------------------------------------------------

package com.landenlabs.widtime.util;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import com.landenlabs.widtime.util.WidgetMode.BigBars;

import org.junit.Test;

public class WidgetModeTest {

    private static final double NO_TEMP = Double.NaN;

    @Test
    public void batteryWhenNoCitiesAndOnlyLevelBar() {
        assertEquals(BigBars.BATTERY, WidgetMode.bigBars(0, true, false, false, 85, 30));
        assertEquals(BigBars.BATTERY, WidgetMode.bigBars(0, true, false, false, 0, 30));
        assertEquals(BigBars.BATTERY, WidgetMode.bigBars(0, true, false, false, 100, NO_TEMP));
    }

    @Test
    public void temperatureWhenNoCitiesAndOnlyTempBar() {
        assertEquals(BigBars.TEMPERATURE, WidgetMode.bigBars(0, false, false, true, 85, 30));
        // Unknown level doesn't matter for the temperature bar.
        assertEquals(BigBars.TEMPERATURE, WidgetMode.bigBars(0, false, false, true, -1, 30));
    }

    @Test
    public void bothWhenNoCitiesAndLevelAndTempBars() {
        assertEquals(BigBars.BOTH, WidgetMode.bigBars(0, true, false, true, 85, 30));
    }

    @Test
    public void tempWinsOverTimeLeft() {
        assertEquals(BigBars.BOTH, WidgetMode.bigBars(0, true, true, true, 85, 30));
        assertEquals(BigBars.TEMPERATURE, WidgetMode.bigBars(0, false, true, true, 85, 30));
    }

    @Test
    public void unknownValuesDropTheirBar() {
        assertEquals(BigBars.TEMPERATURE, WidgetMode.bigBars(0, true, false, true, -1, 30));
        assertEquals(BigBars.BATTERY, WidgetMode.bigBars(0, true, false, true, 85, NO_TEMP));
        assertEquals(BigBars.NONE, WidgetMode.bigBars(0, true, false, true, -1, NO_TEMP));
        assertEquals(BigBars.NONE, WidgetMode.bigBars(0, true, false, false, -1, 30));
    }

    @Test
    public void noneWithCities() {
        assertEquals(BigBars.NONE, WidgetMode.bigBars(1, true, false, false, 85, 30));
        assertEquals(BigBars.NONE, WidgetMode.bigBars(1, false, false, true, 85, 30));
        assertEquals(BigBars.NONE, WidgetMode.bigBars(2, true, false, true, 85, 30));
    }

    @Test
    public void noneWithoutAnyBar() {
        assertEquals(BigBars.NONE, WidgetMode.bigBars(0, false, false, false, 85, 30));
    }

    @Test
    public void noneWithTimeLeftBar() {
        assertEquals(BigBars.NONE, WidgetMode.bigBars(0, true, true, false, 85, 30));
        assertEquals(BigBars.NONE, WidgetMode.bigBars(0, false, true, false, 85, 30));
    }

    @Test
    public void bigBarsFlags() {
        assertTrue(BigBars.BOTH.showBattery());
        assertTrue(BigBars.BOTH.showTemperature());
        assertTrue(BigBars.BATTERY.showBattery());
        assertFalse(BigBars.BATTERY.showTemperature());
        assertFalse(BigBars.TEMPERATURE.showBattery());
        assertTrue(BigBars.TEMPERATURE.showTemperature());
        assertFalse(BigBars.NONE.showBattery());
        assertFalse(BigBars.NONE.showTemperature());
    }

    @Test
    public void blendTowardWhite() {
        assertEquals(0xFF4CAF50, WidgetMode.blendTowardWhite(0xFF4CAF50, 0f));
        assertEquals(0xFFFFFFFF, WidgetMode.blendTowardWhite(0xFF4CAF50, 1f));
        // 127.5 rounds to 128 (0x80).
        assertEquals(0xFF808080, WidgetMode.blendTowardWhite(0xFF000000, 0.5f));
        // Alpha is kept.
        assertEquals(0x80FFFFFF, WidgetMode.blendTowardWhite(0x80000000, 1f));
        // 40% of the way from 0x4C (76) to 255 is 147.6 -> 148 (0x94).
        assertEquals(0x94, (WidgetMode.blendTowardWhite(0xFF4CAF50, 0.4f) >> 16) & 0xFF);
    }

    @Test
    public void fitScale_fits_noShrink() {
        assertEquals(1f, WidgetMode.fitScale(200f, 1f, 16f, 12.8f, 12.8f), 1e-6);
    }

    @Test
    public void fitScale_unknownHeight_noShrink() {
        assertEquals(1f, WidgetMode.fitScale(0f, 1.3f, 22f, 17.6f, 17.6f), 1e-6);
    }

    /** Pixel 11 case: 22 sp city text, font scale 1.3, a 96 dp widget (82 dp for the text). */
    @Test
    public void fitScale_threeLinesLargeFont_shrinksToFit() {
        float fit = WidgetMode.fitScale(82f, 1.3f, 22f, 17.6f, 17.6f);
        assertTrue(fit < 1f);
        float used = (22f + 17.6f + 17.6f) * fit * 1.3f * WidgetMode.LINE_HEIGHT_FACTOR;
        assertEquals(82f, used, 1e-3);
    }

    @Test
    public void fitScale_hiddenLine_countsAsZero() {
        assertEquals(WidgetMode.fitScale(60f, 1f, 22f, 17.6f),
                WidgetMode.fitScale(60f, 1f, 22f, 17.6f, 0f), 1e-6);
    }
}
