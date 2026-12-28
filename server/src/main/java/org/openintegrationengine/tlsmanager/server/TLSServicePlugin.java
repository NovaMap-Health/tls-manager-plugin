/*
 * SPDX-License-Identifier: Apache-2.0 OR MPL-2.0
 * Copyright (c) 2021 Kaur Palang
 * Copyright (c) 2025 NovaMap Health Limited <https://novamap.health>
 * Modifications from commit aee95e6c7ddfcb6762e23c3d27ac227a6b2772d4 onward licensed under MPL-2.0
 */

package org.openintegrationengine.tlsmanager.server;

import com.kaurpalang.mirth.annotationsplugin.annotation.MirthServerClass;
import com.mirth.connect.server.controllers.ConfigurationController;
import com.mirth.connect.server.controllers.ExtensionController;
import com.mirth.connect.server.util.TemplateValueReplacer;
import lombok.Getter;
import lombok.extern.slf4j.Slf4j;
import org.openintegrationengine.tlsmanager.server.connectorconfig.TLSHttpConfiguration;
import org.openintegrationengine.tlsmanager.server.connectorconfig.TLSTcpConfiguration;
import org.openintegrationengine.tlsmanager.server.connectorconfig.TLSWebServiceConfiguration;
import com.mirth.connect.client.core.api.util.OperationUtil;
import org.openintegrationengine.tlsmanager.shared.TLSPermissions;
import org.openintegrationengine.tlsmanager.shared.TLSPluginConstants;
import org.openintegrationengine.tlsmanager.shared.servlet.TLSServletInterface;
import com.mirth.connect.model.ExtensionPermission;
import com.mirth.connect.plugins.ServicePlugin;
import com.mirth.connect.server.controllers.ControllerFactory;
import org.openintegrationengine.tlsmanager.shared.SerializationController;
import org.openintegrationengine.tlsmanager.shared.models.TLSPluginConfiguration;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;
import java.util.Properties;

@MirthServerClass
@Slf4j
public class TLSServicePlugin implements ServicePlugin {

    public static final String PLUGIN_POINT_NAME = "TLS Manager Service Plugin";

    @Getter
    private CertificateService certificateService;

    @Getter
    private SocketFactoryService socketFactoryService;

    @Getter
    private WebServiceService webServiceService;

    @Getter
    private HttpRequestService httpRequestService;

    private TLSPluginConfiguration tlsPluginConfiguration;

    @Override
    public void init(Properties properties) {
        var configurationController = ControllerFactory.getFactory().createConfigurationController();
        var channelController = ControllerFactory.getFactory().createChannelController();
        var extensionController = ControllerFactory.getFactory().createExtensionController();

        this.certificateService = new CertificateService(channelController);
        this.socketFactoryService = new SocketFactoryService(
            configurationController,
            certificateService
        );

        this.webServiceService = new WebServiceService(
            socketFactoryService,
            new TemplateValueReplacer()
        );

        this.httpRequestService = new HttpRequestService(socketFactoryService);

        if (extensionController.isExtensionEnabled("HTTP Sender")
            || extensionController.isExtensionEnabled("HTTP Listener")) {
            configurationController.saveProperty(
                "HTTP",
                "httpConfigurationClass",
                TLSHttpConfiguration.class.getCanonicalName()
            );
        }

        if (extensionController.isExtensionEnabled("TCP Sender")
            || extensionController.isExtensionEnabled("TCP Listener")) {
            configurationController.saveProperty(
                "TCP",
                "tcpConfigurationClass",
                TLSTcpConfiguration.class.getCanonicalName()
            );
        }

        if (extensionController.isExtensionEnabled("Web Service Sender")
            || extensionController.isExtensionEnabled("Web Service Listener")) {
            configurationController.saveProperty(
                "WS",
                "wsConfigurationClass",
                TLSWebServiceConfiguration.class.getCanonicalName()
            );
        }

        SerializationController.registerSerializableClasses();

        tlsPluginConfiguration = TLSPluginConfiguration.fromEnv();

        if (!tlsPluginConfiguration.disableUI()) {
            installWar(configurationController);
        }
    }

    @Override
    public void update(Properties properties) {
        // We don't need to do anything here.
    }

    @Override
    public Properties getDefaultProperties() {
        var defaultProperties = new Properties();
        defaultProperties.setProperty(TLSPluginConstants.PROPERTY_TRUST_BACKEND, "database");

        return defaultProperties;
    }

    @Override
    public ExtensionPermission[] getExtensionPermissions() {
        return new ExtensionPermission[]{
            new ExtensionPermission(
                TLSPluginConstants.PLUGIN_POINTNAME,
                TLSPermissions.VIEW_CERTIFICATES,
                "Allows listing of the certificates in the TLS Manager's stores: certificate aliases, trusted and system certificates, and local certificates without their private keys.",
                OperationUtil.getOperationNamesForPermission(TLSPermissions.VIEW_CERTIFICATES, TLSServletInterface.class),
                new String[]{ "settings_TLS Manager/doRefresh" }
            ),
            new ExtensionPermission(
                TLSPluginConstants.PLUGIN_POINTNAME,
                TLSPermissions.MANAGE_CERTIFICATES,
                "Changes the TLS Manager's certificate stores, reveals local private keys, and fetches certificates from remote servers.",
                OperationUtil.getOperationNamesForPermission(TLSPermissions.MANAGE_CERTIFICATES, TLSServletInterface.class),
                new String[]{ "settings_TLS Manager/doSave" }
            ),
            new ExtensionPermission(
                TLSPluginConstants.PLUGIN_POINTNAME,
                TLSPermissions.TEST_TLS_CONNECTIONS,
                "Opens test connections from the engine to any host and port, optionally presenting a local client certificate, and reads WSDLs from URLs. Intended for developing connectors.",
                OperationUtil.getOperationNamesForPermission(TLSPermissions.TEST_TLS_CONNECTIONS, TLSServletInterface.class),
                new String[0]
            )
        };
    }

    @Override
    public Map<String, Object> getObjectsForSwaggerExamples() {
        return new HashMap<>();
    }

    @Override
    public String getPluginPointName() {
        return PLUGIN_POINT_NAME;
    }

    @Override
    public void start() {
        this.certificateService.init(tlsPluginConfiguration);
        this.httpRequestService.start();
    }

    @Override
    public void stop() {
        if (httpRequestService != null) httpRequestService.close();
    }

    public static TLSServicePlugin getPluginInstance() {
        var servicePlugin = ControllerFactory.getFactory()
            .createExtensionController()
            .getServicePlugins()
            .get(PLUGIN_POINT_NAME);

        if (servicePlugin instanceof TLSServicePlugin tlsServicePlugin) {
            return tlsServicePlugin;
        } else {
            // well we shouldn't really get here
            var ex = new RuntimeException(
                "Plugin pointname '%s' does not point to an instance of %s class".formatted(
                    PLUGIN_POINT_NAME,
                    TLSServicePlugin.class.getCanonicalName()
                )
            );

            log.error("Error fetching plugin instance", ex);
            throw ex;
        }
    }

    private void installWar(ConfigurationController configurationController) {
        var webappsPath = Path.of(configurationController.getBaseDir(), "webapps");
        var warPath = Path.of(webappsPath.toString(), "tls-manager.war");

        if (!webappsPath.toFile().exists()) {
            log.debug("Webapps directory does not exist. Creating...");
            if (!webappsPath.toFile().mkdirs()) {
                throw new IllegalStateException("Failed to create webapps directory at " + webappsPath);
            }
        }

        var warFile = warPath.toFile();

        if (warFile.exists()) {
            log.debug("TLS Manager WAR already exists at {}. Deleting...", warPath);
            if (!warFile.delete()) {
                throw new IllegalStateException("Failed to delete TLS Manager WAR at " + warPath);
            }
        }

        var pluginDirectoryPath = Path.of(ExtensionController.getExtensionsPath(), "tls-manager", "tls-manager.war");

        log.debug("Copying TLS Manager WAR from {} to {}", pluginDirectoryPath, warPath);
        try {
            Files.copy(pluginDirectoryPath, warPath);
            log.debug("TLS Manager WAR copied successfully");
        } catch (IOException e) {
            throw new RuntimeException(
                "Failed to copy TLS Manager WAR from %s to %s".formatted(pluginDirectoryPath, warPath),
                e
            );
        }
    }
}
