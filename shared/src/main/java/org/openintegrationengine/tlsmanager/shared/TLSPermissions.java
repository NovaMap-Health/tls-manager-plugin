/*
 * SPDX-License-Identifier: MPL-2.0
 * Copyright (c) 2025 NovaMap Health Limited <https://novamap.health>
 */

package org.openintegrationengine.tlsmanager.shared;

/**
 * Permission names the TLS Manager registers with the engine. Role-Based Access Control stores
 * a grant by its display name, so renaming one of these orphans existing grants.
 */
public final class TLSPermissions {

    /** Lists certificates: aliases, trusted and system certificates. */
    public static final String VIEW_CERTIFICATES = "View TLS Certificates";

    /** Changes the certificate stores, reveals local keys and exports the keystore, and fetches remote certificates. */
    public static final String MANAGE_CERTIFICATES = "Manage TLS Certificates";

    /** Opens connections and reads WSDLs from the engine's network, for developing connectors. */
    public static final String TEST_TLS_CONNECTIONS = "Test TLS Connections";

    private TLSPermissions() {
    }
}
