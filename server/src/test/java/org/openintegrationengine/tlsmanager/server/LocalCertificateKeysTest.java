/*
 * SPDX-License-Identifier: MPL-2.0
 * Copyright (c) 2025 NovaMap Health Limited <https://novamap.health>
 */

package org.openintegrationengine.tlsmanager.server;

import com.mirth.connect.server.controllers.ChannelController;
import org.bouncycastle.asn1.x500.X500Name;
import org.bouncycastle.cert.X509v3CertificateBuilder;
import org.bouncycastle.cert.jcajce.JcaX509CertificateConverter;
import org.bouncycastle.cert.jcajce.JcaX509v3CertificateBuilder;
import org.bouncycastle.operator.jcajce.JcaContentSignerBuilder;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.openintegrationengine.tlsmanager.server.backend.TrustStoreBackend;
import org.openintegrationengine.tlsmanager.shared.models.LocalCertificate;
import org.openintegrationengine.tlsmanager.shared.models.TrustedCertificate;

import javax.ws.rs.WebApplicationException;
import java.lang.reflect.Field;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.math.BigInteger;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.KeyStore;
import java.security.PrivateKey;
import java.security.cert.Certificate;
import java.security.cert.X509Certificate;
import java.util.Date;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Keeps private keys out of the default local-certificate list, keeps the keyed variant intact,
 * and resolves the key for a local-certificate write.
 */
class LocalCertificateKeysTest {

    private static final char[] PASSWORD = "changeit".toCharArray();
    private static final String ALIAS = "client";

    private CertificateService service;
    private KeyPair pair;
    private X509Certificate cert;

    @BeforeEach
    void setUp() throws Exception {
        KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA");
        generator.initialize(2048);
        pair = generator.generateKeyPair();
        cert = selfSigned(pair);

        KeyStore keystore = KeyStore.getInstance("PKCS12");
        keystore.load(null, PASSWORD);
        keystore.setKeyEntry(ALIAS, pair.getPrivate(), PASSWORD, new Certificate[]{cert});

        service = new CertificateService(Mockito.mock(ChannelController.class));
        setField("externalKeyStore", keystore);

        TrustStoreBackend backend = Mockito.mock(TrustStoreBackend.class);
        Mockito.when(backend.loadPassword()).thenReturn(PASSWORD);
        setField("extraKeyStoreBackend", backend);
    }

    @Test
    void defaultListOmitsPrivateKeys() {
        List<TrustedCertificate> list = service.getEncodedLocalCertificates();

        assertEquals(1, list.size());
        LocalCertificate entry = (LocalCertificate) list.get(0);
        assertEquals(ALIAS, entry.getAlias());
        assertNotNull(entry.getCertificate());
        assertNull(entry.getKey());
    }

    @Test
    void keyedListIncludesPrivateKey() {
        LocalCertificate entry = (LocalCertificate) service.getEncodedLocalCertificatesWithKeys().get(0);

        assertNotNull(entry.getKey());
        assertTrue(entry.getKey().startsWith("-----BEGIN PRIVATE KEY-----"));
    }

    @Test
    void keylessEntryKeepsStoredKeyWhenCertificateMatches() throws Exception {
        PrivateKey resolved = resolve(keyless(ALIAS, cert));

        assertArrayEquals(pair.getPrivate().getEncoded(), resolved.getEncoded());
    }

    @Test
    void keylessEntryIsRejectedWhenCertificateDiffers() throws Exception {
        X509Certificate other = selfSigned(generateKeyPair());

        WebApplicationException error = assertThrows(WebApplicationException.class,
            () -> resolve(keyless(ALIAS, other)));

        assertEquals(400, error.getResponse().getStatus());
    }

    @Test
    void keylessEntryTakesTheKeyOfARenamedAlias() throws Exception {
        // Renaming sends the same certificate under a new alias with no key. The key is found by public key.
        PrivateKey resolved = resolve(keyless("renamed", cert));

        assertArrayEquals(pair.getPrivate().getEncoded(), resolved.getEncoded());
    }

    @Test
    void keylessEntryIsRejectedForNewAliasWithNoMatchingKey() throws Exception {
        X509Certificate unrelated = selfSigned(generateKeyPair());

        WebApplicationException error = assertThrows(WebApplicationException.class,
            () -> resolve(keyless("unknown", unrelated)));

        assertEquals(400, error.getResponse().getStatus());
    }

    @Test
    void keyedEntryUsesTheSuppliedKey() throws Exception {
        LocalCertificate fromKeyedList = (LocalCertificate) service.getEncodedLocalCertificatesWithKeys().get(0);

        PrivateKey resolved = resolve(fromKeyedList);

        assertArrayEquals(pair.getPrivate().getEncoded(), resolved.getEncoded());
    }

    @Test
    void trustedListOmitsPrivateKeysOfKeyEntries() throws Exception {
        // A .p12 imported as a trust store can hold a key entry. The trusted list must not return its key.
        KeyStore truststore = KeyStore.getInstance("PKCS12");
        truststore.load(null, PASSWORD);
        truststore.setKeyEntry("partner", pair.getPrivate(), PASSWORD, new Certificate[]{cert});
        setField("externalTrustStore", truststore);
        TrustStoreBackend trustBackend = Mockito.mock(TrustStoreBackend.class);
        Mockito.when(trustBackend.loadPassword()).thenReturn(PASSWORD);
        setField("extraTrustStoreBackend", trustBackend);

        List<TrustedCertificate> list = service.getEncodedTrustedCertificates();

        assertEquals(1, list.size());
        assertEquals("partner", list.get(0).getAlias());
        assertNotNull(list.get(0).getCertificate());
        if (list.get(0) instanceof LocalCertificate entry) {
            assertNull(entry.getKey());
        }
    }

    private static LocalCertificate keyless(String alias, X509Certificate certificate) throws Exception {
        LocalCertificate entry = new LocalCertificate(alias);
        entry.setCertificate(encodeCertificate(certificate));
        return entry;
    }

    private static String encodeCertificate(X509Certificate certificate) throws Exception {
        return "-----BEGIN CERTIFICATE-----\n"
            + java.util.Base64.getMimeEncoder(64, "\n".getBytes()).encodeToString(certificate.getEncoded())
            + "\n-----END CERTIFICATE-----\n";
    }

    private PrivateKey resolve(LocalCertificate entry) throws Exception {
        Method method = CertificateService.class.getDeclaredMethod(
            "resolvePrivateKey", LocalCertificate.class, X509Certificate.class, char[].class);
        method.setAccessible(true);
        X509Certificate leaf = entry.getCertificate() == null ? null : cert(entry);
        try {
            return (PrivateKey) method.invoke(service, entry, leaf, PASSWORD);
        } catch (InvocationTargetException e) {
            if (e.getCause() instanceof Exception cause) {
                throw cause;
            }
            throw e;
        }
    }

    private static X509Certificate cert(LocalCertificate entry) throws Exception {
        // Mirrors how setLocalCertificates reads the certificate field: the leaf of the PEM.
        java.security.cert.CertificateFactory factory = java.security.cert.CertificateFactory.getInstance("X.509");
        return (X509Certificate) factory.generateCertificate(
            new java.io.ByteArrayInputStream(entry.getCertificate().getBytes()));
    }

    private void setField(String name, Object value) throws Exception {
        Field field = CertificateService.class.getDeclaredField(name);
        field.setAccessible(true);
        field.set(service, value);
    }

    private static KeyPair generateKeyPair() throws Exception {
        KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA");
        generator.initialize(2048);
        return generator.generateKeyPair();
    }

    private static X509Certificate selfSigned(KeyPair keyPair) throws Exception {
        X500Name name = new X500Name("CN=test");
        Date notBefore = new Date(System.currentTimeMillis() - 60_000L);
        Date notAfter = new Date(System.currentTimeMillis() + 86_400_000L);
        X509v3CertificateBuilder builder = new JcaX509v3CertificateBuilder(
            name, BigInteger.valueOf(System.nanoTime()), notBefore, notAfter, name, keyPair.getPublic());
        return new JcaX509CertificateConverter().getCertificate(
            builder.build(new JcaContentSignerBuilder("SHA256withRSA").build(keyPair.getPrivate())));
    }
}
