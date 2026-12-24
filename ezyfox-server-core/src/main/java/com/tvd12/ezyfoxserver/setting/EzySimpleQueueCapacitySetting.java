package com.tvd12.ezyfoxserver.setting;

import lombok.Getter;
import lombok.Setter;
import lombok.ToString;

import javax.xml.bind.annotation.XmlAccessType;
import javax.xml.bind.annotation.XmlAccessorType;
import javax.xml.bind.annotation.XmlElement;
import javax.xml.bind.annotation.XmlRootElement;
import java.util.HashMap;
import java.util.Map;

@Getter
@Setter
@ToString
@XmlAccessorType(XmlAccessType.NONE)
@XmlRootElement(name = "queue-capacity")
public class EzySimpleQueueCapacitySetting
    implements EzyQueueCapacitySetting {

    @XmlElement(name = "statistics")
    protected int statistics = DEFAULT_STATISTICS;

    @XmlElement(name = "socket-data-receiver")
    protected int socketDataReceiver = DEFAULT_SOCKET_DATA_RECEIVER;

    @XmlElement(name = "udp-data-handler")
    protected int udpDataHandler = DEFAULT_UDP_DATA_HANDLER;

    public static final int DEFAULT_STATISTICS = 100000;
    public static final int DEFAULT_SOCKET_DATA_RECEIVER = 10000;
    public static final int DEFAULT_UDP_DATA_HANDLER = 10000;

    @Override
    public Map<Object, Object> toMap() {
        Map<Object, Object> map = new HashMap<>();
        map.put("statistics", statistics);
        map.put("socketDataReceiver", socketDataReceiver);
        map.put("udpDataHandler", udpDataHandler);
        return map;
    }
}
