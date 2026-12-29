/*
 * SPDX-License-Identifier: MPL-2.0
 * Copyright (c) 2025 NovaMap Health Limited <https://novamap.health>
 */

package org.openintegrationengine.tlsmanager.client.dialog;

import com.mirth.connect.client.ui.RefreshTableModel;
import com.mirth.connect.client.ui.UIConstants;
import com.mirth.connect.client.ui.components.MirthTriStateCheckBox;
import net.miginfocom.swing.MigLayout;

import javax.swing.DefaultCellEditor;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextArea;
import javax.swing.border.TitledBorder;
import javax.swing.table.TableCellEditor;
import javax.swing.table.TableCellRenderer;
import javax.swing.table.TableModel;
import java.awt.Color;
import java.awt.Component;
import java.awt.Font;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.Collections;
import java.util.EventObject;
import java.util.LinkedHashSet;
import java.util.Objects;
import java.util.Set;
import java.util.function.BiConsumer;
import java.util.function.Supplier;
import java.util.stream.IntStream;

public class MultiSelectDialog extends AbstractDialog {

    private JScrollPane unknownOptionsScrollPane;
    private JTextArea unknownOptionsPanel;

    private final Set<String> selectedOptions;
    private final boolean isDefaultSelected;
    private final String defaultValue;
    private final boolean isDefaultExclusive;

    private final BiConsumer<Boolean, Set<String>> onSaveConsumer;

    private TableCellRenderer tableCellRenderer;
    private TableCellEditor tableCellEditor;

    /**
     * @param isDefaultExclusive when true, the default row (defaultValue) and the other options can't be ticked together:
     *                           ticking one side unticks the other
     */
    public MultiSelectDialog(
        String windowTitle,
        Set<String> selectedOptions,
        boolean isDefaultSelected,
        String defaultValue,
        boolean isDefaultExclusive,
        BiConsumer<Boolean, Set<String>> onSaveConsumer,
        Supplier<Set<String>> dataSupplier
    ) {
        super(windowTitle, dataSupplier, true);

        this.selectedOptions = Objects.requireNonNullElseGet(selectedOptions, Collections::emptySet);

        this.isDefaultSelected = isDefaultSelected;
        this.defaultValue = defaultValue;
        this.isDefaultExclusive = isDefaultExclusive;
        this.onSaveConsumer = onSaveConsumer;

        initComponents();
        initLayout();

        handleDataFetchResult(Set.of("Loading data..."));
        fetchData();

        pack();
        setVisible(true);
    }

    @Override
    protected final void initComponents() {
        super.initComponents();

        tableCellEditor = new TagSelectionCellEditor();
        tableCellRenderer = new TagSelectionCellRenderer();

        selectAllLabel.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseReleased(MouseEvent evt) {
                if (evt.getComponent().isEnabled()) {
                    setAllSelected(optionsTable, true, isDefaultExclusive);
                }
            }
        });

        deselectAllLabel.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseReleased(MouseEvent evt) {
                if (evt.getComponent().isEnabled()) {
                    setAllSelected(optionsTable, false, isDefaultExclusive);
                }
            }
        });

        tableModel = new OptionsTableModel();

        optionsTable.setModel(tableModel);
        tableModel.addTableModelListener(e -> updateOkButton());
        if (isDefaultExclusive) {
            keepDefaultRowExclusive(tableModel);
        }
        formatTable();

        unknownOptionsPanel = new JTextArea();
        unknownOptionsPanel.setEditable(false);
        unknownOptionsPanel.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 12));
        unknownOptionsPanel.setBackground(Color.WHITE);

        unknownOptionsScrollPane = new JScrollPane(unknownOptionsPanel);
        unknownOptionsScrollPane.setBorder(new TitledBorder("Unknown Options"));
        unknownOptionsScrollPane.setBackground(Color.WHITE);

        okButton.addActionListener(evt -> {
            var firstValue = (int) tableModel.getValueAt(0, SELECTED_COLUMN);
            var isDefaultSelected = firstValue == MirthTriStateCheckBox.CHECKED;

            var selectedOptions = getSelectedOptions(true);
            onSaveConsumer.accept(isDefaultSelected, selectedOptions);
            dispose();
        });
    }

    @Override
    protected final void initLayout() {
        super.initLayout();


        containerPanel.add(optionsScrollPane, "newline, grow 25, sx");
        containerPanel.add(unknownOptionsScrollPane, "newline, grow 25, sx");
    }

    @Override
    protected void applyRenderers() {
        optionsTable.getColumn(SELECTED_COLUMN).setCellEditor(tableCellEditor);
        optionsTable.getColumn(SELECTED_COLUMN).setCellRenderer(tableCellRenderer);
    }

    @Override
    protected void handleDataFetchResult(Set<String> options) {
        var data = new Object[options.size() + 1][2];

        data[0][SELECTED_COLUMN] = isDefaultSelected ? MirthTriStateCheckBox.CHECKED : MirthTriStateCheckBox.UNCHECKED;
        data[0][NAME_COLUMN] = defaultValue;

        int i = 1;
        for (var option : options) {
            data[i][SELECTED_COLUMN] = selectedOptions.contains(option) ? MirthTriStateCheckBox.CHECKED : MirthTriStateCheckBox.UNCHECKED;
            data[i][NAME_COLUMN] = option;
            i++;
        }

        tableModel.refreshDataVector(data);
    }

    @Override
    protected boolean hasValidSelection() {
        return canApply(optionsTable.getModel());
    }

    private Set<String> getSelectedOptions(boolean skipFirstOption) {
        return checkedOptions(optionsTable.getModel(), skipFirstOption);
    }

    /** The ticked options, in table order, leaving out the first (default) row when skipFirstOption is true. */
    static Set<String> checkedOptions(TableModel model, boolean skipFirstOption) {
        var localSelectedOptions = new LinkedHashSet<String>();

        for (int row = skipFirstOption ? 1 : 0; row < model.getRowCount(); row++) {
            var state = (int) model.getValueAt(row, SELECTED_COLUMN);
            var certificateAlias = (String) model.getValueAt(row, NAME_COLUMN);

            if (state == MirthTriStateCheckBox.CHECKED) {
                localSelectedOptions.add(certificateAlias);
            }
        }

        return localSelectedOptions;
    }

    /** Whether OK may apply: at least one row ticked, the default row ("[Server default]", "[JVM Truststore]") included. */
    static boolean canApply(TableModel model) {
        return !checkedOptions(model, false).isEmpty();
    }

    /**
     * From now on, ticking the first (default) row unticks every other row, and ticking another row unticks the default
     * row. Loading the whole table changes nothing.
     */
    static void keepDefaultRowExclusive(TableModel model) {
        model.addTableModelListener(event -> {
            int changedRow = event.getFirstRow();
            if (event.getColumn() != SELECTED_COLUMN || !isChecked(model, changedRow)) {
                return;
            }

            for (int row = 0; row < model.getRowCount(); row++) {
                if ((row == 0) != (changedRow == 0) && isChecked(model, row)) {
                    model.setValueAt(MirthTriStateCheckBox.UNCHECKED, row, SELECTED_COLUMN);
                }
            }
        });
    }

    private static boolean isChecked(TableModel model, int row) {
        return (int) model.getValueAt(row, SELECTED_COLUMN) == MirthTriStateCheckBox.CHECKED;
    }

    /** Ticks or unticks every row. Ticking leaves out the first (default) row when it is exclusive. */
    static void setAllSelected(JTable table, boolean isSelected, boolean isDefaultExclusive) {
        // A click beside a checkbox leaves its editor open, and that would write its old state back later.
        if (table.isEditing()) {
            table.getCellEditor().cancelCellEditing();
        }

        // Look up the rows first: sorted by the tick column, the table moves them as they change.
        int[] modelRows = IntStream.range(0, table.getRowCount()).map(table::convertRowIndexToModel).toArray();
        for (int row : modelRows) {
            if (isSelected && isDefaultExclusive && row == 0) {
                continue;
            }
            table.getModel().setValueAt(
                isSelected ? MirthTriStateCheckBox.CHECKED : MirthTriStateCheckBox.UNCHECKED,
                row,
                SELECTED_COLUMN
            );
        }
    }

    static class OptionsTableModel extends RefreshTableModel {

        OptionsTableModel() {
            super(new String[] { "", "Option" }, 0);
        }

        @Override
        public boolean isCellEditable(int row, int column) {
            return column == SELECTED_COLUMN;
        }

        /** Ignores a write that changes nothing: a click beside a checkbox writes its state back, and that isn't a tick. */
        @Override
        public void setValueAt(Object value, int row, int column) {
            if (!Objects.equals(value, getValueAt(row, column))) {
                super.setValueAt(value, row, column);
            }
        }
    }

    /*
     * SPDX-License-Identifier: MPL-2.0
     * Copyright (c) 2016 Mirth Corporation
     * Source: https://github.com/OpenIntegrationEngine/engine/blob/788a150f36a6bcd1db672e00d2e7ee609e2842d9/client/src/com/mirth/connect/client/ui/tag/SettingsPanelTags.java#L780-L800
     */
    private class TagSelectionCellEditor extends DefaultCellEditor {

        private MirthTriStateCheckBox checkBox;
        private JPanel panel;

        public TagSelectionCellEditor() {
            super(new MirthTriStateCheckBox());
            checkBox = (MirthTriStateCheckBox) editorComponent;
            panel = new JPanel(new MigLayout("insets 0, novisualpadding, hidemode 3, fill"));
            panel.add(checkBox, "center");
        }

        @Override
        public Object getCellEditorValue() {
            return checkBox.getState();
        }

        @Override
        public boolean isCellEditable(EventObject anEvent) {
            return true;
        }

        @Override
        public Component getTableCellEditorComponent(JTable table, Object value, boolean isSelected, int row, int column) {
            super.getTableCellEditorComponent(table, value, isSelected, row, column);
            if (value != null) {
                checkBox.setState((int) value);
            }
            panel.setBackground(row % 2 == 0 ? UIConstants.HIGHLIGHTER_COLOR : UIConstants.BACKGROUND_COLOR);
            checkBox.setBackground(panel.getBackground());
            return panel;
        }
    }

    /*
     * SPDX-License-Identifier: MPL-2.0
     * Copyright (c) 2016 Mirth Corporation
     * Source: https://github.com/OpenIntegrationEngine/engine/blob/788a150f36a6bcd1db672e00d2e7ee609e2842d9/client/src/com/mirth/connect/client/ui/tag/SettingsPanelTags.java#L746-L778
     */
    private class TagSelectionCellRenderer implements TableCellRenderer {

        private MirthTriStateCheckBox checkBox;
        private JPanel panel;

        public TagSelectionCellRenderer() {
            panel = new JPanel(new MigLayout("insets 0, novisualpadding, hidemode 3, fill"));
            checkBox = new MirthTriStateCheckBox();
            panel.add(checkBox, "center");
        }

        @Override
        public Component getTableCellRendererComponent(JTable table, Object value, boolean isSelected, boolean hasFocus, int row, int column) {
            if (value != null) {
                checkBox.setState((int) value);
            }
            panel.setBackground(row % 2 == 0 ? UIConstants.HIGHLIGHTER_COLOR : UIConstants.BACKGROUND_COLOR);
            checkBox.setBackground(panel.getBackground());
            return panel;
        }
    }
}
