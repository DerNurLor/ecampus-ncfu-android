package ru.ncfu.campus.core;

import java.io.IOException;
import java.net.InetAddress;
import java.net.Socket;
import java.security.KeyManagementException;
import java.security.NoSuchAlgorithmException;
import javax.net.ssl.SSLSocket;
import javax.net.ssl.SSLSocketFactory;

/** Restricts one connection attempt to a protocol accepted by older eCampus edges. */
final class ProtocolSocketFactory extends SSLSocketFactory {
    private final SSLSocketFactory delegate;
    private final String protocol;

    ProtocolSocketFactory(String protocol) throws NoSuchAlgorithmException, KeyManagementException {
        this.protocol = protocol;
        this.delegate = (SSLSocketFactory) SSLSocketFactory.getDefault();
    }

    private Socket configure(Socket socket) {
        if (socket instanceof SSLSocket) ((SSLSocket) socket).setEnabledProtocols(new String[] { protocol });
        return socket;
    }
    @Override public String[] getDefaultCipherSuites() { return delegate.getDefaultCipherSuites(); }
    @Override public String[] getSupportedCipherSuites() { return delegate.getSupportedCipherSuites(); }
    @Override public Socket createSocket(Socket s, String host, int port, boolean autoClose) throws IOException { return configure(delegate.createSocket(s, host, port, autoClose)); }
    @Override public Socket createSocket(String host, int port) throws IOException { return configure(delegate.createSocket(host, port)); }
    @Override public Socket createSocket(String host, int port, InetAddress local, int localPort) throws IOException { return configure(delegate.createSocket(host, port, local, localPort)); }
    @Override public Socket createSocket(InetAddress host, int port) throws IOException { return configure(delegate.createSocket(host, port)); }
    @Override public Socket createSocket(InetAddress host, int port, InetAddress local, int localPort) throws IOException { return configure(delegate.createSocket(host, port, local, localPort)); }
}
