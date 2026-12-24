package com.tvd12.ezyfoxserver.embedded.test.security;

import com.tvd12.ezyfox.entity.EzyArray;
import com.tvd12.ezyfox.util.EzyEntityArrays;
import com.tvd12.ezyfoxserver.constant.EzyCommand;
import com.tvd12.ezyfoxserver.constant.EzyLoginError;
import com.tvd12.ezyfoxserver.embedded.test.compression.CompressionRawClient;
import com.tvd12.ezyfoxserver.embedded.test.compression.CompressionRawClient.Received;
import com.tvd12.test.assertion.Asserts;
import org.testng.annotations.Test;

import javax.net.ssl.SSLContext;
import javax.net.ssl.SSLSocket;
import javax.net.ssl.TrustManager;
import javax.net.ssl.X509TrustManager;

import java.io.IOException;
import java.io.InputStream;
import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.net.SocketException;
import java.net.SocketTimeoutException;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.security.cert.X509Certificate;
import java.util.UUID;

import static com.tvd12.ezyfoxserver.embedded.test.security.SecurityTestServer.HOST;
import static com.tvd12.ezyfoxserver.embedded.test.security.SecurityTestServer.ZONE_NAME;

public class EzySecurityIntegrationTest {

    private static final String ALLOWED_ORIGIN = "https://game.example.com";

    @Test
    public void repeatedHandshakeIgnoredTest() throws Exception {
        try (SecurityTestServer server = SecurityTestServer.builder().build();
             CompressionRawClient client = new CompressionRawClient(HOST, server.getSocketPort())
        ) {
            // given
            Received handshake = client.handshake(false, false);
            long sessionId = client.getSessionId();
            String token = client.getToken();

            // when
            client.sendTcp(newHandshakeRequest(), false);
            Received login = client.login(ZONE_NAME, "repeated_handshake");

            // then
            Asserts.assertEquals(handshake.command(), EzyCommand.HANDSHAKE.getId());
            Asserts.assertEquals(login.command(), EzyCommand.LOGIN.getId());
            Asserts.assertEquals(client.getSessionId(), sessionId);
            Asserts.assertEquals(client.getToken(), token);
        }
    }

    @Test
    public void repeatedLoginRejectedTest() throws Exception {
        try (SecurityTestServer server = SecurityTestServer.builder().build();
             CompressionRawClient client = new CompressionRawClient(HOST, server.getSocketPort())
        ) {
            // given
            client.handshake(false, false);
            Received firstLogin = client.login(ZONE_NAME, "first_user");

            // when
            Received secondLogin = client.login(ZONE_NAME, "second_user");

            // then
            Asserts.assertEquals(firstLogin.command(), EzyCommand.LOGIN.getId());
            Asserts.assertEquals(secondLogin.command(), EzyCommand.LOGIN_ERROR.getId());
            Asserts.assertEquals(
                secondLogin.params().get(0, int.class),
                EzyLoginError.ALREADY_LOGIN.getId()
            );
        }
    }

    @Test
    public void maxSessionsCloseSocketTest() throws Exception {
        try (SecurityTestServer server = SecurityTestServer.builder()
                .maxSessions(1)
                .build();
             CompressionRawClient client = new CompressionRawClient(HOST, server.getSocketPort());
             Socket rejected = new Socket(HOST, server.getSocketPort())
        ) {
            // given
            client.handshake(false, false);

            // when
            boolean closed = isClosedByServer(rejected, 5000);

            // then
            Asserts.assertTrue(closed);
            Asserts.assertEquals(
                client.login(ZONE_NAME, "max_sessions").command(),
                EzyCommand.LOGIN.getId()
            );
        }
    }

    @Test
    public void ipConnectionLimitTcpTest() throws Exception {
        try (SecurityTestServer server = SecurityTestServer.builder()
                .maxConnectionsPerIp(1)
                .build()
        ) {
            // given
            CompressionRawClient first = new CompressionRawClient(HOST, server.getSocketPort());
            first.handshake(false, false);

            // when
            boolean secondClosed;
            try (Socket second = new Socket(HOST, server.getSocketPort())) {
                secondClosed = isClosedByServer(second, 5000);
            }
            first.close();
            boolean acceptedAfterRelease = handshakeWithinMillis(server.getSocketPort(), 5000);

            // then
            Asserts.assertTrue(secondClosed);
            Asserts.assertTrue(acceptedAfterRelease);
        }
    }

    @Test
    public void ipConnectionLimitIgnoredIpTest() throws Exception {
        try (SecurityTestServer server = SecurityTestServer.builder()
                .maxConnectionsPerIp(1)
                .ignoredIp(HOST)
                .build();
             CompressionRawClient first = new CompressionRawClient(HOST, server.getSocketPort());
             CompressionRawClient second = new CompressionRawClient(HOST, server.getSocketPort());
             CompressionRawClient third = new CompressionRawClient(HOST, server.getSocketPort())
        ) {
            // when
            Received firstHandshake = first.handshake(false, false);
            Received secondHandshake = second.handshake(false, false);
            Received thirdHandshake = third.handshake(false, false);

            // then
            Asserts.assertEquals(firstHandshake.command(), EzyCommand.HANDSHAKE.getId());
            Asserts.assertEquals(secondHandshake.command(), EzyCommand.HANDSHAKE.getId());
            Asserts.assertEquals(thirdHandshake.command(), EzyCommand.HANDSHAKE.getId());
        }
    }

    @Test
    public void maxNewConnectionsPerSecondTest() throws Exception {
        try (SecurityTestServer server = SecurityTestServer.builder()
                .maxNewConnectionsPerSecond(2)
                .build();
             CompressionRawClient first = new CompressionRawClient(HOST, server.getSocketPort());
             CompressionRawClient second = new CompressionRawClient(HOST, server.getSocketPort())
        ) {
            // given
            first.handshake(false, false);
            second.handshake(false, false);

            // when
            boolean thirdClosed;
            try (Socket third = new Socket(HOST, server.getSocketPort())) {
                thirdClosed = isClosedByServer(third, 5000);
            }
            Thread.sleep(1100);
            boolean acceptedNextSecond = handshakeWithinMillis(server.getSocketPort(), 5000);

            // then
            Asserts.assertTrue(thirdClosed);
            Asserts.assertTrue(acceptedNextSecond);
        }
    }

    @Test
    public void sameUserLoginFromTwoSessionsTest() throws Exception {
        try (SecurityTestServer server = SecurityTestServer.builder().build();
             CompressionRawClient first = new CompressionRawClient(HOST, server.getSocketPort());
             CompressionRawClient second = new CompressionRawClient(HOST, server.getSocketPort())
        ) {
            // given
            first.handshake(false, false);
            second.handshake(false, false);

            // when
            Received firstLogin = first.login(ZONE_NAME, "same_user");
            Received secondLogin = second.login(ZONE_NAME, "same_user");

            // then
            Asserts.assertEquals(firstLogin.command(), EzyCommand.LOGIN.getId());
            Asserts.assertEquals(secondLogin.command(), EzyCommand.LOGIN.getId());
            Asserts.assertEquals(
                first.echo(server.getPluginId(), "first", false, false).echoPayload(),
                "first"
            );
            Asserts.assertEquals(
                second.echo(server.getPluginId(), "second", false, false).echoPayload(),
                "second"
            );
        }
    }

    @Test
    public void webSocketDataFlowWithSecuritySettingsTest() throws Exception {
        try (SecurityTestServer server = SecurityTestServer.builder()
                .websocketActive(true)
                .maxConnectionsPerIp(2)
                .allowedOrigin(ALLOWED_ORIGIN)
                .build();
             RawWebSocketClient client = new RawWebSocketClient(HOST, server.getWebsocketPort())
        ) {
            // given
            int status = client.upgrade(HOST, server.getWebsocketPort(), ALLOWED_ORIGIN);

            // when
            client.sendText(newWsHandshakeRequest());
            String handshake = client.readText();
            client.sendText(
                "[" + EzyCommand.LOGIN.getId() + ",[\"" + ZONE_NAME
                    + "\",\"ws_user\",\"123456\",null]]"
            );
            String login = client.readText();
            client.sendText(
                "[" + EzyCommand.PLUGIN_REQUEST.getId() + ",[" + server.getPluginId()
                    + ",[false,false,\"hello-ws\"]]]"
            );
            String echo = client.readText();

            // then
            Asserts.assertEquals(status, 101);
            Asserts.assertTrue(handshake.startsWith("[" + EzyCommand.HANDSHAKE.getId() + ","));
            Asserts.assertTrue(login.startsWith("[" + EzyCommand.LOGIN.getId() + ","));
            Asserts.assertTrue(echo.startsWith("[" + EzyCommand.PLUGIN_REQUEST.getId() + ","));
            Asserts.assertTrue(echo.contains("hello-ws"));
        }
    }

    @Test
    public void ipConnectionLimitWebSocketTest() throws Exception {
        try (SecurityTestServer server = SecurityTestServer.builder()
                .websocketActive(true)
                .maxConnectionsPerIp(1)
                .build();
             RawWebSocketClient first = new RawWebSocketClient(HOST, server.getWebsocketPort());
             RawWebSocketClient second = new RawWebSocketClient(HOST, server.getWebsocketPort())
        ) {
            // given
            int firstStatus = first.upgrade(HOST, server.getWebsocketPort(), null);
            first.sendText(newWsHandshakeRequest());
            String firstHandshake = first.readText();

            // when
            int secondStatus = second.upgrade(HOST, server.getWebsocketPort(), null);
            int closeCode = second.readCloseCode();

            // then
            Asserts.assertEquals(firstStatus, 101);
            Asserts.assertTrue(firstHandshake.startsWith("[" + EzyCommand.HANDSHAKE.getId() + ","));
            Asserts.assertEquals(secondStatus, 101);
            Asserts.assertEquals(closeCode, 1008);
        }
    }

    @Test
    public void webSocketOriginTest() throws Exception {
        try (SecurityTestServer server = SecurityTestServer.builder()
                .websocketActive(true)
                .allowedOrigin(ALLOWED_ORIGIN)
                .build()
        ) {
            int port = server.getWebsocketPort();

            // when
            int rejectedStatus = upgradeStatus(port, "https://evil.example.com");
            int allowedStatus = upgradeStatus(port, ALLOWED_ORIGIN.toUpperCase() + "/");
            int noOriginStatus = upgradeStatus(port, null);

            // then
            Asserts.assertEquals(rejectedStatus, 403);
            Asserts.assertEquals(allowedStatus, 101);
            Asserts.assertEquals(noOriginStatus, 101);
        }
    }

    @Test
    public void webSocketAllowAllOriginsByDefaultTest() throws Exception {
        try (SecurityTestServer server = SecurityTestServer.builder()
                .websocketActive(true)
                .build()
        ) {
            // when
            int status = upgradeStatus(server.getWebsocketPort(), "https://any.example.com");

            // then
            Asserts.assertEquals(status, 101);
        }
    }

    @Test
    public void silentTlsClientClosedTest() throws Exception {
        try (SecurityTestServer server = SecurityTestServer.builder()
                .tlsActive()
                .sslHandshakeTimeout(1000)
                .build();
             Socket silent = new Socket(HOST, server.getSocketPort())
        ) {
            // given
            long startTime = System.currentTimeMillis();

            // when
            boolean closed = isClosedByServer(silent, 15000);
            long elapsedTime = System.currentTimeMillis() - startTime;

            // then
            Asserts.assertTrue(closed);
            Asserts.assertTrue(elapsedTime >= 1000);
            Asserts.assertTrue(elapsedTime < 15000);
        }
    }

    @Test
    public void tlsClientHandshakeTest() throws Exception {
        try (SecurityTestServer server = SecurityTestServer.builder()
                .tlsActive()
                .sslHandshakeTimeout(5000)
                .build()
        ) {
            // given
            SSLSocket sslSocket = (SSLSocket) newTrustAllSslContext()
                .getSocketFactory()
                .createSocket(HOST, server.getSocketPort());
            sslSocket.startHandshake();

            // when
            try (CompressionRawClient client = new CompressionRawClient(HOST, sslSocket)) {
                Received handshake = client.handshake(false, false);
                Received login = client.login(ZONE_NAME, "tls_user");
                Received echo = client.echo(server.getPluginId(), "hello-tls", false, false);

                // then
                Asserts.assertEquals(handshake.command(), EzyCommand.HANDSHAKE.getId());
                Asserts.assertEquals(login.command(), EzyCommand.LOGIN.getId());
                Asserts.assertEquals(echo.command(), EzyCommand.PLUGIN_REQUEST.getId());
                Asserts.assertEquals(echo.echoPayload(), "hello-tls");
            }
        }
    }

    @Test
    public void udpHandshakeInvalidTokenTest() throws Exception {
        try (SecurityTestServer server = SecurityTestServer.builder().build();
             CompressionRawClient client = new CompressionRawClient(HOST, server.getSocketPort());
             DatagramSocket attacker = new DatagramSocket()
        ) {
            // given
            client.handshake(false, false);
            client.login(ZONE_NAME, "udp_user");
            attacker.setSoTimeout(1500);
            attacker.connect(new InetSocketAddress(HOST, server.getUdpPort()));
            byte[] packet = newUdpHandshakePacket(client.getSessionId(), "invalid-token");

            // when
            attacker.send(new DatagramPacket(packet, packet.length));
            boolean responded = receivedUdpResponse(attacker);
            client.udpHandshake(server.getUdpPort());
            Received echo = client.udpEcho(server.getPluginId(), "hello-udp", false);

            // then
            Asserts.assertFalse(responded);
            Asserts.assertEquals(echo.echoPayload(), "hello-udp");
        }
    }

    private static EzyArray newHandshakeRequest() {
        return EzyEntityArrays.newArray(
            EzyCommand.HANDSHAKE.getId(),
            EzyEntityArrays.newArray(
                UUID.randomUUID().toString(),
                null,
                "JAVA",
                "1.0.0",
                false,
                "",
                null,
                false
            )
        );
    }

    private static String newWsHandshakeRequest() {
        return "[" + EzyCommand.HANDSHAKE.getId() + ",[\"" + UUID.randomUUID()
            + "\",null,\"JAVA\",\"1.0.0\",false,\"\"]]";
    }

    private static byte[] newUdpHandshakePacket(long sessionId, String token) {
        byte[] tokenBytes = token.getBytes(StandardCharsets.UTF_8);
        ByteBuffer content = ByteBuffer.allocate(8 + 2 + tokenBytes.length);
        content.putLong(sessionId);
        content.putShort((short) tokenBytes.length);
        content.put(tokenBytes);
        ByteBuffer buffer = ByteBuffer.allocate(1 + 2 + content.capacity());
        buffer.put((byte) (1 << 5));
        buffer.putShort((short) content.capacity());
        buffer.put(content.array());
        return buffer.array();
    }

    private static boolean receivedUdpResponse(DatagramSocket socket) throws IOException {
        byte[] buffer = new byte[1024];
        try {
            socket.receive(new DatagramPacket(buffer, buffer.length));
            return true;
        } catch (SocketTimeoutException e) {
            return false;
        }
    }

    private static int upgradeStatus(int port, String origin) throws IOException {
        try (RawWebSocketClient client = new RawWebSocketClient(HOST, port)) {
            return client.upgrade(HOST, port, origin);
        }
    }

    private static boolean handshakeWithinMillis(int port, long timeout) throws Exception {
        long endTime = System.currentTimeMillis() + timeout;
        while (System.currentTimeMillis() < endTime) {
            try (CompressionRawClient client = new CompressionRawClient(HOST, port)) {
                client.handshake(false, false);
                return true;
            } catch (IOException e) {
                Thread.sleep(100);
            }
        }
        return false;
    }

    private static SSLContext newTrustAllSslContext() throws Exception {
        TrustManager trustAll = new X509TrustManager() {
            @Override
            public void checkClientTrusted(X509Certificate[] chain, String authType) {}

            @Override
            public void checkServerTrusted(X509Certificate[] chain, String authType) {}

            @Override
            public X509Certificate[] getAcceptedIssuers() {
                return new X509Certificate[0];
            }
        };
        SSLContext sslContext = SSLContext.getInstance("TLS");
        sslContext.init(null, new TrustManager[] {trustAll}, new SecureRandom());
        return sslContext;
    }

    private static boolean isClosedByServer(Socket socket, int timeout) throws IOException {
        socket.setSoTimeout(timeout);
        InputStream input = socket.getInputStream();
        try {
            return input.read() < 0;
        } catch (SocketTimeoutException e) {
            return false;
        } catch (SocketException e) {
            return true;
        }
    }
}
