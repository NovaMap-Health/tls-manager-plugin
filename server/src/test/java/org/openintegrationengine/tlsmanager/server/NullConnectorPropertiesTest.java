/*
 * SPDX-License-Identifier: MPL-2.0
 */

package org.openintegrationengine.tlsmanager.server;

import com.mirth.connect.model.Channel;
import com.mirth.connect.model.Connector;
import com.mirth.connect.donkey.model.channel.ConnectorProperties;
import com.mirth.connect.server.controllers.ChannelController;
import com.mirth.connect.connectors.tcp.TcpDispatcher;
import com.mirth.connect.connectors.tcp.TcpDispatcherProperties;
import org.junit.jupiter.api.Test;
import org.openintegrationengine.tlsmanager.server.connectorconfig.TLSTcpConfiguration;
import org.openintegrationengine.tlsmanager.shared.properties.TLSConnectorProperties;

import java.lang.reflect.Method;
import java.util.Collections;
import java.util.List;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class NullConnectorPropertiesTest {

    @Test
    void channelWithNullSourceAndTlsDestinationIsFound() throws Exception {
        ChannelController controller = mock(ChannelController.class);
        Channel channel = mock(Channel.class);
        Connector destination = mock(Connector.class);
        ConnectorProperties destinationProperties = mock(ConnectorProperties.class);
        TLSConnectorProperties tls = new TLSConnectorProperties();
        tls.setServerCertificateAlias("my-alias");

        when(controller.getChannels(null)).thenReturn(List.of(channel));
        when(channel.getName()).thenReturn("channel-with-tls-destination");
        when(channel.getSourceConnector()).thenReturn(null);
        when(channel.getDestinationConnectors()).thenReturn(List.of(destination));
        when(destination.getProperties()).thenReturn(destinationProperties);
        when(destinationProperties.getPluginProperties()).thenReturn(Set.of(tls));

        Method method = CertificateService.class.getDeclaredMethod("getChannelsInUse", String.class);
        method.setAccessible(true);
        @SuppressWarnings("unchecked")
        Set<String> channelsInUse = (Set<String>) method.invoke(new CertificateService(null, controller), "my-alias");

        assertEquals(Set.of("channel-with-tls-destination"), channelsInUse);
    }

    @Test
    void destinationWithoutPluginPropertiesDoesNotThrow() throws Exception {
        ChannelController controller = mock(ChannelController.class);
        Channel channel = mock(Channel.class);
        Connector source = mock(Connector.class);
        Connector destination = mock(Connector.class);
        ConnectorProperties sourceProperties = mock(ConnectorProperties.class);
        ConnectorProperties destinationProperties = mock(ConnectorProperties.class);

        when(controller.getChannels(null)).thenReturn(Collections.singletonList(channel));
        when(channel.getSourceConnector()).thenReturn(source);
        when(source.getProperties()).thenReturn(sourceProperties);
        when(sourceProperties.getPluginProperties()).thenReturn(Collections.emptySet());
        when(channel.getDestinationConnectors()).thenReturn(List.of(destination));
        when(destination.getProperties()).thenReturn(destinationProperties);
        when(destinationProperties.getPluginProperties()).thenReturn(null);

        Method method = CertificateService.class.getDeclaredMethod("getChannelsInUse", String.class);
        method.setAccessible(true);
        @SuppressWarnings("unchecked")
        Set<String> channelsInUse = (Set<String>) method.invoke(new CertificateService(null, controller), "my-alias");

        assertTrue(channelsInUse.isEmpty());
    }

    @Test
    void tcpConfigurationAcceptsConnectorWithoutPluginProperties() throws Exception {
        SocketFactoryService socketFactoryService = mock(SocketFactoryService.class);
        TcpDispatcher connector = mock(TcpDispatcher.class);
        TcpDispatcherProperties properties = mock(TcpDispatcherProperties.class);
        when(connector.getConnectorProperties()).thenReturn(properties);
        when(properties.isServerMode()).thenReturn(true);
        when(properties.getPluginProperties()).thenReturn(null);

        new TLSTcpConfiguration(socketFactoryService).configureConnectorDeploy(connector);
    }
}
