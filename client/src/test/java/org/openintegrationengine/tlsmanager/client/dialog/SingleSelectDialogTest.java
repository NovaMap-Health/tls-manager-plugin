/*
 * SPDX-License-Identifier: MPL-2.0
 */

package org.openintegrationengine.tlsmanager.client.dialog;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import javax.swing.JLabel;
import javax.swing.table.DefaultTableModel;
import java.awt.event.InputEvent;
import java.awt.event.MouseEvent;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SingleSelectDialogTest {

    /** The picker's table as SingleSelectDialog builds it: a checked flag and the option's name. */
    private static DefaultTableModel options(String checked, String... names) {
        DefaultTableModel model = new DefaultTableModel(new Object[] { "", "Options" }, 0);
        for (String name : names) {
            model.addRow(new Object[] { name.equals(checked), name });
        }
        return model;
    }

    @Test
    void clickingAnOptionChecksItAlone() {
        DefaultTableModel model = options("client-a", "client-a", "client-b");

        SingleSelectDialog.clickOption(model, 1, false);

        assertEquals("client-b", SingleSelectDialog.checkedOption(model));
        assertFalse((Boolean) model.getValueAt(0, AbstractDialog.SELECTED_COLUMN));
    }

    @Test
    void clickingAnotherOptionChecksItWhenDeselectingIsAllowed() {
        DefaultTableModel model = options("client-a", "client-a", "client-b");

        SingleSelectDialog.clickOption(model, 1, true);

        assertEquals("client-b", SingleSelectDialog.checkedOption(model));
    }

    @Test
    void clickingTheCheckedOptionAgainClearsItWhenDeselectingIsAllowed() {
        DefaultTableModel model = options("client-a", "client-a", "client-b");

        SingleSelectDialog.clickOption(model, 0, true);

        assertNull(SingleSelectDialog.checkedOption(model));
    }

    @Test
    void clickingTheCheckedOptionAgainKeepsItWhenDeselectingIsNotAllowed() {
        DefaultTableModel model = options("client-a", "client-a", "client-b");

        SingleSelectDialog.clickOption(model, 0, false);

        assertEquals("client-a", SingleSelectDialog.checkedOption(model));
    }

    @Test
    void nothingCheckedGivesNoOptionInsteadOfFailing() {
        assertNull(SingleSelectDialog.checkedOption(options(null, "client-a", "client-b")));
        assertNull(SingleSelectDialog.checkedOption(options(null)));
    }

    @ParameterizedTest
    @CsvSource({
        // checked option (empty: none), deselecting allowed, OK may apply
        "client-a, false, true",
        "client-a, true,  true",
        "'',       false, false",
        "'',       true,  true"
    })
    void okNeedsACheckedOptionUnlessDeselectingIsAllowed(String checked, boolean isDeselectAllowed, boolean expected) {
        assertEquals(expected, SingleSelectDialog.canApply(options(checked, "client-a", "client-b"), isDeselectAllowed));
    }

    @Test
    void okCannotApplyAnEmptyPickerThatRequiresAnOption() {
        assertFalse(SingleSelectDialog.canApply(options(null), false));
    }

    @Test
    void onlyAPlainLeftClickPicksAnOption() {
        assertTrue(SingleSelectDialog.isOptionClick(press(InputEvent.BUTTON1_DOWN_MASK, MouseEvent.BUTTON1, 1)));
        assertFalse(SingleSelectDialog.isOptionClick(press(InputEvent.BUTTON1_DOWN_MASK, MouseEvent.BUTTON1, 2)), "double-click");
        assertFalse(SingleSelectDialog.isOptionClick(press(InputEvent.BUTTON3_DOWN_MASK, MouseEvent.BUTTON3, 1)), "right click");
    }

    private static MouseEvent press(int modifiers, int button, int clickCount) {
        return new MouseEvent(new JLabel(), MouseEvent.MOUSE_PRESSED, 0, modifiers, 0, 0, clickCount, false, button);
    }
}
