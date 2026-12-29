/*
 * SPDX-License-Identifier: MPL-2.0
 */

package org.openintegrationengine.tlsmanager.server.util;

import org.apache.http.HttpHost;
import org.apache.http.conn.ssl.SSLConnectionSocketFactory;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;

import java.io.IOException;
import java.net.InetSocketAddress;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class ConnectionUtilsTest {

    @ParameterizedTest
    @CsvSource({
        ", 443",
        "'', 443",
        "127.0.0.1, -1",
        "127.0.0.1, 65536"
    })
    void anInvalidRemoteHostOrPortGivesAFailedResult(String host, int port) throws IOException {
        var socketFactory = mock(SSLConnectionSocketFactory.class);

        var result = ConnectionUtils.testConnection(socketFactory, host, port, 1000, null, 0);

        assertEquals(Boolean.FALSE, result.getSuccess());
        assertEquals("Invalid host or port", result.getMessage());
        assertEquals(host, result.getRequestedAddress());
        verify(socketFactory, never()).connectSocket(anyInt(), any(), any(), any(), any(), any());
    }

    @ParameterizedTest
    @ValueSource(ints = { 0, 65535 })
    void theLowestAndHighestRemotePortsAreTried(int port) throws IOException {
        var socketFactory = mock(SSLConnectionSocketFactory.class);
        when(socketFactory.connectSocket(anyInt(), any(), any(), any(), any(), any())).thenThrow(new IOException("Connection refused"));

        var result = ConnectionUtils.testConnection(socketFactory, "127.0.0.1", port, 1000, null, 0);

        var remoteAddress = ArgumentCaptor.forClass(InetSocketAddress.class);
        verify(socketFactory).connectSocket(anyInt(), any(), any(HttpHost.class), remoteAddress.capture(), any(), any());
        assertEquals(new InetSocketAddress("127.0.0.1", port), remoteAddress.getValue());
        assertEquals(Boolean.FALSE, result.getSuccess());
        assertEquals("java.io.IOException", result.getExceptionName());
    }

    @ParameterizedTest
    @CsvSource({
        "'', 0",
        "127.0.0.1, -1",
        "127.0.0.1, 65536"
    })
    void anInvalidLocalBindingGivesAFailedResult(String localAddr, int localPort) throws IOException {
        var socketFactory = mock(SSLConnectionSocketFactory.class);

        var result = ConnectionUtils.testConnection(socketFactory, "127.0.0.1", 443, 1000, localAddr, localPort);

        assertEquals(Boolean.FALSE, result.getSuccess());
        assertEquals("Invalid local host or port", result.getMessage());
        verify(socketFactory, never()).connectSocket(anyInt(), any(), any(), any(), any(), any());
    }

    @ParameterizedTest
    @ValueSource(ints = { 0, 65535 })
    void aLocalBindingConnectsFromThatAddressAndPort(int localPort) throws IOException {
        var socketFactory = mock(SSLConnectionSocketFactory.class);
        when(socketFactory.connectSocket(anyInt(), any(), any(), any(), any(), any())).thenThrow(new IOException("Connection refused"));

        var result = ConnectionUtils.testConnection(socketFactory, "127.0.0.1", 443, 1000, "127.0.0.1", localPort);

        var localAddress = ArgumentCaptor.forClass(InetSocketAddress.class);
        verify(socketFactory).connectSocket(anyInt(), any(), any(HttpHost.class), any(InetSocketAddress.class),
            localAddress.capture(), any());
        assertEquals(new InetSocketAddress("127.0.0.1", localPort), localAddress.getValue());
        assertEquals(Boolean.FALSE, result.getSuccess());
        assertEquals("java.io.IOException", result.getExceptionName());
    }

    @Test
    void withoutALocalBindingNoLocalAddressIsUsed() throws IOException {
        var socketFactory = mock(SSLConnectionSocketFactory.class);
        when(socketFactory.connectSocket(anyInt(), any(), any(), any(), any(), any())).thenThrow(new IOException("Connection refused"));

        ConnectionUtils.testConnection(socketFactory, "127.0.0.1", 443, 1000, null, 0);

        var localAddress = ArgumentCaptor.forClass(InetSocketAddress.class);
        verify(socketFactory).connectSocket(anyInt(), any(), any(HttpHost.class), any(InetSocketAddress.class),
            localAddress.capture(), any());
        assertNull(localAddress.getValue());
    }
}
