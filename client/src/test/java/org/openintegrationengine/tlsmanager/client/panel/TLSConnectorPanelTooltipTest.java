/*
 * SPDX-License-Identifier: MPL-2.0
 */

package org.openintegrationengine.tlsmanager.client.panel;

import com.mirth.connect.client.ui.components.MirthComboBox;
import com.mirth.connect.client.ui.components.MirthRadioButton;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import java.lang.reflect.Field;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

class TLSConnectorPanelTooltipTest {

    /** Each row of the panel: its label first, then the controls and text that share the label's tooltip. */
    private static final Map<String, List<String>> ROWS = new LinkedHashMap<>();

    static {
        ROWS.put("Use TLS Manager", List.of("managerEnabledLabel", "managerEnabledRadioYes", "managerEnabledRadioNo"));
        ROWS.put("Subject DN Validation Mode", List.of("subjectDnValidationLabel", "subjectDnValidationModeComboBox"));
        ROWS.put("CRL Mode", List.of("crlModeLabel", "crlModeComboBox"));
        ROWS.put("OCSP Mode", List.of("ocspModeLabel", "ocspModeComboBox"));
        ROWS.put("Enabled Protocols", List.of("protocolsLabel", "protocolsButton", "protocolsText"));
        ROWS.put("Enabled Ciphers", List.of("ciphersLabel", "ciphersButton", "ciphersText"));
        ROWS.put("Trusted Server Certificates", List.of("trustedServerCertsLabel", "trustedServerCertsButton", "trustedServerCertsText"));
        ROWS.put("Hostname verification", List.of("hostnameValidationLabel", "hostnameValidationRadioYes", "hostnameValidationRadioNo"));
        ROWS.put("Client Certificate", List.of("clientCertLabel", "clientCertButton", "clientCertText"));
        ROWS.put("Server Certificate", List.of("serverCertificateLabel", "serverCertificateButton", "serverCertificateText"));
        ROWS.put("Client Authentication Mode",
            List.of("clientAuthLabel", "clientAuthRadioNone", "clientAuthRadioRequested", "clientAuthRadioRequired"));
        ROWS.put("Trusted Client Certificates", List.of("trustedClientCertsLabel", "trustedClientCertsButton", "trustedClientCertsText"));
    }

    private TLSConnectorPanel panel;

    @BeforeEach
    void setUp() {
        // The constructor still runs the real initTooltips(). The overrides swap in components that need no
        // display (MirthTextField reads the system clipboard when built) and skip the layout and the server fetch.
        panel = new TLSConnectorPanel() {
            @Override
            protected void initComponents() {
                for (Field field : TLSConnectorPanel.class.getDeclaredFields()) {
                    if (JComponent.class.isAssignableFrom(field.getType())) {
                        setField(this, field, plainComponent(field.getType()));
                    }
                }
            }

            @Override
            protected void initLayout() {
            }

            @Override
            protected void fetchData() {
            }
        };
    }

    static Stream<Arguments> rows() {
        return ROWS.entrySet().stream().map(row -> Arguments.of(row.getKey(), row.getValue()));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("rows")
    void everyComponentInTheRowSharesTheRowTooltip(String row, List<String> fields) throws Exception {
        String rowTooltip = component(fields.get(0)).getToolTipText();

        assertNotNull(rowTooltip);
        for (String field : fields.subList(1, fields.size())) {
            assertEquals(rowTooltip, component(field).getToolTipText(), field);
        }
    }

    @Test
    void subjectDnFilterFieldGetsItsRowTooltip() throws Exception {
        // A MirthTextField can't be built without a display, so this field is a mock: check what it was given.
        verify(component("subjectDnValidationFilterTextField")).setToolTipText(component("subjectDnValidationLabel").getToolTipText());
    }

    @Test
    void eachRowHasItsOwnTooltip() throws Exception {
        Set<String> tooltips = new HashSet<>();
        for (List<String> fields : ROWS.values()) {
            tooltips.add(component(fields.get(0)).getToolTipText());
        }

        assertEquals(ROWS.size(), tooltips.size());
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("rows")
    void tooltipDoesNotRepeatALine(String row, List<String> fields) throws Exception {
        List<String> lines = component(fields.get(0)).getToolTipText().lines()
            .map(String::strip)
            .filter(line -> !line.isEmpty() && !line.equals("<html>") && !line.equals("</html>"))
            .toList();

        assertEquals(lines.size(), lines.stream().distinct().count(), "Repeated line in " + lines);
    }

    private JComponent component(String fieldName) throws Exception {
        Field field = TLSConnectorPanel.class.getDeclaredField(fieldName);
        field.setAccessible(true);
        return (JComponent) field.get(panel);
    }

    private static Object plainComponent(Class<?> type) {
        if (type == JLabel.class) {
            return new JLabel();
        }
        if (type == JButton.class) {
            return new JButton();
        }
        if (type == MirthRadioButton.class) {
            return new MirthRadioButton();
        }
        if (type == MirthComboBox.class) {
            return new MirthComboBox<>();
        }
        return mock(type);
    }

    private static void setField(Object target, Field field, Object value) {
        try {
            field.setAccessible(true);
            field.set(target, value);
        } catch (IllegalAccessException e) {
            throw new IllegalStateException(e);
        }
    }
}
