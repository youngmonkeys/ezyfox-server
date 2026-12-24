package com.tvd12.ezyfoxserver.setting;

import com.tvd12.ezyfox.builder.EzyBuilder;

import java.util.Collection;
import java.util.HashSet;
import java.util.Set;

import static com.tvd12.ezyfoxserver.setting.EzySimpleIpConnectionLimitSetting.DEFAULT_MAX_CONNECTIONS;
import static com.tvd12.ezyfoxserver.setting.EzySimpleIpConnectionLimitSetting.DEFAULT_MAX_NEW_CONNECTIONS_PER_SECOND;

public class EzyIpConnectionLimitSettingBuilder
    implements EzyBuilder<EzySimpleIpConnectionLimitSetting> {

    protected boolean enable;
    protected int maxConnections = DEFAULT_MAX_CONNECTIONS;
    protected int maxNewConnectionsPerSecond = DEFAULT_MAX_NEW_CONNECTIONS_PER_SECOND;
    protected final Set<String> ignoredIps = new HashSet<>();

    public EzyIpConnectionLimitSettingBuilder enable(boolean enable) {
        this.enable = enable;
        return this;
    }

    public EzyIpConnectionLimitSettingBuilder maxConnections(int maxConnections) {
        this.maxConnections = maxConnections;
        return this;
    }

    public EzyIpConnectionLimitSettingBuilder maxNewConnectionsPerSecond(
        int maxNewConnectionsPerSecond
    ) {
        this.maxNewConnectionsPerSecond = maxNewConnectionsPerSecond;
        return this;
    }

    public EzyIpConnectionLimitSettingBuilder ignoredIp(String ip) {
        this.ignoredIps.add(ip);
        return this;
    }

    public EzyIpConnectionLimitSettingBuilder ignoredIps(Collection<String> ips) {
        this.ignoredIps.addAll(ips);
        return this;
    }

    @Override
    public EzySimpleIpConnectionLimitSetting build() {
        EzySimpleIpConnectionLimitSetting p = new EzySimpleIpConnectionLimitSetting();
        p.setEnable(enable);
        p.setMaxConnections(maxConnections);
        p.setMaxNewConnectionsPerSecond(maxNewConnectionsPerSecond);
        p.setIgnoredIps(new HashSet<>(ignoredIps));
        return p;
    }
}
