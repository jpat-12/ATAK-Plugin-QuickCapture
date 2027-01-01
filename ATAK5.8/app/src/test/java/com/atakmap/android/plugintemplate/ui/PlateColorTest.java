package com.atakmap.android.plugintemplate.ui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class PlateColorTest {

    @Test public void readsTheProjectsColor() {
        assertEquals(0xFFEF6C00, PlateColor.parse("#EF6C00"));
        assertEquals(0xFFFFAA00, PlateColor.parse("#fa0"));
        assertEquals("a see-through color is drawn solid", 0xFF123456, PlateColor.parse("#80123456"));
        for (String bad : new String[]{null, "", "orange", "#12", "#GGGGGG", "#-12345"}) {
            assertEquals(PlateColor.FALLBACK, PlateColor.parse(bad));
        }
    }

    @Test public void picksTheTextThatIsEasierToRead() {
        assertEquals(PlateColor.LIGHT_TEXT, PlateColor.textOn(0xFFC62828));
        assertEquals(PlateColor.DARK_TEXT, PlateColor.textOn(0xFFEF6C00));
        assertEquals(PlateColor.DARK_TEXT, PlateColor.textOn(0xFFF9D71C));
        assertEquals(PlateColor.LIGHT_TEXT, PlateColor.textOn(0xFF1565C0));
        // Every gray stays readable.
        for (int g = 0; g < 256; g++) {
            int color = 0xFF000000 | g << 16 | g << 8 | g;
            assertTrue("gray " + g, PlateColor.contrast(color, PlateColor.textOn(color)) >= 4.0);
        }
    }
}
