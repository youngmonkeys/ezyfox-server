package com.tvd12.ezyfoxserver.setting;

import lombok.Getter;
import lombok.Setter;
import lombok.ToString;

import javax.xml.bind.annotation.XmlAccessType;
import javax.xml.bind.annotation.XmlAccessorType;
import javax.xml.bind.annotation.XmlElement;
import javax.xml.bind.annotation.XmlElementWrapper;
import javax.xml.bind.annotation.XmlRootElement;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

@Setter
@Getter
@ToString
@XmlAccessorType(XmlAccessType.NONE)
@XmlRootElement(name = "web-socket")
public class EzySimpleWebSocketSetting
    extends EzyAbstractSocketSetting
    implements EzyWebSocketSetting {

    @XmlElement(name = "ssl-port")
    protected int sslPort;

    @XmlElement(name = "max-frame-size")
    protected int maxFrameSize;

    @XmlElement(name = "min-handler-thread-pool-size")
    protected int minHandlerThreadPoolSize;

    @XmlElement(name = "max-handler-thread-pool-size")
    protected int maxHandlerThreadPoolSize;

    @XmlElement(name = "writer-thread-pool-size")
    protected int writerThreadPoolSize;

    @XmlElement(name = "ssl-config")
    protected EzySimpleSslConfigSetting sslConfig;

    @XmlElement(name = "management-enable")
    protected boolean managementEnable;

    @XmlElement(name = "compression-enable")
    protected boolean compressionEnable;

    @XmlElementWrapper(name = "allowed-origins")
    @XmlElement(name = "origin")
    protected Set<String> allowedOrigins = new HashSet<>();

    public EzySimpleWebSocketSetting() {
        super();
        setPort(2208);
        setSslPort(2812);
        setMaxFrameSize(2048);
        setMinHandlerThreadPoolSize(4);
        setMaxHandlerThreadPoolSize(16);
        setWriterThreadPoolSize(8);
        setManagementEnable(true);
        setCompressionEnable(true);
        setSslConfig(new EzySimpleSslConfigSetting());
        setCodecCreator("com.tvd12.ezyfox.codec.JacksonCodecCreator");
    }

    @Override
    public Map<Object, Object> toMap() {
        Map<Object, Object> map = super.toMap();
        map.put("maxFrameSize", maxFrameSize);
        map.put("sslPort", sslPort);
        map.put("sslActive", sslActive);
        map.put("sslConfig", sslConfig.toMap());
        map.put("managementEnable", managementEnable);
        map.put("compressionEnable", compressionEnable);
        map.put("allowedOrigins", allowedOrigins);
        map.put("minHandlerThreadPoolSize", minHandlerThreadPoolSize);
        map.put("maxHandlerThreadPoolSize", maxHandlerThreadPoolSize);
        map.put("writerThreadPoolSize", writerThreadPoolSize);
        return map;
    }
}
