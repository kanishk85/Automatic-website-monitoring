package com.webmonitor.service;

import java.io.DataInputStream;
import java.io.EOFException;
import java.io.IOException;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Local SOCKS5 proxy for one Chromium run. Only TCP CONNECT is supported.
 * The socket connects to the vetted IP directly, avoiding a second DNS lookup.
 */
final class BrowserProxy implements AutoCloseable {
    private static final int TIMEOUT_MS = 10_000;
    private final ServerSocket listener;
    private final Set<Socket> sockets = ConcurrentHashMap.newKeySet();
    private boolean closed;

    BrowserProxy() throws IOException {
        listener = new ServerSocket(0, 32, InetAddress.getByName("127.0.0.1"));
        Thread.startVirtualThread(this::acceptConnections);
    }

    String address() {
        return "socks5://127.0.0.1:" + listener.getLocalPort();
    }

    private void acceptConnections() {
        while (!listener.isClosed()) {
            try {
                Socket client = listener.accept();
                if (register(client)) {
                    Thread.startVirtualThread(() -> handle(client));
                }
            } catch (IOException ex) {
                return;
            }
        }
    }

    private void handle(Socket client) {
        try (client) {
            client.setSoTimeout(TIMEOUT_MS);
            DataInputStream input = new DataInputStream(client.getInputStream());
            OutputStream output = client.getOutputStream();
            if (input.readUnsignedByte() != 5) return;
            boolean acceptsNoAuthentication = false;
            int methodCount = input.readUnsignedByte();
            for (int i = 0; i < methodCount; i++) {
                if (input.readUnsignedByte() == 0) acceptsNoAuthentication = true;
            }
            output.write(new byte[]{5, acceptsNoAuthentication ? (byte) 0 : (byte) 0xff});
            if (!acceptsNoAuthentication) return;
            if (input.readUnsignedByte() != 5 || input.readUnsignedByte() != 1 || input.readUnsignedByte() != 0) {
                reply(output, 7);
                return;
            }
            String host = switch (input.readUnsignedByte()) {
                case 1 -> InetAddress.getByAddress(readAddress(input, 4)).getHostAddress();
                case 3 -> new String(readAddress(input, input.readUnsignedByte()), StandardCharsets.US_ASCII);
                case 4 -> InetAddress.getByAddress(readAddress(input, 16)).getHostAddress();
                default -> throw new IOException("Invalid SOCKS address type");
            };
            int port = input.readUnsignedShort();
            if (!PublicDestination.isWebPort(port)) {
                reply(output, 2);
                return;
            }
            Socket upstream;
            try {
                upstream = connect(host, port);
            } catch (IOException ex) {
                reply(output, 2);
                return;
            }
            try (upstream) {
                reply(output, 0);
                Thread.startVirtualThread(() -> relay(client, upstream));
                relay(upstream, client);
            } finally {
                sockets.remove(upstream);
            }
        } catch (IOException ignored) {
            // A rejected or interrupted connection is reported by Chromium if its navigation fails.
        } finally {
            sockets.remove(client);
        }
    }

    private Socket connect(String host, int port) throws IOException {
        if (host.isBlank()) throw new IOException("Missing host");
        for (InetAddress address : PublicDestination.resolve(host)) {
            Socket upstream = new Socket(java.net.Proxy.NO_PROXY);
            if (!register(upstream)) break;
            try {
                upstream.connect(new InetSocketAddress(address, port), TIMEOUT_MS);
                upstream.setSoTimeout(TIMEOUT_MS);
                return upstream;
            } catch (IOException ex) {
                closeSocket(upstream);
                sockets.remove(upstream);
            }
        }
        throw new IOException("Could not connect to public destination");
    }

    private void relay(Socket source, Socket destination) {
        try {
            source.getInputStream().transferTo(destination.getOutputStream());
            destination.shutdownOutput();
        } catch (IOException ex) {
            closeSocket(source);
            closeSocket(destination);
        }
    }

    private synchronized boolean register(Socket socket) {
        if (closed || sockets.size() >= 128) {
            closeSocket(socket);
            return false;
        }
        sockets.add(socket);
        return true;
    }

    private static byte[] readAddress(DataInputStream input, int size) throws IOException {
        byte[] bytes = input.readNBytes(size);
        if (bytes.length != size) throw new EOFException();
        return bytes;
    }

    private static void reply(OutputStream output, int result) throws IOException {
        output.write(new byte[]{5, (byte) result, 0, 1, 0, 0, 0, 0, 0, 0});
    }

    private static void closeSocket(Socket socket) {
        try {
            socket.close();
        } catch (IOException ignored) {
            // A closed socket has no resources left to release here.
        }
    }

    @Override
    public synchronized void close() throws IOException {
        closed = true;
        listener.close();
        sockets.forEach(BrowserProxy::closeSocket);
        sockets.clear();
    }
}
