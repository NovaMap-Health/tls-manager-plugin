/*
 * SPDX-License-Identifier: MPL-2.0
 */

package org.openintegrationengine.tlsmanager.client.dialog;

import com.mirth.connect.client.ui.components.MirthTriStateCheckBox;
import org.junit.jupiter.api.Test;

import javax.swing.table.DefaultTableModel;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MultiSelectDialogTest {

    private static final int CHECKED = MirthTriStateCheckBox.CHECKED;
    private static final int UNCHECKED = MirthTriStateCheckBox.UNCHECKED;

    /** The picker's table as MultiSelectDialog builds it: the default row first, then the options. */
    private static DefaultTableModel options(int defaultRow, int first, int second) {
        DefaultTableModel model = new DefaultTableModel(new Object[] { "", "Option" }, 0);
        model.addRow(new Object[] { defaultRow, "[Server default]" });
        model.addRow(new Object[] { first, "client-a" });
        model.addRow(new Object[] { second, "client-b" });
        return model;
    }

    @Test
    void okCannotApplyWhenNothingIsTicked() {
        assertFalse(MultiSelectDialog.canApply(options(UNCHECKED, UNCHECKED, UNCHECKED)));
    }

    @Test
    void okCanApplyTheDefaultRowAlone() {
        assertTrue(MultiSelectDialog.canApply(options(CHECKED, UNCHECKED, UNCHECKED)));
    }

    @Test
    void okCanApplyAnOptionWithoutTheDefaultRow() {
        assertTrue(MultiSelectDialog.canApply(options(UNCHECKED, UNCHECKED, CHECKED)));
    }

    @Test
    void checkedOptionsKeepTableOrderAndSkipTheDefaultRowWhenAsked() {
        DefaultTableModel model = options(CHECKED, CHECKED, CHECKED);

        assertEquals(List.of("[Server default]", "client-a", "client-b"), List.copyOf(MultiSelectDialog.checkedOptions(model, false)));
        assertEquals(List.of("client-a", "client-b"), List.copyOf(MultiSelectDialog.checkedOptions(model, true)));
    }
}
