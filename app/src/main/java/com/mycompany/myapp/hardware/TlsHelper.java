package com.mycompany.myapp.hardware;

import android.content.Context;
import android.os.Build;

import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.InetAddress;
import java.net.Socket;
import java.security.KeyStore;
import java.security.cert.Certificate;
import java.security.cert.CertificateException;
import java.security.cert.CertificateFactory;
import java.security.cert.X509Certificate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import javax.net.ssl.HttpsURLConnection;
import javax.net.ssl.SSLContext;
import javax.net.ssl.SSLSocket;
import javax.net.ssl.SSLSocketFactory;
import javax.net.ssl.TrustManager;
import javax.net.ssl.TrustManagerFactory;
import javax.net.ssl.X509TrustManager;

/**
 * Enables TLS 1.2 and trusts Let's Encrypt ISRG Root X1/X2 certificates alongside
 * the system trust store so Android 6.0 devices can download GitHub release assets
 * and weather data securely over HTTPS.
 */
public final class TlsHelper {

    private static volatile SSLSocketFactory cachedSocketFactory;

    private TlsHelper() {
    }

    public static void configureConnection(Context context, HttpURLConnection conn) {
        if (conn instanceof HttpsURLConnection) {
            SSLSocketFactory factory = getSocketFactory(context);
            if (factory != null) {
                ((HttpsURLConnection) conn).setSSLSocketFactory(factory);
            }
        }
    }

    private static SSLSocketFactory getSocketFactory(Context context) {
        if (cachedSocketFactory != null) {
            return cachedSocketFactory;
        }
        synchronized (TlsHelper.class) {
            if (cachedSocketFactory != null) {
                return cachedSocketFactory;
            }
            try {
                X509TrustManager systemTm = createTrustManager(null);
                KeyStore extraStore = loadBundledRoots(context.getApplicationContext());
                X509TrustManager extraTm = extraStore != null ? createTrustManager(extraStore) : null;

                X509TrustManager compositeTm = new CompositeTrustManager(systemTm, extraTm);
                SSLContext sslContext = SSLContext.getInstance("TLS");
                sslContext.init(null, new TrustManager[]{compositeTm}, null);

                SSLSocketFactory base = sslContext.getSocketFactory();
                cachedSocketFactory = (Build.VERSION.SDK_INT < Build.VERSION_CODES.O)
                        ? new Tls12SocketFactory(base)
                        : base;
            } catch (Throwable ignored) {
                cachedSocketFactory = null;
            }
            return cachedSocketFactory;
        }
    }

    private static KeyStore loadBundledRoots(Context context) {
        try {
            CertificateFactory cf = CertificateFactory.getInstance("X.509");
            KeyStore ks = KeyStore.getInstance(KeyStore.getDefaultType());
            ks.load(null, null);

            String[] certs = {"certs/isrgrootx1.pem", "certs/isrg-root-x2.pem"};
            int idx = 0;
            for (String path : certs) {
                try (InputStream is = context.getAssets().open(path)) {
                    Certificate cert = cf.generateCertificate(is);
                    ks.setCertificateEntry("isrg_" + idx++, cert);
                } catch (Throwable ignored) {
                }
            }
            return idx > 0 ? ks : null;
        } catch (Throwable ignored) {
            return null;
        }
    }

    private static X509TrustManager createTrustManager(KeyStore ks) throws Exception {
        TrustManagerFactory tmf = TrustManagerFactory.getInstance(TrustManagerFactory.getDefaultAlgorithm());
        tmf.init(ks);
        for (TrustManager tm : tmf.getTrustManagers()) {
            if (tm instanceof X509TrustManager) {
                return (X509TrustManager) tm;
            }
        }
        return null;
    }

    private static final class CompositeTrustManager implements X509TrustManager {
        private final X509TrustManager primary;
        private final X509TrustManager secondary;

        CompositeTrustManager(X509TrustManager primary, X509TrustManager secondary) {
            this.primary = primary;
            this.secondary = secondary;
        }

        @Override
        public void checkClientTrusted(X509Certificate[] chain, String authType) throws CertificateException {
            if (primary != null) {
                primary.checkClientTrusted(chain, authType);
            } else if (secondary != null) {
                secondary.checkClientTrusted(chain, authType);
            }
        }

        @Override
        public void checkServerTrusted(X509Certificate[] chain, String authType) throws CertificateException {
            try {
                if (primary != null) {
                    primary.checkServerTrusted(chain, authType);
                    return;
                }
            } catch (CertificateException primaryEx) {
                if (secondary != null) {
                    secondary.checkServerTrusted(chain, authType);
                    return;
                }
                throw primaryEx;
            }
            if (secondary != null) {
                secondary.checkServerTrusted(chain, authType);
            } else {
                throw new CertificateException("No X509TrustManager available");
            }
        }

        @Override
        public X509Certificate[] getAcceptedIssuers() {
            List<X509Certificate> all = new ArrayList<>();
            if (primary != null) {
                all.addAll(Arrays.asList(primary.getAcceptedIssuers()));
            }
            if (secondary != null) {
                all.addAll(Arrays.asList(secondary.getAcceptedIssuers()));
            }
            return all.toArray(new X509Certificate[0]);
        }
    }

    private static final class Tls12SocketFactory extends SSLSocketFactory {
        private static final String[] PROTOCOLS = {"TLSv1.2", "TLSv1.1"};
        private final SSLSocketFactory delegate;

        Tls12SocketFactory(SSLSocketFactory delegate) {
            this.delegate = delegate;
        }

        @Override
        public String[] getDefaultCipherSuites() {
            return delegate.getDefaultCipherSuites();
        }

        @Override
        public String[] getSupportedCipherSuites() {
            return delegate.getSupportedCipherSuites();
        }

        @Override
        public Socket createSocket(Socket s, String host, int port, boolean autoClose) throws IOException {
            return patch(delegate.createSocket(s, host, port, autoClose));
        }

        @Override
        public Socket createSocket(String host, int port) throws IOException {
            return patch(delegate.createSocket(host, port));
        }

        @Override
        public Socket createSocket(String host, int port, InetAddress localHost, int localPort) throws IOException {
            return patch(delegate.createSocket(host, port, localHost, localPort));
        }

        @Override
        public Socket createSocket(InetAddress host, int port) throws IOException {
            return patch(delegate.createSocket(host, port));
        }

        @Override
        public Socket createSocket(InetAddress address, int port, InetAddress localAddress, int localPort) throws IOException {
            return patch(delegate.createSocket(address, port, localAddress, localPort));
        }

        private Socket patch(Socket socket) {
            if (socket instanceof SSLSocket) {
                try {
                    SSLSocket ssl = (SSLSocket) socket;
                    List<String> supported = Arrays.asList(ssl.getSupportedProtocols());
                    List<String> enabled = new ArrayList<>();
                    if (supported.contains("TLSv1.3")) enabled.add("TLSv1.3");
                    for (String p : PROTOCOLS) {
                        if (supported.contains(p)) enabled.add(p);
                    }
                    if (!enabled.isEmpty()) {
                        ssl.setEnabledProtocols(enabled.toArray(new String[0]));
                    }
                } catch (Throwable ignored) {
                }
            }
            return socket;
        }
    }
}
