package com.tvd12.ezyfoxserver.setting;

import java.util.Collection;
import java.util.HashSet;
import java.util.Set;

public class EzyWebSocketSettingBuilder extends EzyAbstractSocketSettingBuilder<
    EzySimpleWebSocketSetting, EzyWebSocketSettingBuilder> {

    protected int sslPort;
    protected int maxFrameSize;
    protected int writerThreadPoolSize;
    protected int minHandlerThreadPoolSize;
    protected int maxHandlerThreadPoolSize;
    protected EzySimpleSslConfigSetting sslConfig;
    protected boolean managementEnable;
    protected boolean compressionEnable;
    protected final Set<String> allowedOrigins = new HashSet<>();

    public EzyWebSocketSettingBuilder() {
        this.port = 2208;
        this.sslPort = 2812;
        this.maxFrameSize = 2048;
        this.writerThreadPoolSize = 8;
        this.minHandlerThreadPoolSize = 4;
        this.maxHandlerThreadPoolSize = 16;
        this.managementEnable = true;
        this.compressionEnable = true;
        this.sslConfig = new EzySimpleSslConfigSetting();
        this.codecCreator = "com.tvd12.ezyfox.codec.JacksonCodecCreator";
    }

    public EzyWebSocketSettingBuilder sslPort(int sslPort) {
        this.sslPort = sslPort;
        return this;
    }

    public EzyWebSocketSettingBuilder maxFrameSize(int maxFrameSize) {
        this.maxFrameSize = maxFrameSize;
        return this;
    }

    public EzyWebSocketSettingBuilder writerThreadPoolSize(int writerThreadPoolSize) {
        this.writerThreadPoolSize = writerThreadPoolSize;
        return this;
    }

    public EzyWebSocketSettingBuilder minHandlerThreadPoolSize(
        int minHandlerThreadPoolSize
    ) {
        this.minHandlerThreadPoolSize = minHandlerThreadPoolSize;
        return this;
    }

    public EzyWebSocketSettingBuilder maxHandlerThreadPoolSize(
        int maxHandlerThreadPoolSize
    ) {
        this.maxHandlerThreadPoolSize = maxHandlerThreadPoolSize;
        return this;
    }

    public EzyWebSocketSettingBuilder sslConfig(EzySimpleSslConfigSetting sslConfig) {
        this.sslConfig = sslConfig;
        return this;
    }

    public EzyWebSocketSettingBuilder managementEnable(boolean managementEnable) {
        this.managementEnable = managementEnable;
        return this;
    }

    public EzyWebSocketSettingBuilder compressionEnable(boolean compressionEnable) {
        this.compressionEnable = compressionEnable;
        return this;
    }

    public EzyWebSocketSettingBuilder allowedOrigin(String allowedOrigin) {
        this.allowedOrigins.add(allowedOrigin);
        return this;
    }

    public EzyWebSocketSettingBuilder allowedOrigins(Collection<String> allowedOrigins) {
        this.allowedOrigins.addAll(allowedOrigins);
        return this;
    }

    @Override
    public EzySimpleWebSocketSetting newSetting() {
        EzySimpleWebSocketSetting p = new EzySimpleWebSocketSetting();
        p.setSslPort(sslPort);
        p.setMaxFrameSize(maxFrameSize);
        p.setMinHandlerThreadPoolSize(minHandlerThreadPoolSize);
        p.setMaxHandlerThreadPoolSize(maxHandlerThreadPoolSize);
        p.setWriterThreadPoolSize(writerThreadPoolSize);
        p.setSslActive(sslActive);
        p.setSslConfig(sslConfig);
        p.setManagementEnable(managementEnable);
        p.setCompressionEnable(compressionEnable);
        p.setAllowedOrigins(new HashSet<>(allowedOrigins));
        return p;
    }
}
