package com.tvd12.ezyfoxserver.setting;

import com.tvd12.ezyfox.builder.EzyBuilder;

import static com.tvd12.ezyfoxserver.setting.EzySimpleQueueCapacitySetting.DEFAULT_SOCKET_DATA_RECEIVER;
import static com.tvd12.ezyfoxserver.setting.EzySimpleQueueCapacitySetting.DEFAULT_STATISTICS;
import static com.tvd12.ezyfoxserver.setting.EzySimpleQueueCapacitySetting.DEFAULT_UDP_DATA_HANDLER;

public class EzyQueueCapacitySettingBuilder
    implements EzyBuilder<EzySimpleQueueCapacitySetting> {

    protected int statistics = DEFAULT_STATISTICS;
    protected int socketDataReceiver = DEFAULT_SOCKET_DATA_RECEIVER;
    protected int udpDataHandler = DEFAULT_UDP_DATA_HANDLER;

    public EzyQueueCapacitySettingBuilder statistics(int statistics) {
        this.statistics = statistics;
        return this;
    }

    public EzyQueueCapacitySettingBuilder socketDataReceiver(int socketDataReceiver) {
        this.socketDataReceiver = socketDataReceiver;
        return this;
    }

    public EzyQueueCapacitySettingBuilder udpDataHandler(int udpDataHandler) {
        this.udpDataHandler = udpDataHandler;
        return this;
    }

    @Override
    public EzySimpleQueueCapacitySetting build() {
        EzySimpleQueueCapacitySetting p = new EzySimpleQueueCapacitySetting();
        p.setStatistics(statistics);
        p.setSocketDataReceiver(socketDataReceiver);
        p.setUdpDataHandler(udpDataHandler);
        return p;
    }
}
