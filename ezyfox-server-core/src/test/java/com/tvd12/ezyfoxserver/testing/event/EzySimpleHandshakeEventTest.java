package com.tvd12.ezyfoxserver.testing.event;

import com.tvd12.ezyfoxserver.entity.EzySession;
import com.tvd12.ezyfoxserver.event.EzySimpleHandshakeEvent;
import com.tvd12.test.assertion.Asserts;
import org.testng.annotations.Test;

import static org.mockito.Mockito.mock;

public class EzySimpleHandshakeEventTest {

    @Test
    public void createWithoutCompressionTest() {
        // given
        EzySession session = mock(EzySession.class);
        byte[] clientKey = new byte[] {1, 2, 3};

        // when
        EzySimpleHandshakeEvent sut = new EzySimpleHandshakeEvent(
            session,
            "clientId",
            clientKey,
            "java",
            "1.0.0",
            "reconnectToken",
            true
        );

        // then
        Asserts.assertEquals(sut.getSession(), session);
        Asserts.assertEquals(sut.getClientId(), "clientId");
        Asserts.assertEquals(sut.getClientKey(), clientKey);
        Asserts.assertEquals(sut.getClientType(), "java");
        Asserts.assertEquals(sut.getClientVersion(), "1.0.0");
        Asserts.assertEquals(sut.getReconnectToken(), "reconnectToken");
        Asserts.assertTrue(sut.isEnableEncryption());
        Asserts.assertFalse(sut.isEnableCompression());
    }
}
