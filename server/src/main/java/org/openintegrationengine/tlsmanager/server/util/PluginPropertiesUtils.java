/*
 * SPDX-License-Identifier: MPL-2.0
 * Copyright (c) 2025 NovaMap Health Limited <https://novamap.health>
 */

package org.openintegrationengine.tlsmanager.server.util;

import com.mirth.connect.donkey.model.channel.ConnectorProperties;
import com.mirth.connect.donkey.server.channel.Connector;
import org.openintegrationengine.tlsmanager.shared.properties.TLSConnectorProperties;

public final class PluginPropertiesUtils {

    private PluginPropertiesUtils() {
    }

    /**
     * Finds the TLS Manager properties of a deployed connector, or returns null when the connector has no
     * connector properties or no plugin properties (e.g. a channel created through the API from minimal XML).
     */
    public static TLSConnectorProperties findTlsProperties(Connector connector) {
        ConnectorProperties connectorProperties = connector.getConnectorProperties();
        if (connectorProperties == null || connectorProperties.getPluginProperties() == null) {
            return null;
        }

        return connectorProperties.getPluginProperties()
            .stream()
            .filter(TLSConnectorProperties.class::isInstance)
            .findFirst()
            .map(TLSConnectorProperties.class::cast)
            .orElse(null);
    }
}
