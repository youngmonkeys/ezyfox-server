package com.tvd12.ezyfoxserver.testing.setting;

import com.tvd12.ezyfoxserver.setting.EzyIpConnectionLimitSettingBuilder;
import com.tvd12.ezyfoxserver.setting.EzySimpleIpConnectionLimitSetting;
import com.tvd12.ezyfoxserver.setting.EzySimpleSettings;
import com.tvd12.test.assertion.Asserts;
import org.testng.annotations.Test;

import javax.xml.bind.JAXBContext;
import java.io.File;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.Map;

public class EzyIpConnectionLimitSettingTest {

    @Test
    public void defaultValuesTest() {
        // given
        EzySimpleIpConnectionLimitSetting setting = new EzySimpleIpConnectionLimitSetting();

        // when
        Map<Object, Object> map = setting.toMap();

        // then
        Asserts.assertFalse(setting.isEnable());
        Asserts.assertEquals(setting.getMaxConnections(), 100);
        Asserts.assertEquals(setting.getMaxNewConnectionsPerSecond(), 20);
        Asserts.assertTrue(setting.getIgnoredIps().isEmpty());
        Asserts.assertEquals(map.get("enable"), false);
        Asserts.assertEquals(map.get("maxConnections"), 100);
        Asserts.assertEquals(map.get("maxNewConnectionsPerSecond"), 20);
    }

    @Test
    public void builderTest() {
        // given
        EzyIpConnectionLimitSettingBuilder builder = new EzyIpConnectionLimitSettingBuilder()
            .enable(true)
            .maxConnections(1)
            .maxNewConnectionsPerSecond(2)
            .ignoredIp("127.0.0.1")
            .ignoredIps(Collections.singletonList("10.0.0.1"));

        // when
        EzySimpleIpConnectionLimitSetting setting = builder.build();

        // then
        Asserts.assertTrue(setting.isEnable());
        Asserts.assertEquals(setting.getMaxConnections(), 1);
        Asserts.assertEquals(setting.getMaxNewConnectionsPerSecond(), 2);
        Asserts.assertEquals(
            setting.getIgnoredIps(),
            new HashSet<>(Arrays.asList("127.0.0.1", "10.0.0.1"))
        );
    }

    @Test
    public void readDefaultSettingsFileTest() throws Exception {
        // given
        File file = new File("src/main/resources/ezy-settings.xml");

        // when
        EzySimpleSettings settings = (EzySimpleSettings) JAXBContext
            .newInstance(EzySimpleSettings.class)
            .createUnmarshaller()
            .unmarshal(file);

        // then
        EzySimpleIpConnectionLimitSetting setting = settings.getIpConnectionLimit();
        Asserts.assertTrue(setting.isEnable());
        Asserts.assertEquals(setting.getMaxConnections(), 100);
        Asserts.assertEquals(setting.getMaxNewConnectionsPerSecond(), 20);
        Asserts.assertEquals(
            setting.getIgnoredIps(),
            new HashSet<>(Arrays.asList("127.0.0.1", "0:0:0:0:0:0:0:1"))
        );
        Asserts.assertEquals(settings.getQueueCapacity().getStatistics(), 100000);
        Asserts.assertTrue(settings.getWebsocket().getAllowedOrigins().isEmpty());
        Asserts.assertEquals(settings.getQueueCapacity().getSocketDataReceiver(), 10000);
        Asserts.assertEquals(settings.getQueueCapacity().getUdpDataHandler(), 10000);
    }
}
