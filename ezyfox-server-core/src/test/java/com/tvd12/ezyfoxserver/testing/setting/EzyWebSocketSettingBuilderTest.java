package com.tvd12.ezyfoxserver.testing.setting;

import com.tvd12.ezyfoxserver.setting.EzySimpleWebSocketSetting;
import com.tvd12.ezyfoxserver.setting.EzyWebSocketSettingBuilder;
import com.tvd12.test.assertion.Asserts;
import org.testng.annotations.Test;

import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;

public class EzyWebSocketSettingBuilderTest {

    @Test
    public void test() {
        // given
        EzyWebSocketSettingBuilder sut = new EzyWebSocketSettingBuilder()
            .managementEnable(true);

        // when
        EzySimpleWebSocketSetting setting = sut.build();

        // then
        Asserts.assertEquals(true, setting.isManagementEnable());
    }

    @Test
    public void testHandlerThreadPoolSize() {
        // given
        EzyWebSocketSettingBuilder sut = new EzyWebSocketSettingBuilder()
            .minHandlerThreadPoolSize(2)
            .maxHandlerThreadPoolSize(5);

        // when
        EzySimpleWebSocketSetting setting = sut.build();

        // then
        Asserts.assertEquals(setting.getMinHandlerThreadPoolSize(), 2);
        Asserts.assertEquals(setting.getMaxHandlerThreadPoolSize(), 5);
    }

    @Test
    public void testCompressionEnable() {
        // given
        EzyWebSocketSettingBuilder sut = new EzyWebSocketSettingBuilder();

        // when
        EzySimpleWebSocketSetting defaultSetting = sut.build();
        EzySimpleWebSocketSetting disabledSetting = sut
            .compressionEnable(false)
            .build();

        // then
        Asserts.assertTrue(defaultSetting.isCompressionEnable());
        Asserts.assertFalse(disabledSetting.isCompressionEnable());
        Asserts.assertEquals(
            disabledSetting.toMap().get("compressionEnable"),
            false
        );
    }

    @Test
    public void testAllowedOrigins() {
        // given
        EzyWebSocketSettingBuilder builder = new EzyWebSocketSettingBuilder()
            .allowedOrigin("https://a.example.com")
            .allowedOrigins(Arrays.asList("https://b.example.com", "https://c.example.com"));

        // when
        EzySimpleWebSocketSetting setting = builder.build();
        EzySimpleWebSocketSetting defaultSetting = new EzyWebSocketSettingBuilder().build();

        // then
        Set<String> expected = new HashSet<>(
            Arrays.asList("https://a.example.com", "https://b.example.com", "https://c.example.com")
        );
        Asserts.assertEquals(setting.getAllowedOrigins(), expected);
        Asserts.assertEquals(setting.toMap().get("allowedOrigins"), expected);
        Asserts.assertTrue(defaultSetting.getAllowedOrigins().isEmpty());
    }
}
