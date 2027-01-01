package com.atakmap.android.plugintemplate.ui;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

public class ChoiceGridTest {

    @Test public void fillsTheWidthWithEvenRows() {
        assertEquals("two share the row", 2, ChoiceGrid.columnsFor(2, 60, 426, 8));
        assertEquals("four fit", 4, ChoiceGrid.columnsFor(4, 90, 426, 8));
        assertEquals("five become three and two", 3, ChoiceGrid.columnsFor(5, 90, 426, 8));
        assertEquals("long words get a row each", 1, ChoiceGrid.columnsFor(3, 400, 426, 8));
        assertEquals("wider than the pane", 1, ChoiceGrid.columnsFor(3, 900, 426, 8));
        assertEquals("no choices", 1, ChoiceGrid.columnsFor(0, 0, 426, 8));
    }
}
