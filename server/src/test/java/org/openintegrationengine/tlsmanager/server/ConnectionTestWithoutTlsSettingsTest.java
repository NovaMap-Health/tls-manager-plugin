/*
 * SPDX-License-Identifier: MPL-2.0
 */

package org.openintegrationengine.tlsmanager.server;

import com.mirth.connect.connectors.http.HttpDispatcherProperties;
import com.mirth.connect.connectors.tcp.TcpDispatcherProperties;
import com.mirth.connect.connectors.ws.WebServiceDispatcherProperties;
import com.mirth.connect.server.controllers.ChannelController;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.function.Executable;

import javax.ws.rs.WebApplicationException;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class ConnectionTestWithoutTlsSettingsTest {

    private final CertificateService certificateService = new CertificateService(null, mock(ChannelController.class));

    @Test
    void tcpConnectionTestWithoutTlsSettingsIsRefused() {
        TcpDispatcherProperties properties = mock(TcpDispatcherProperties.class);
        when(properties.getPluginProperties()).thenReturn(Set.of());

        assertBadRequest(() -> certificateService.testTcpConnection("channel-id", "channel", properties));
    }

    @Test
    void httpConnectionTestWithoutTlsSettingsIsRefused() {
        HttpDispatcherProperties properties = mock(HttpDispatcherProperties.class);
        when(properties.getPluginProperties()).thenReturn(Set.of());

        assertBadRequest(() -> certificateService.testHttpConnection("channel-id", "channel", properties));
    }

    @Test
    void wsConnectionTestWithoutTlsSettingsIsRefused() {
        WebServiceDispatcherProperties properties = mock(WebServiceDispatcherProperties.class);
        when(properties.getPluginProperties()).thenReturn(Set.of());

        assertBadRequest(() -> certificateService.testWsConnection("channel-id", "channel", properties));
    }

    private static void assertBadRequest(Executable test) {
        WebApplicationException error = assertThrows(WebApplicationException.class, test);
        assertEquals(400, error.getResponse().getStatus());
    }
}
