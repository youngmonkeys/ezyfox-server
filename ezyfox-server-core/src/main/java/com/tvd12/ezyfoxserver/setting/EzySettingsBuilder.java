package com.tvd12.ezyfoxserver.setting;

import com.tvd12.ezyfox.builder.EzyBuilder;
import com.tvd12.ezyfoxserver.constant.EzyEventType;

public class EzySettingsBuilder implements EzyBuilder<EzySettings> {

    protected boolean debug;
    protected String nodeName = "ezyfox";
    protected int maxSessions = 999999;
    protected EzySimpleStreamingSetting streaming = new EzySimpleStreamingSetting();
    protected EzySimpleHttpSetting http = new EzySimpleHttpSetting();
    protected EzySimpleSocketSetting socket = new EzySimpleSocketSetting();
    protected EzySimpleUdpSetting udp = new EzySimpleUdpSetting();
    protected EzySimpleAdminsSetting admins = new EzySimpleAdminsSetting();
    protected EzySimpleLoggerSetting logger = new EzySimpleLoggerSetting();
    protected EzySimpleWebSocketSetting websocket = new EzySimpleWebSocketSetting();
    protected EzySimpleProtocolsSetting protocols = new EzySimpleProtocolsSetting();
    protected EzySimpleThreadPoolSizeSetting threadPoolSize = new EzySimpleThreadPoolSizeSetting();
    protected EzySimpleQueueCapacitySetting queueCapacity = new EzySimpleQueueCapacitySetting();
    protected EzySimpleIpConnectionLimitSetting ipConnectionLimit = new EzySimpleIpConnectionLimitSetting();
    protected EzySimpleSessionManagementSetting sessionManagement = new EzySimpleSessionManagementSetting();
    protected EzySimpleEventControllersSetting eventControllers = new EzySimpleEventControllersSetting();
    protected EzySimpleZonesSetting zones = new EzySimpleZonesSetting();

    public EzySettingsBuilder debug(boolean debug) {
        this.debug = debug;
        return this;
    }

    public EzySettingsBuilder nodeName(String nodeName) {
        this.nodeName = nodeName;
        return this;
    }

    public EzySettingsBuilder maxSessions(int maxSessions) {
        this.maxSessions = maxSessions;
        return this;
    }

    public EzySettingsBuilder streaming(EzySimpleStreamingSetting streaming) {
        this.streaming = streaming;
        return this;
    }

    public EzySettingsBuilder http(EzySimpleHttpSetting http) {
        this.http = http;
        return this;
    }

    public EzySettingsBuilder socket(EzySimpleSocketSetting socket) {
        this.socket = socket;
        return this;
    }

    public EzySettingsBuilder udp(EzySimpleUdpSetting udp) {
        this.udp = udp;
        return this;
    }

    public EzySettingsBuilder admin(EzySimpleAdminSetting admin) {
        this.admins.setItem(admin);
        return this;
    }

    public EzySettingsBuilder admins(EzySimpleAdminsSetting admins) {
        this.admins = admins;
        return this;
    }

    public EzySettingsBuilder logger(EzySimpleLoggerSetting logger) {
        this.logger = logger;
        return this;
    }

    public EzySettingsBuilder websocket(EzySimpleWebSocketSetting websocket) {
        this.websocket = websocket;
        return this;
    }

    public EzySettingsBuilder protocols(EzySimpleProtocolsSetting protocols) {
        this.protocols = protocols;
        return this;
    }

    public EzySettingsBuilder protocol(EzySimpleProtocolSetting protocol) {
        this.protocols.setItem(protocol);
        return this;
    }

    public EzySettingsBuilder threadPoolSize(EzySimpleThreadPoolSizeSetting threadPoolSize) {
        this.threadPoolSize = threadPoolSize;
        return this;
    }

    public EzySettingsBuilder queueCapacity(EzySimpleQueueCapacitySetting queueCapacity) {
        this.queueCapacity = queueCapacity;
        return this;
    }

    public EzySettingsBuilder ipConnectionLimit(EzySimpleIpConnectionLimitSetting ipConnectionLimit) {
        this.ipConnectionLimit = ipConnectionLimit;
        return this;
    }

    public EzySettingsBuilder sessionManagement(EzySimpleSessionManagementSetting sessionManagement) {
        this.sessionManagement = sessionManagement;
        return this;
    }

    public EzySettingsBuilder eventControllers(EzySimpleEventControllersSetting eventControllers) {
        this.eventControllers = eventControllers;
        return this;
    }

    public EzySettingsBuilder addEventController(String eventType, String controller) {
        EzySimpleEventControllerSetting eventController = new EzySimpleEventControllerSetting();
        eventController.setEventType(eventType);
        eventController.setController(controller);
        this.eventControllers.setItem(eventController);
        return this;
    }

    public EzySettingsBuilder addEventController(EzyEventType eventType, Class<?> controller) {
        return addEventController(eventType.getName(), controller.getName());
    }

    public EzySettingsBuilder zone(EzySimpleZoneSetting zone) {
        this.zones.setItem(zone);
        return this;
    }

    public EzySettingsBuilder zones(EzySimpleZonesSetting zones) {
        this.zones = zones;
        return this;
    }

    @Override
    public EzySimpleSettings build() {
        EzySimpleSettings p = new EzySimpleSettings();
        p.setDebug(debug);
        p.setNodeName(nodeName);
        p.setMaxSessions(maxSessions);
        p.setStreaming(streaming);
        p.setHttp(http);
        p.setSocket(socket);
        p.setUdp(udp);
        p.setAdmins(admins);
        p.setLogger(logger);
        p.setWebsocket(websocket);
        p.setProtocols(protocols);
        p.setThreadPoolSize(threadPoolSize);
        p.setQueueCapacity(queueCapacity);
        p.setIpConnectionLimit(ipConnectionLimit);
        p.setSessionManagement(sessionManagement);
        p.setEventControllers(eventControllers);
        for (EzyZoneSetting zone : zones.getZones()) {
            p.addZone((EzySimpleZoneSetting) zone);
        }
        return p;
    }
}
