/*
 * SPDX-License-Identifier: MPL-2.0
 */

package org.openintegrationengine.tlsmanager.client.panel;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import static org.junit.jupiter.api.Assertions.assertEquals;

class TLSConnectorPanelClientCertificateTest {

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = { "  " })
    void noClientCertificateShowsNone(String alias) {
        assertEquals("<None>", TLSConnectorPanel.clientCertificateLabel(alias));
    }

    @Test
    void aClientCertificateShowsItsAlias() {
        assertEquals("client-a", TLSConnectorPanel.clientCertificateLabel("client-a"));
    }
}
