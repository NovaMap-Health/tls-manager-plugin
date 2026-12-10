/*
 * SPDX-License-Identifier: MPL-2.0
 * Copyright (c) 2025 NovaMap Health Limited <https://novamap.health>
 */

package org.openintegrationengine.tlsmanager.server;

import com.mirth.connect.client.core.api.MirthOperation;
import com.mirth.connect.model.ExtensionPermission;
import org.junit.jupiter.api.Test;
import org.openintegrationengine.tlsmanager.shared.TLSPermissions;
import org.openintegrationengine.tlsmanager.shared.TLSPluginConstants;
import org.openintegrationengine.tlsmanager.shared.servlet.TLSServletInterface;

import java.lang.reflect.Method;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Checks that every TLS Manager operation is gated by exactly one of the permissions the plugin
 * registers, and that the registered permissions list the same operations.
 */
class PermissionMappingTest {

    private static final Map<String, String> EXPECTED = new HashMap<>();

    static {
        for (String op : new String[] {
            "getImportedCertificates", "getClientCertificates", "getSystemCertificates", "getTrustedCertificates",
            "getLocalCertificates"
        }) {
            EXPECTED.put(op, TLSPermissions.VIEW_CERTIFICATES);
        }
        for (String op : new String[] {
            "getTlsKeystore", "setTlsKeystore", "getLocalCertificatesWithKeys", "setLocalCertificates",
            "setTrustedCertificates", "getRemoteCertificates"
        }) {
            EXPECTED.put(op, TLSPermissions.MANAGE_CERTIFICATES);
        }
        for (String op : new String[] {
            "testTcpConnection", "testHttpsConnection", "testWsConnection", "cacheWsdlFromUrl", "getDefinition"
        }) {
            EXPECTED.put(op, TLSPermissions.TEST_TLS_CONNECTIONS);
        }
    }

    private static Map<String, String> operationsByName() {
        Map<String, String> permissionByOperation = new HashMap<>();
        for (Method method : TLSServletInterface.class.getMethods()) {
            MirthOperation operation = method.getAnnotation(MirthOperation.class);
            if (operation != null) {
                permissionByOperation.put(operation.name(), operation.permission());
            }
        }
        return permissionByOperation;
    }

    @Test
    void everyOperationHasExpectedPermission() {
        assertEquals(EXPECTED, operationsByName());
    }

    @Test
    void isWsdlCachedIsRemoved() {
        assertFalse(operationsByName().containsKey("isWsdlCached"));
    }

    @Test
    void registeredPermissionsListTheSameOperations() {
        ExtensionPermission[] registered = new TLSServicePlugin().getExtensionPermissions();

        Map<String, Set<String>> operationsByPermission = new HashMap<>();
        for (ExtensionPermission permission : registered) {
            assertEquals(TLSPluginConstants.PLUGIN_POINTNAME, permission.getExtensionName());
            operationsByPermission.put(permission.getDisplayName(),
                new TreeSet<>(Arrays.asList(permission.getOperationNames())));
        }

        Map<String, Set<String>> expected = EXPECTED.entrySet().stream().collect(Collectors.groupingBy(
            Map.Entry::getValue,
            Collectors.mapping(Map.Entry::getKey, Collectors.toCollection(TreeSet::new))
        ));

        assertEquals(expected, operationsByPermission);
        assertTrue(operationsByPermission.keySet().containsAll(Set.of(
            TLSPermissions.VIEW_CERTIFICATES,
            TLSPermissions.MANAGE_CERTIFICATES,
            TLSPermissions.TEST_TLS_CONNECTIONS
        )));
    }
}
