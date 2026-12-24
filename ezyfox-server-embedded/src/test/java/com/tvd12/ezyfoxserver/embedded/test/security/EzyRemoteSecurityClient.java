package com.tvd12.ezyfoxserver.embedded.test.security;

import com.tvd12.ezyfox.entity.EzyArray;
import com.tvd12.ezyfox.util.EzyEntityArrays;
import com.tvd12.ezyfoxserver.constant.EzyCommand;
import com.tvd12.ezyfoxserver.constant.EzyLoginError;
import com.tvd12.ezyfoxserver.embedded.test.compression.CompressionRawClient;
import com.tvd12.ezyfoxserver.embedded.test.compression.CompressionRawClient.Received;

import javax.net.ssl.SSLParameters;
import javax.net.ssl.SSLSocket;
import javax.net.ssl.SSLSocketFactory;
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
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public class EzyRemoteSecurityClient {

    private final String host;
    private final int plainPort;
    private final int securityPort;
    private final int securityUdpPort;
    private final int securityWsPort;
    private final int maxConnectionsPerIp;
    private final List<String> failures = new ArrayList<>();

    private static final String ZONE_NAME = "test";
    private static final String ALLOWED_ORIGIN = "https://game.example.com";
    private static final int SSL_HANDSHAKE_TIMEOUT = 2000;
    private static final int SESSION_MAX_WAITING_TIME = 15000;

    public EzyRemoteSecurityClient(String[] args) {
        this.host = args.length > 0 ? args[0] : "stackask.com";
        this.plainPort = args.length > 1 ? Integer.parseInt(args[1]) : 3105;
        this.securityPort = args.length > 2 ? Integer.parseInt(args[2]) : 3109;
        this.securityUdpPort = args.length > 3 ? Integer.parseInt(args[3]) : 3110;
        this.securityWsPort = args.length > 4 ? Integer.parseInt(args[4]) : 3209;
        this.maxConnectionsPerIp = args.length > 5 ? Integer.parseInt(args[5]) : 3;
    }

    public static void main(String[] args) throws Exception {
        System.setProperty("com.sun.security.enableAIAcaIssuers", "true");
        int exitCode = new EzyRemoteSecurityClient(args).run();
        System.exit(exitCode);
    }

    private int run() throws Exception {
        runCase("1. repeated handshake / login, port " + plainPort, this::testRepeatedHandshakeAndLogin);
        runCase("2. same user from two sessions, port " + plainPort, this::testSameUserTwoSessions);
        runCase("3. tls client login, port " + securityPort, this::testTlsLogin);
        runCase("4. silent tls client, port " + securityPort, this::testSilentTlsClient);
        runCase("5. websocket origin, port " + securityWsPort, this::testWebSocketOrigin);
        runCase("6. ip connection limit, ports " + securityWsPort + "/" + securityPort, this::testIpConnectionLimit);
        runCase("7. udp handshake token, port " + securityUdpPort, this::testUdpHandshake);
        System.out.println();
        if (failures.isEmpty()) {
            System.out.println("ALL CASES PASSED");
            return 0;
        }
        System.out.println("FAILED CASES:");
        failures.forEach(it -> System.out.println("  - " + it));
        return 1;
    }

    private void testRepeatedHandshakeAndLogin() throws Exception {
        try (CompressionRawClient client = new CompressionRawClient(host, plainPort)) {
            client.handshake(false, false);
            long sessionId = client.getSessionId();
            client.sendTcp(newHandshakeRequest(), false);
            Received login = client.login(ZONE_NAME, "sec_repeated");
            check("repeated handshake ignored, next response is login", login.command() == EzyCommand.LOGIN.getId(), login.toString());
            check("session id unchanged", client.getSessionId() == sessionId, "session id: " + client.getSessionId());
            Received secondLogin = client.login(ZONE_NAME, "sec_repeated_2");
            check(
                "repeated login rejected with ALREADY_LOGIN",
                secondLogin.command() == EzyCommand.LOGIN_ERROR.getId()
                    && secondLogin.params().get(0, int.class) == EzyLoginError.ALREADY_LOGIN.getId(),
                secondLogin.toString()
            );
        }
    }

    private void testSameUserTwoSessions() throws Exception {
        try (CompressionRawClient first = new CompressionRawClient(host, plainPort);
             CompressionRawClient second = new CompressionRawClient(host, plainPort)
        ) {
            first.handshake(false, false);
            second.handshake(false, false);
            Received firstLogin = first.login(ZONE_NAME, "sec_same_user");
            Received secondLogin = second.login(ZONE_NAME, "sec_same_user");
            check("first session login", firstLogin.command() == EzyCommand.LOGIN.getId(), firstLogin.toString());
            check("second session login", secondLogin.command() == EzyCommand.LOGIN.getId(), secondLogin.toString());
        }
    }

    private void testTlsLogin() throws Exception {
        try (CompressionRawClient client = newTlsClient()) {
            Received handshake = client.handshake(false, false);
            Received login = client.login(ZONE_NAME, "sec_tls_user");
            check("tls + ezyfox handshake", handshake.command() == EzyCommand.HANDSHAKE.getId(), handshake.toString());
            check("tls login", login.command() == EzyCommand.LOGIN.getId(), login.toString());
        }
        waitIpReleased();
    }

    private void testSilentTlsClient() throws Exception {
        try (Socket silent = new Socket(host, securityPort)) {
            long startTime = System.currentTimeMillis();
            boolean closed = isClosedByServer(silent, SESSION_MAX_WAITING_TIME + 5000);
            long elapsedTime = System.currentTimeMillis() - startTime;
            info("closed after " + elapsedTime + " ms");
            check("silent tls client closed by server", closed, "not closed");
            check(
                "closed by ssl-handshake-timeout, before session-max-waiting-time",
                elapsedTime >= SSL_HANDSHAKE_TIMEOUT - 500 && elapsedTime < SESSION_MAX_WAITING_TIME - 5000,
                "elapsed: " + elapsedTime
            );
        }
        waitIpReleased();
    }

    private void testWebSocketOrigin() throws Exception {
        check("evil origin rejected with 403", upgradeStatus("https://evil.example.com") == 403, "");
        try (RawWebSocketClient client = new RawWebSocketClient(host, securityWsPort)) {
            int status = client.upgrade(host, securityWsPort, ALLOWED_ORIGIN.toUpperCase() + "/");
            client.sendText(newWsHandshakeRequest());
            String handshake = client.readText();
            check("allowed origin accepted with 101", status == 101, "status: " + status);
            check(
                "allowed origin can handshake",
                handshake.startsWith("[" + EzyCommand.HANDSHAKE.getId() + ","),
                handshake
            );
        }
        check("request without origin accepted", upgradeStatus(null) == 101, "");
        waitIpReleased();
    }

    private void testIpConnectionLimit() throws Exception {
        List<RawWebSocketClient> clients = new ArrayList<>();
        try {
            for (int i = 0; i < maxConnectionsPerIp; ++i) {
                RawWebSocketClient client = new RawWebSocketClient(host, securityWsPort);
                clients.add(client);
                client.upgrade(host, securityWsPort, ALLOWED_ORIGIN);
                client.sendText(newWsHandshakeRequest());
                client.readText();
            }
            info(maxConnectionsPerIp + " websocket connections handshaked");
            try (RawWebSocketClient extra = new RawWebSocketClient(host, securityWsPort)) {
                int status = extra.upgrade(host, securityWsPort, ALLOWED_ORIGIN);
                int closeCode = extra.readCloseCode();
                check("extra websocket closed with 1008", status == 101 && closeCode == 1008, "status: " + status + ", close code: " + closeCode);
            }
            try (Socket extraTcp = new Socket(host, securityPort)) {
                long startTime = System.currentTimeMillis();
                boolean closed = isClosedByServer(extraTcp, 1500);
                check(
                    "extra tcp connection closed immediately",
                    closed,
                    "elapsed: " + (System.currentTimeMillis() - startTime)
                );
            }
        } finally {
            for (RawWebSocketClient client : clients) {
                client.close();
            }
        }
        check("connection accepted again after release", waitIpReleased(), "still rejected");
    }

    private void testUdpHandshake() throws Exception {
        try (CompressionRawClient client = newTlsClient();
             DatagramSocket attacker = new DatagramSocket()
        ) {
            client.handshake(false, false);
            client.login(ZONE_NAME, "sec_udp_user");
            attacker.setSoTimeout(2000);
            attacker.connect(new InetSocketAddress(host, securityUdpPort));
            byte[] packet = newUdpHandshakePacket(client.getSessionId(), "invalid-token");
            attacker.send(new DatagramPacket(packet, packet.length));
            check("invalid udp token gets no response", !receivedUdpResponse(attacker), "server responded");
            try {
                client.udpHandshake(securityUdpPort);
                check("valid udp handshake gets 200", true, "");
            } catch (Exception e) {
                check("valid udp handshake gets 200", false, e.toString());
            }
        }
        waitIpReleased();
    }

    private CompressionRawClient newTlsClient() throws IOException {
        SSLSocket socket = (SSLSocket) SSLSocketFactory.getDefault().createSocket(host, securityPort);
        SSLParameters parameters = socket.getSSLParameters();
        parameters.setEndpointIdentificationAlgorithm("HTTPS");
        socket.setSSLParameters(parameters);
        socket.startHandshake();
        return new CompressionRawClient(host, socket);
    }

    private boolean waitIpReleased() throws Exception {
        long endTime = System.currentTimeMillis() + 10000;
        while (System.currentTimeMillis() < endTime) {
            try (RawWebSocketClient client = new RawWebSocketClient(host, securityWsPort)) {
                if (client.upgrade(host, securityWsPort, ALLOWED_ORIGIN) == 101) {
                    client.sendText(newWsHandshakeRequest());
                    client.readText();
                    return true;
                }
            } catch (IOException e) {
                Thread.sleep(300);
            }
        }
        return false;
    }

    private int upgradeStatus(String origin) throws IOException {
        try (RawWebSocketClient client = new RawWebSocketClient(host, securityWsPort)) {
            return client.upgrade(host, securityWsPort, origin);
        }
    }

    private static String newWsHandshakeRequest() {
        return "[" + EzyCommand.HANDSHAKE.getId() + ",[\"" + UUID.randomUUID()
            + "\",null,\"JAVA\",\"1.0.0\",false,\"\"]]";
    }

    private static EzyArray newHandshakeRequest() {
        return EzyEntityArrays.newArray(
            EzyCommand.HANDSHAKE.getId(),
            EzyEntityArrays.newArray(UUID.randomUUID().toString(), null, "JAVA", "1.0.0", false, "", null, false)
        );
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

    private void runCase(String title, Case testCase) {
        System.out.println("=== " + title);
        try {
            testCase.run();
        } catch (Exception e) {
            check(title, false, e.toString());
        }
    }

    private void check(String name, boolean passed, String detail) {
        System.out.println("  [" + (passed ? "PASS" : "FAIL") + "] " + name + (passed ? "" : " -> " + detail));
        if (!passed) {
            failures.add(name + " -> " + detail);
        }
    }

    private static void info(String message) {
        System.out.println("  [INFO] " + message);
    }

    private interface Case {
        void run() throws Exception;
    }
}
