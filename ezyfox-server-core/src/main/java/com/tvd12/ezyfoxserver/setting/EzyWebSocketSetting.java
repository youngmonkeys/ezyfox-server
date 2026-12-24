package com.tvd12.ezyfoxserver.setting;

import java.util.Set;

public interface EzyWebSocketSetting extends EzyBaseSocketSetting {

    int getSslPort();

    int getMaxFrameSize();

    int getMinHandlerThreadPoolSize();

    int getMaxHandlerThreadPoolSize();

    int getWriterThreadPoolSize();

    EzySslConfigSetting getSslConfig();

    boolean isManagementEnable();

    boolean isCompressionEnable();

    Set<String> getAllowedOrigins();
}
