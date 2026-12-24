package com.tvd12.ezyfoxserver.testing.setting;

import com.tvd12.ezyfoxserver.setting.EzyQueueCapacitySettingBuilder;
import com.tvd12.ezyfoxserver.setting.EzySimpleQueueCapacitySetting;
import com.tvd12.test.assertion.Asserts;
import org.testng.annotations.Test;

import java.util.Map;

public class EzySimpleQueueCapacitySettingTest {

    @Test
    public void defaultValuesTest() {
        // given
        EzySimpleQueueCapacitySetting setting = new EzySimpleQueueCapacitySetting();

        // when
        Map<Object, Object> map = setting.toMap();

        // then
        Asserts.assertEquals(setting.getStatistics(), 100000);
        Asserts.assertEquals(setting.getSocketDataReceiver(), 10000);
        Asserts.assertEquals(setting.getUdpDataHandler(), 10000);
        Asserts.assertEquals(map.get("statistics"), 100000);
        Asserts.assertEquals(map.get("socketDataReceiver"), 10000);
        Asserts.assertEquals(map.get("udpDataHandler"), 10000);
    }

    @Test
    public void builderTest() {
        // given
        EzyQueueCapacitySettingBuilder builder = new EzyQueueCapacitySettingBuilder()
            .statistics(1)
            .socketDataReceiver(2)
            .udpDataHandler(3);

        // when
        EzySimpleQueueCapacitySetting setting = builder.build();

        // then
        Asserts.assertEquals(setting.getStatistics(), 1);
        Asserts.assertEquals(setting.getSocketDataReceiver(), 2);
        Asserts.assertEquals(setting.getUdpDataHandler(), 3);
    }
}
