/*
 * SPDX-License-Identifier: MPL-2.0
 */

package org.openintegrationengine.tlsmanager.client.dialog;

import com.mirth.connect.client.ui.components.MirthTriStateCheckBox;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;

import javax.swing.JTable;
import javax.swing.RowSorter;
import javax.swing.SortOrder;
import javax.swing.table.DefaultTableModel;
import javax.swing.table.TableRowSorter;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MultiSelectDialogTest {

    private static final int CHECKED = MirthTriStateCheckBox.CHECKED;
    private static final int UNCHECKED = MirthTriStateCheckBox.UNCHECKED;

    /** The picker's table as MultiSelectDialog builds it: the default row first, then the options. */
    private static DefaultTableModel options(int defaultRow, int first, int second) {
        DefaultTableModel model = new MultiSelectDialog.OptionsTableModel();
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

    @Test
    void tickingAnOptionUnticksTheExclusiveDefaultRowOnly() {
        DefaultTableModel model = options(CHECKED, UNCHECKED, UNCHECKED);
        MultiSelectDialog.keepDefaultRowExclusive(model);

        model.setValueAt(CHECKED, 1, 0);
        model.setValueAt(CHECKED, 2, 0);

        assertEquals(List.of("client-a", "client-b"), checked(model));
    }

    @Test
    void tickingTheExclusiveDefaultRowUnticksEveryOption() {
        DefaultTableModel model = options(UNCHECKED, CHECKED, CHECKED);
        MultiSelectDialog.keepDefaultRowExclusive(model);

        model.setValueAt(CHECKED, 0, 0);

        assertEquals(List.of("[Server default]"), checked(model));
    }

    @Test
    void untickingARowTicksNothing() {
        DefaultTableModel model = options(UNCHECKED, CHECKED, CHECKED);
        MultiSelectDialog.keepDefaultRowExclusive(model);

        model.setValueAt(UNCHECKED, 1, 0);

        assertEquals(List.of("client-b"), checked(model));
    }

    @Test
    void loadingTheTableKeepsADefaultRowSavedTogetherWithOptions() {
        DefaultTableModel model = options(UNCHECKED, UNCHECKED, UNCHECKED);
        MultiSelectDialog.keepDefaultRowExclusive(model);

        model.setDataVector(new Object[][] { { CHECKED, "[Server default]" }, { CHECKED, "client-a" } }, new Object[] { "", "Option" });

        assertEquals(List.of("[Server default]", "client-a"), checked(model));
    }

    @ParameterizedTest
    @ValueSource(ints = { 0, 1 })
    void writingTheSameTickBackKeepsADefaultRowSavedTogetherWithOptions(int row) {
        DefaultTableModel model = options(CHECKED, CHECKED, CHECKED);
        MultiSelectDialog.keepDefaultRowExclusive(model);

        model.setValueAt(CHECKED, row, 0);

        assertEquals(List.of("[Server default]", "client-a", "client-b"), checked(model));
    }

    @Test
    void selectAllLeavesOutAnExclusiveDefaultRow() {
        DefaultTableModel model = options(CHECKED, UNCHECKED, UNCHECKED);
        MultiSelectDialog.keepDefaultRowExclusive(model);

        MultiSelectDialog.setAllSelected(new JTable(model), true, true);

        assertEquals(List.of("client-a", "client-b"), checked(model));
    }

    @ParameterizedTest
    @EnumSource(value = SortOrder.class, names = { "ASCENDING", "DESCENDING" })
    void selectAllReachesEveryOptionWhenSortedByTheTickColumn(SortOrder order) {
        DefaultTableModel model = options(CHECKED, UNCHECKED, UNCHECKED);
        MultiSelectDialog.keepDefaultRowExclusive(model);

        MultiSelectDialog.setAllSelected(sortedByTick(model, order), true, true);

        assertEquals(List.of("client-a", "client-b"), checked(model));
    }

    @ParameterizedTest
    @EnumSource(value = SortOrder.class, names = { "ASCENDING", "DESCENDING" })
    void deselectAllReachesEveryRowWhenSortedByTheTickColumn(SortOrder order) {
        DefaultTableModel model = options(CHECKED, CHECKED, CHECKED);

        MultiSelectDialog.setAllSelected(sortedByTick(model, order), false, false);

        assertEquals(List.of(), checked(model));
    }

    @Test
    void selectAllClosesAnOpenCheckboxEditor() {
        DefaultTableModel model = options(CHECKED, UNCHECKED, UNCHECKED);
        JTable table = new JTable(model);
        table.editCellAt(0, 0);
        assertTrue(table.isEditing());

        MultiSelectDialog.setAllSelected(table, true, true);

        assertFalse(table.isEditing());
    }

    @Test
    void selectAllTicksADefaultRowThatCanBeCombined() {
        DefaultTableModel model = options(UNCHECKED, UNCHECKED, UNCHECKED);

        MultiSelectDialog.setAllSelected(new JTable(model), true, false);

        assertEquals(List.of("[Server default]", "client-a", "client-b"), checked(model));
    }

    @Test
    void deselectAllUnticksTheDefaultRowToo() {
        DefaultTableModel model = options(CHECKED, UNCHECKED, UNCHECKED);
        MultiSelectDialog.keepDefaultRowExclusive(model);

        MultiSelectDialog.setAllSelected(new JTable(model), false, true);

        assertEquals(List.of(), checked(model));
    }

    private static List<String> checked(DefaultTableModel model) {
        return List.copyOf(MultiSelectDialog.checkedOptions(model, false));
    }

    /** The picker's table sorted by its tick column, moving rows as they change, as the real one does. */
    private static JTable sortedByTick(DefaultTableModel model, SortOrder order) {
        JTable table = new JTable(model);
        TableRowSorter<DefaultTableModel> sorter = new TableRowSorter<>(model);
        sorter.setSortsOnUpdates(true);
        sorter.setSortKeys(List.of(new RowSorter.SortKey(0, order)));
        table.setRowSorter(sorter);
        return table;
    }
}
