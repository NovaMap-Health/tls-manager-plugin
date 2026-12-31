/*
 * SPDX-License-Identifier: MPL-2.0
 */

package org.openintegrationengine.tlsmanager.client.panel;

import com.mirth.connect.client.ui.Frame;
import com.mirth.connect.client.ui.PlatformUI;
import com.mirth.connect.client.ui.components.MirthRadioButton;
import com.mirth.connect.client.ui.panels.connectors.ConnectorPanel;
import com.mirth.connect.client.ui.panels.connectors.ConnectorSettingsPanel;
import com.mirth.connect.connectors.tcp.TcpListener;
import com.mirth.connect.connectors.tcp.TcpSender;
import com.mirth.connect.model.Connector;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.openintegrationengine.tlsmanager.shared.models.ClientAuthMode;
import org.openintegrationengine.tlsmanager.shared.properties.TLSConnectorProperties;

import javax.swing.ButtonGroup;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import java.awt.Component;
import java.lang.reflect.Field;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class TLSConnectorPanelClientAuthTest {

    private static final String[] TRUSTED_CLIENT_CERTS_ROW = {
        "trustedClientCertsLabel", "trustedClientCertsButton", "trustedClientCertsText"
    };

    private TLSConnectorPanel panel;
    private final Frame previousFrame = PlatformUI.MIRTH_FRAME;

    @BeforeEach
    void setUp() {
        // The overrides swap in components that need no display (MirthTextField reads the system clipboard when
        // built), put each row in the same group initComponents() does, and skip the layout and the server fetch;
        // the panel's own state logic runs unchanged.
        panel = new TLSConnectorPanel() {
            @Override
            protected void initComponents() {
                for (Field field : TLSConnectorPanel.class.getDeclaredFields()) {
                    if (JComponent.class.isAssignableFrom(field.getType())) {
                        Object component = plainComponent(field.getType());
                        setField(this, field, component);
                        List<Component> group = groupFor(this, field.getName());
                        if (group != null) {
                            group.add((Component) component);
                        }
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

    @AfterEach
    void restoreFrame() {
        PlatformUI.MIRTH_FRAME = previousFrame;
    }

    @Test
    void okInATrustPickerKeepsCertificatesTickedTogetherWithTheSystemTruststore() throws Exception {
        PlatformUI.MIRTH_FRAME = mock(Frame.class);

        panel.saveTrustedCertificates(true, Set.of("partner-ca"));

        TLSConnectorProperties properties = (TLSConnectorProperties) get("properties");
        assertTrue(properties.isTrustSystemTruststore());
        assertEquals(Set.of("partner-ca"), properties.getTrustedServerCertificates());
    }

    @ParameterizedTest
    @CsvSource({
        // server mode, TLS Manager on, client authentication, Trusted Client Certificates enabled
        "false, true,  NONE,      false",
        "false, true,  REQUESTED, false",
        "false, true,  REQUIRED,  false",
        "false, false, NONE,      false",
        "false, false, REQUESTED, false",
        "false, false, REQUIRED,  false",
        "true,  true,  NONE,      false",
        "true,  true,  REQUESTED, true",
        "true,  true,  REQUIRED,  true",
        "true,  false, NONE,      false",
        "true,  false, REQUESTED, false",
        "true,  false, REQUIRED,  false"
    })
    void redrawEnablesTrustedClientCertificatesOnlyForServerModeWithClientAuth(
        boolean serverMode, boolean tlsManagerEnabled, ClientAuthMode clientAuth, boolean expected) throws Exception {

        setField(panel, TLSConnectorPanel.class.getDeclaredField("isServerMode"), serverMode);
        TLSConnectorProperties properties = (TLSConnectorProperties) get("properties");
        properties.setTlsManagerEnabled(tlsManagerEnabled);
        properties.setClientAuthMode(clientAuth);

        // Start the row in the opposite state, so each case shows that redrawState() set it.
        for (String row : TRUSTED_CLIENT_CERTS_ROW) {
            ((JComponent) get(row)).setEnabled(!expected);
        }

        // Saving any picker ends in redrawState(), which is how a picker turned the row on in client mode.
        panel.redrawState();

        assertTrustedClientCertsRow(expected, "after redrawState()");
    }

    @ParameterizedTest
    @CsvSource({
        // connector settings panel, client authentication, Trusted Client Certificates enabled in server mode
        "com.mirth.connect.connectors.tcp.TcpSender,   REQUIRED, true",
        "com.mirth.connect.connectors.tcp.TcpSender,   NONE,     false",
        "com.mirth.connect.connectors.tcp.TcpListener, REQUIRED, true",
        "com.mirth.connect.connectors.tcp.TcpListener, NONE,     false"
    })
    void tcpModeRadiosDecideTheRowsAndSavingAPickerInClientModeKeepsTrustedClientCertificatesOff(
        Class<? extends ConnectorSettingsPanel> type, ClientAuthMode clientAuth, boolean trustedClientCertsInServerMode) throws Exception {

        ConnectorSettingsPanel settings = showConnector(type);
        MirthRadioButton server = (MirthRadioButton) type.getField("modeServerRadio").get(settings);
        MirthRadioButton client = (MirthRadioButton) type.getField("modeClientRadio").get(settings);

        TLSConnectorProperties properties = (TLSConnectorProperties) get("properties");
        properties.setTlsManagerEnabled(true);
        properties.setClientAuthMode(clientAuth);

        // Start every row in the state it must not end up in, so each check shows the panel set it.
        for (String row : TRUSTED_CLIENT_CERTS_ROW) {
            ((JComponent) get(row)).setEnabled(!trustedClientCertsInServerMode);
        }
        ((JComponent) get("serverCertificateButton")).setEnabled(false);
        ((JComponent) get("clientCertButton")).setEnabled(true);

        // The Administrator calls this when it shows the connector; it hooks the panel to the Mode radios.
        panel.resetInvalidProperties();
        assertRows(true, trustedClientCertsInServerMode, "in Server mode");

        client.doClick();
        assertRows(false, false, "after switching to Client mode");

        // What saving any of the pickers does.
        panel.redrawState();
        assertRows(false, false, "after saving a picker in Client mode");

        server.doClick();
        assertRows(true, trustedClientCertsInServerMode, "after switching back to Server mode");
    }

    @ParameterizedTest
    @CsvSource({
        // connector settings panel, client authentication, Trusted Client Certificates enabled
        "com.mirth.connect.connectors.http.HttpListener,     REQUIRED, true",
        "com.mirth.connect.connectors.http.HttpListener,     NONE,     false",
        "com.mirth.connect.connectors.ws.WebServiceListener, REQUIRED, true",
        "com.mirth.connect.connectors.ws.WebServiceListener, NONE,     false",
        "com.mirth.connect.connectors.tcp.TcpListener,       REQUIRED, true",
        "com.mirth.connect.connectors.tcp.TcpSender,         REQUIRED, true"
    })
    void loadingAServerModeConnectorIntoANewPanelEnablesItsServerRows(
        Class<? extends ConnectorSettingsPanel> type, ClientAuthMode clientAuth, boolean trustedClientCerts) throws Exception {

        showConnector(type);
        TLSConnectorProperties properties = new TLSConnectorProperties();
        properties.setTlsManagerEnabled(true);
        properties.setClientAuthMode(clientAuth);
        properties.setTrustSystemTruststore(true);

        // Start every row in the state it must not end up in, so each check shows the panel set it.
        for (String row : TRUSTED_CLIENT_CERTS_ROW) {
            ((JComponent) get(row)).setEnabled(!trustedClientCerts);
        }
        ((JComponent) get("serverCertificateButton")).setEnabled(false);
        ((JComponent) get("clientCertButton")).setEnabled(true);

        panel.setProperties(null, properties, Connector.Mode.SOURCE, null);

        assertRows(true, trustedClientCerts, "after setProperties()");
        assertEquals("Trusting System Truststore", ((JLabel) get("trustedClientCertsText")).getText());
    }

    /** Puts the TLS panel next to a connector's settings; a TCP connector's Mode radios start on Server. */
    private ConnectorSettingsPanel showConnector(Class<? extends ConnectorSettingsPanel> type) throws Exception {
        // A MirthRadioButton keeps PlatformUI.MIRTH_FRAME from when it is built and marks the channel changed
        // through it when clicked, so the frame has to be in place before the radios are built.
        PlatformUI.MIRTH_FRAME = mock(Frame.class);
        ConnectorSettingsPanel settings = mock(type);
        if (type == TcpListener.class || type == TcpSender.class) {
            MirthRadioButton server = new MirthRadioButton();
            MirthRadioButton client = new MirthRadioButton();
            ButtonGroup mode = new ButtonGroup();
            mode.add(server);
            mode.add(client);
            server.setSelected(true);
            type.getField("modeServerRadio").set(settings, server);
            type.getField("modeClientRadio").set(settings, client);
        }
        // A TCP Sender's panel also looks for its Test Connection button among these; there is none here.
        when(settings.getComponents()).thenReturn(new Component[0]);

        ConnectorPanel connectorPanel = mock(ConnectorPanel.class);
        when(connectorPanel.getConnectorSettingsPanel()).thenReturn(settings);
        panel.setConnectorPanel(connectorPanel);
        return settings;
    }

    /** The Server-only and Client-only rows follow the mode; Trusted Client Certificates also needs client authentication. */
    private void assertRows(boolean serverMode, boolean trustedClientCerts, String when) throws Exception {
        assertEquals(serverMode, ((JComponent) get("serverCertificateButton")).isEnabled(), "serverCertificateButton " + when);
        assertEquals(!serverMode, ((JComponent) get("clientCertButton")).isEnabled(), "clientCertButton " + when);
        assertTrustedClientCertsRow(trustedClientCerts, when);
    }

    private void assertTrustedClientCertsRow(boolean enabled, String when) throws Exception {
        for (String row : TRUSTED_CLIENT_CERTS_ROW) {
            assertEquals(enabled, ((JComponent) get(row)).isEnabled(), row + " " + when);
        }
    }

    /** The group initComponents() puts a row in, by the row's field name; null for the TLS Manager Yes/No row. */
    private static List<Component> groupFor(TLSConnectorPanel panel, String fieldName) {
        for (String prefix : new String[] { "subjectDn", "crlMode", "ocspMode", "protocols", "ciphers" }) {
            if (fieldName.startsWith(prefix)) {
                return panel.generalLayoutComponents;
            }
        }
        for (String prefix : new String[] { "trustedServerCerts", "hostnameValidation", "clientCert" }) {
            if (fieldName.startsWith(prefix)) {
                return panel.clientModeLayoutComponents;
            }
        }
        for (String prefix : new String[] { "serverCertificate", "clientAuth", "trustedClientCerts" }) {
            if (fieldName.startsWith(prefix)) {
                return panel.serverModeLayoutComponents;
            }
        }
        return null;
    }

    private Object get(String fieldName) throws Exception {
        Field field = TLSConnectorPanel.class.getDeclaredField(fieldName);
        field.setAccessible(true);
        return field.get(panel);
    }

    private static Object plainComponent(Class<?> type) {
        if (type == JLabel.class) {
            return new JLabel();
        }
        if (type == JButton.class) {
            return new JButton();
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
