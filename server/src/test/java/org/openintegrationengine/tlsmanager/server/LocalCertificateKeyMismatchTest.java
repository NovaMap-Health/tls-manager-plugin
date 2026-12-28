/*
 * SPDX-License-Identifier: MPL-2.0
 */

package org.openintegrationengine.tlsmanager.server;

import com.mirth.connect.server.controllers.ChannelController;
import org.bouncycastle.asn1.x500.X500Name;
import org.bouncycastle.cert.jcajce.JcaX509CertificateConverter;
import org.bouncycastle.cert.jcajce.JcaX509v3CertificateBuilder;
import org.bouncycastle.operator.jcajce.JcaContentSignerBuilder;
import org.junit.jupiter.api.Test;
import org.openintegrationengine.tlsmanager.server.backend.TrustStoreBackend;
import org.openintegrationengine.tlsmanager.shared.models.LocalCertificate;

import java.lang.reflect.Field;
import java.math.BigInteger;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.KeyStore;
import java.security.cert.X509Certificate;
import java.util.Base64;
import java.util.Date;
import java.util.List;

import javax.ws.rs.WebApplicationException;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class LocalCertificateKeyMismatchTest {

    private static final char[] PASSWORD = "password".toCharArray();

    @Test
    void keyThatDoesNotMatchTheCertificateIsRejectedWithoutStoring() throws Exception {
        KeyPair certificateKeys = generateKeyPair();
        KeyPair otherKeys = generateKeyPair();
        X509Certificate certificate = selfSigned(certificateKeys);

        LocalCertificate entry = new LocalCertificate("client");
        entry.setCertificate(certificatePem(certificate));
        entry.setKey(keyPem(otherKeys.getPrivate().getEncoded()));

        TrustStoreBackend backend = backend();
        CertificateService service = serviceWithBackend(backend);

        WebApplicationException error = assertThrows(
            WebApplicationException.class,
            () -> service.setLocalCertificates(List.of(entry))
        );
        assertEquals(400, error.getResponse().getStatus());
        assertTrue(String.valueOf(error.getResponse().getEntity()).contains("\"client\""));
        verify(backend, never()).persist(any());
    }

    @Test
    void keyThatMatchesTheCertificateIsStored() throws Exception {
        KeyPair keys = generateKeyPair();
        X509Certificate certificate = selfSigned(keys);

        LocalCertificate entry = new LocalCertificate("client");
        entry.setCertificate(certificatePem(certificate));
        entry.setKey(keyPem(keys.getPrivate().getEncoded()));

        TrustStoreBackend backend = backend();
        CertificateService service = serviceWithBackend(backend);

        assertDoesNotThrow(() -> service.setLocalCertificates(List.of(entry)));
        verify(backend).persist(any());
    }

    private static TrustStoreBackend backend() {
        TrustStoreBackend backend = mock(TrustStoreBackend.class);
        when(backend.loadPassword()).thenReturn(PASSWORD);
        return backend;
    }

    private static CertificateService serviceWithBackend(TrustStoreBackend backend) throws Exception {
        CertificateService service = new CertificateService(null, mock(ChannelController.class));
        KeyStore externalKeyStore = KeyStore.getInstance("PKCS12");
        externalKeyStore.load(null, null);
        setField(service, "externalKeyStore", externalKeyStore);
        setField(service, "extraKeyStoreBackend", backend);
        return service;
    }

    private static void setField(Object target, String name, Object value) throws Exception {
        Field field = CertificateService.class.getDeclaredField(name);
        field.setAccessible(true);
        field.set(target, value);
    }

    private static KeyPair generateKeyPair() throws Exception {
        KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA");
        generator.initialize(2048);
        return generator.generateKeyPair();
    }

    private static X509Certificate selfSigned(KeyPair keys) throws Exception {
        X500Name name = new X500Name("CN=test-client");
        long now = System.currentTimeMillis();
        var builder = new JcaX509v3CertificateBuilder(
            name,
            BigInteger.valueOf(now),
            new Date(now - 86_400_000L),
            new Date(now + 86_400_000L),
            name,
            keys.getPublic()
        );
        var signer = new JcaContentSignerBuilder("SHA256withRSA").build(keys.getPrivate());
        return new JcaX509CertificateConverter().getCertificate(builder.build(signer));
    }

    private static String certificatePem(X509Certificate certificate) throws Exception {
        return "-----BEGIN CERTIFICATE-----\n"
            + Base64.getEncoder().encodeToString(certificate.getEncoded())
            + "\n-----END CERTIFICATE-----\n";
    }

    private static String keyPem(byte[] pkcs8) {
        return "-----BEGIN PRIVATE KEY-----\n"
            + Base64.getEncoder().encodeToString(pkcs8)
            + "\n-----END PRIVATE KEY-----\n";
    }
}
