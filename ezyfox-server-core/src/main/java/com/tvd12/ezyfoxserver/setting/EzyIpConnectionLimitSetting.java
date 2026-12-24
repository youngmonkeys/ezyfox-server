package com.tvd12.ezyfoxserver.setting;

import com.tvd12.ezyfox.util.EzyToMap;

import java.util.Set;

public interface EzyIpConnectionLimitSetting extends EzyToMap {

    boolean isEnable();

    int getMaxConnections();

    int getMaxNewConnectionsPerSecond();

    Set<String> getIgnoredIps();
}
