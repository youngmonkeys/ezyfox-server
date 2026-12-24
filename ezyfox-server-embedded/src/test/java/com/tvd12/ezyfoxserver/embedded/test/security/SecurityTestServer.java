package com.tvd12.ezyfoxserver.embedded.test.security;

import com.tvd12.ezyfoxserver.config.EzyConfigBuilder;
import com.tvd12.ezyfoxserver.constant.SslType;
import com.tvd12.ezyfoxserver.embedded.EzyEmbeddedServer;
import com.tvd12.ezyfoxserver.embedded.test.compression.CompressionEchoPluginEntry;
import com.tvd12.ezyfoxserver.setting.EzyIpConnectionLimitSettingBuilder;
import com.tvd12.ezyfoxserver.setting.EzyPluginSettingBuilder;
import com.tvd12.ezyfoxserver.setting.EzySettingsBuilder;
import com.tvd12.ezyfoxserver.setting.EzySimplePluginSetting;
import com.tvd12.ezyfoxserver.setting.EzySimpleSettings;
import com.tvd12.ezyfoxserver.setting.EzySocketSettingBuilder;
import com.tvd12.ezyfoxserver.setting.EzyUdpSettingBuilder;
import com.tvd12.ezyfoxserver.setting.EzyWebSocketSettingBuilder;
import com.tvd12.ezyfoxserver.setting.EzyZoneSettingBuilder;

import java.io.IOException;
import java.io.InputStream;
import java.net.DatagramSocket;
import java.net.ServerSocket;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Stream;

public class SecurityTestServer implements AutoCloseable {

    private final int socketPort;
    private final int udpPort;
    private final int websocketPort;
    private final int pluginId;
    private final Path homeFolder;
    private final EzyEmbeddedServer server;

    public static final String HOST = "127.0.0.1";
    public static final String ZONE_NAME = "security";
    public static final String KEYSTORE_RESOURCE = "ssl-handshake-keystore.jks";
    public static final String KEYSTORE_PASSWORD = "123456";

    private SecurityTestServer(Builder builder) throws Exception {
        this.socketPort = freeTcpPort();
        this.udpPort = freeUdpPort();
        this.websocketPort = freeTcpPort();
        this.homeFolder = newHomeFolder();
        EzySimplePluginSetting pluginSetting = new EzyPluginSettingBuilder()
            .name("echo")
            .entryLoader(CompressionEchoPluginEntry.Loader.class)
            .build();
        this.pluginId = pluginSetting.getId();
        EzySettingsBuilder settingsBuilder = new EzySettingsBuilder()
            .maxSessions(builder.maxSessions)
            .socket(
                new EzySocketSettingBuilder()
                    .address(HOST)
                    .port(socketPort)
                    .sslActive(builder.sslActive)
                    .sslType(builder.sslType)
                    .sslHandshakeTimeout(builder.sslHandshakeTimeout)
                    .build()
            )
            .udp(
                new EzyUdpSettingBuilder()
                    .active(true)
                    .address(HOST)
                    .port(udpPort)
                    .build()
            )
            .websocket(
                new EzyWebSocketSettingBuilder()
                    .active(builder.websocketActive)
                    .address(HOST)
                    .port(websocketPort)
                    .managementEnable(false)
                    .allowedOrigins(builder.allowedOrigins)
                    .build()
            )
            .zone(
                new EzyZoneSettingBuilder()
                    .name(ZONE_NAME)
                    .plugin(pluginSetting)
                    .build()
            );
        if (builder.maxConnectionsPerIp > 0 || builder.maxNewConnectionsPerSecond > 0) {
            settingsBuilder.ipConnectionLimit(
                new EzyIpConnectionLimitSettingBuilder()
                    .enable(true)
                    .maxConnections(builder.maxConnectionsPerIp)
                    .maxNewConnectionsPerSecond(builder.maxNewConnectionsPerSecond)
                    .ignoredIps(builder.ignoredIps)
                    .build()
            );
        }
        EzySimpleSettings settings = settingsBuilder.build();
        this.server = EzyEmbeddedServer.builder()
            .config(
                new EzyConfigBuilder()
                    .ezyfoxHome(homeFolder.toString())
                    .printBanner(false)
                    .printSettings(false)
                    .build()
            )
            .settings(settings)
            .build();
        this.server.start();
    }

    public static Builder builder() {
        return new Builder();
    }

    public int getSocketPort() {
        return socketPort;
    }

    public int getUdpPort() {
        return udpPort;
    }

    public int getWebsocketPort() {
        return websocketPort;
    }

    public int getPluginId() {
        return pluginId;
    }

    private static Path newHomeFolder() throws IOException {
        Path home = Files.createTempDirectory("ezyfox-security-it");
        Path settings = Files.createDirectories(home.resolve("settings"));
        try (InputStream keystore = SecurityTestServer.class
            .getClassLoader()
            .getResourceAsStream(KEYSTORE_RESOURCE)
        ) {
            if (keystore == null) {
                throw new IOException("not found resource: " + KEYSTORE_RESOURCE);
            }
            Files.copy(keystore, settings.resolve(KEYSTORE_RESOURCE));
        }
        Files.write(
            settings.resolve("ssl-password.txt"),
            KEYSTORE_PASSWORD.getBytes(StandardCharsets.UTF_8)
        );
        String sslConfig = "ssl.keystore=" + KEYSTORE_RESOURCE + "\n"
            + "ssl.keystore_password=ssl-password.txt\n"
            + "ssl.certificate_password=ssl-password.txt\n";
        Files.write(
            settings.resolve("ssl-config.properties"),
            sslConfig.getBytes(StandardCharsets.UTF_8)
        );
        return home;
    }

    private static int freeTcpPort() throws IOException {
        try (ServerSocket socket = new ServerSocket(0)) {
            return socket.getLocalPort();
        }
    }

    private static int freeUdpPort() throws IOException {
        try (DatagramSocket socket = new DatagramSocket(0)) {
            return socket.getLocalPort();
        }
    }

    @Override
    public void close() throws IOException {
        server.stop();
        try (Stream<Path> paths = Files.walk(homeFolder)) {
            paths.sorted(Comparator.reverseOrder())
                .forEach(path -> path.toFile().delete());
        }
    }

    public static class Builder {
        private int maxSessions = 30000;
        private int maxConnectionsPerIp;
        private int maxNewConnectionsPerSecond;
        private final List<String> ignoredIps = new ArrayList<>();
        private boolean sslActive;
        private SslType sslType = SslType.CUSTOMIZATION;
        private int sslHandshakeTimeout = 350;
        private boolean websocketActive;
        private final List<String> allowedOrigins = new ArrayList<>();

        public Builder maxSessions(int maxSessions) {
            this.maxSessions = maxSessions;
            return this;
        }

        public Builder maxConnectionsPerIp(int maxConnectionsPerIp) {
            this.maxConnectionsPerIp = maxConnectionsPerIp;
            return this;
        }

        public Builder maxNewConnectionsPerSecond(int maxNewConnectionsPerSecond) {
            this.maxNewConnectionsPerSecond = maxNewConnectionsPerSecond;
            return this;
        }

        public Builder ignoredIp(String ignoredIp) {
            this.ignoredIps.add(ignoredIp);
            return this;
        }

        public Builder sslActive(boolean sslActive) {
            this.sslActive = sslActive;
            return this;
        }

        public Builder tlsActive() {
            this.sslActive = true;
            this.sslType = SslType.CERTIFICATION;
            return this;
        }

        public Builder sslHandshakeTimeout(int sslHandshakeTimeout) {
            this.sslHandshakeTimeout = sslHandshakeTimeout;
            return this;
        }

        public Builder websocketActive(boolean websocketActive) {
            this.websocketActive = websocketActive;
            return this;
        }

        public Builder allowedOrigin(String allowedOrigin) {
            this.allowedOrigins.add(allowedOrigin);
            return this;
        }

        public SecurityTestServer build() throws Exception {
            return new SecurityTestServer(this);
        }
    }
}
