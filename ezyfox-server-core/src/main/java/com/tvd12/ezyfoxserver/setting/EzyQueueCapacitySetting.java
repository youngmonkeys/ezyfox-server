package com.tvd12.ezyfoxserver.setting;

import com.tvd12.ezyfox.util.EzyToMap;

public interface EzyQueueCapacitySetting extends EzyToMap {

    int getStatistics();

    int getSocketDataReceiver();

    int getUdpDataHandler();
}
