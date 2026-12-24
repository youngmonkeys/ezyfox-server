package com.tvd12.ezyfoxserver.setting;

import lombok.Getter;
import lombok.Setter;
import lombok.ToString;

import javax.xml.bind.annotation.XmlAccessType;
import javax.xml.bind.annotation.XmlAccessorType;
import javax.xml.bind.annotation.XmlElement;
import javax.xml.bind.annotation.XmlElementWrapper;
import javax.xml.bind.annotation.XmlRootElement;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

@Getter
@Setter
@ToString
@XmlAccessorType(XmlAccessType.NONE)
@XmlRootElement(name = "ip-connection-limit")
public class EzySimpleIpConnectionLimitSetting
    implements EzyIpConnectionLimitSetting {

    @XmlElement(name = "enable")
    protected boolean enable;

    @XmlElement(name = "max-connections")
    protected int maxConnections = DEFAULT_MAX_CONNECTIONS;

    @XmlElement(name = "max-new-connections-per-second")
    protected int maxNewConnectionsPerSecond = DEFAULT_MAX_NEW_CONNECTIONS_PER_SECOND;

    @XmlElementWrapper(name = "ignored-ips")
    @XmlElement(name = "ip")
    protected Set<String> ignoredIps = new HashSet<>();

    public static final int DEFAULT_MAX_CONNECTIONS = 100;
    public static final int DEFAULT_MAX_NEW_CONNECTIONS_PER_SECOND = 20;

    @Override
    public Map<Object, Object> toMap() {
        Map<Object, Object> map = new HashMap<>();
        map.put("enable", enable);
        map.put("maxConnections", maxConnections);
        map.put("maxNewConnectionsPerSecond", maxNewConnectionsPerSecond);
        map.put("ignoredIps", ignoredIps);
        return map;
    }
}
