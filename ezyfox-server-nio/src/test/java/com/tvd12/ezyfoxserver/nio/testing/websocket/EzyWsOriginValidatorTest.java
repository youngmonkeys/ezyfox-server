package com.tvd12.ezyfoxserver.nio.testing.websocket;

import com.tvd12.ezyfoxserver.nio.websocket.EzyWsOriginValidator;
import com.tvd12.test.assertion.Asserts;
import org.testng.annotations.Test;

import java.util.Arrays;
import java.util.Collections;

public class EzyWsOriginValidatorTest {

    @Test
    public void allowAllWhenEmptyTest() {
        // given
        EzyWsOriginValidator sut = new EzyWsOriginValidator(Collections.emptySet());

        // when
        // then
        Asserts.assertTrue(sut.isAllowed("https://any.example.com"));
        Asserts.assertTrue(sut.isAllowed(null));
    }

    @Test
    public void allowAllWhenNullTest() {
        // given
        EzyWsOriginValidator sut = new EzyWsOriginValidator(null);

        // when
        // then
        Asserts.assertTrue(sut.isAllowed("https://any.example.com"));
    }

    @Test
    public void allowedOriginsTest() {
        // given
        EzyWsOriginValidator sut = new EzyWsOriginValidator(
            Arrays.asList(" https://Game.Example.com/ ", "http://localhost:3000", "", null)
        );

        // when
        // then
        Asserts.assertTrue(sut.isAllowed("https://game.example.com"));
        Asserts.assertTrue(sut.isAllowed("HTTPS://GAME.EXAMPLE.COM/"));
        Asserts.assertTrue(sut.isAllowed("http://localhost:3000"));
        Asserts.assertTrue(sut.isAllowed(null));
        Asserts.assertFalse(sut.isAllowed("https://evil.example.com"));
        Asserts.assertFalse(sut.isAllowed("http://game.example.com"));
        Asserts.assertFalse(sut.isAllowed("https://game.example.com.evil.com"));
        Asserts.assertFalse(sut.isAllowed(""));
        Asserts.assertFalse(sut.isAllowed("null"));
    }
}
