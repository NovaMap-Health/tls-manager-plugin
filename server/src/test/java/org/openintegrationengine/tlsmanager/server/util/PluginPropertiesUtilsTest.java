/*
 * SPDX-License-Identifier: MPL-2.0
 */

package org.openintegrationengine.tlsmanager.server.util;

import com.mirth.connect.donkey.model.channel.ConnectorProperties;
import com.mirth.connect.donkey.server.channel.Connector;
import org.junit.jupiter.api.Test;
import org.openintegrationengine.tlsmanager.shared.properties.TLSConnectorProperties;

import java.util.Collections;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class PluginPropertiesUtilsTest {

    @Test
    void returnsNullWhenConnectorPropertiesAreNull() {
        Connector connector = mock(Connector.class);
        when(connector.getConnectorProperties()).thenReturn(null);

        assertNull(PluginPropertiesUtils.findTlsProperties(connector));
    }

    @Test
    void returnsNullWhenPluginPropertiesAreNull() {
        Connector connector = mock(Connector.class);
        ConnectorProperties properties = mock(ConnectorProperties.class);
        when(connector.getConnectorProperties()).thenReturn(properties);
        when(properties.getPluginProperties()).thenReturn(null);

        assertNull(PluginPropertiesUtils.findTlsProperties(connector));
    }

    @Test
    void returnsNullWhenPluginPropertiesAreEmpty() {
        Connector connector = mock(Connector.class);
        ConnectorProperties properties = mock(ConnectorProperties.class);
        when(connector.getConnectorProperties()).thenReturn(properties);
        when(properties.getPluginProperties()).thenReturn(Collections.emptySet());

        assertNull(PluginPropertiesUtils.findTlsProperties(connector));
    }

    @Test
    void returnsTlsPropertiesWhenPresent() {
        Connector connector = mock(Connector.class);
        ConnectorProperties properties = mock(ConnectorProperties.class);
        TLSConnectorProperties tls = new TLSConnectorProperties();
        when(connector.getConnectorProperties()).thenReturn(properties);
        when(properties.getPluginProperties()).thenReturn(Set.of(tls));

        assertSame(tls, PluginPropertiesUtils.findTlsProperties(connector));
    }
}
