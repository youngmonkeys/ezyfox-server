package com.tvd12.ezyfoxserver.nio.testing.wrapper;

import com.tvd12.ezyfoxserver.constant.EzyConnectionType;
import com.tvd12.ezyfoxserver.constant.EzyDisconnectReason;
import com.tvd12.ezyfoxserver.nio.entity.EzyNioSession;
import com.tvd12.ezyfoxserver.nio.socket.EzyNioSecureSocketChannel;
import com.tvd12.ezyfoxserver.nio.wrapper.impl.EzyNioSessionManagerImpl;
import com.tvd12.ezyfoxserver.setting.EzySimpleSessionManagementSetting;
import com.tvd12.ezyfoxserver.service.impl.EzySimpleSessionTokenGenerator;
import com.tvd12.ezyfoxserver.socket.EzyChannel;
import com.tvd12.test.assertion.Asserts;
import com.tvd12.test.reflect.MethodInvoker;
import org.testng.annotations.Test;

import java.nio.channels.SocketChannel;
import java.util.Arrays;
import java.util.List;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

public class EzyNioSessionManagerImplTest {

    @Test
    public void removeHandshakeTimeoutSessionTest() {
        // given
        EzyNioSessionManagerImpl manager = newManager();
        EzyNioSecureSocketChannel timeoutChannel = newSecureChannel(true);
        EzyNioSecureSocketChannel normalChannel = newSecureChannel(false);
        EzyChannel plainChannel = mock(EzyChannel.class);
        when(plainChannel.getConnection()).thenReturn(new Object());
        when(plainChannel.getConnectionType()).thenReturn(EzyConnectionType.SOCKET.getName());
        EzyNioSession timeoutSession = newSession(manager, timeoutChannel);
        EzyNioSession normalSession = newSession(manager, normalChannel);
        EzyNioSession plainSession = newSession(manager, plainChannel);
        List<EzyNioSession> sessions = Arrays.asList(
            timeoutSession,
            normalSession,
            plainSession
        );

        // when
        MethodInvoker.create()
            .object(manager)
            .method("checkAndRemoveSessions")
            .param(List.class, sessions)
            .call();

        // then
        Asserts.assertEquals(
            timeoutSession.getDisconnectReason(),
            EzyDisconnectReason.SSH_HANDSHAKE_FAILED
        );
        Asserts.assertNull(normalSession.getDisconnectReason());
        Asserts.assertNull(plainSession.getDisconnectReason());
        manager.destroy();
    }

    @Test
    public void handshakeTimeoutSessionNotActivatedTest() {
        // given
        EzyNioSessionManagerImpl manager = newManager();
        EzyNioSession session = newSession(manager, newSecureChannel(true));
        session.setActivated(false);

        // when
        boolean result = MethodInvoker.create()
            .object(manager)
            .method("isHandshakeTimeoutSession")
            .param(EzyNioSession.class, session)
            .invoke(Boolean.class);

        // then
        Asserts.assertFalse(result);
        manager.destroy();
    }

    private EzyNioSessionManagerImpl newManager() {
        return (EzyNioSessionManagerImpl) EzyNioSessionManagerImpl.builder()
            .maxRequestPerSecond(new EzySimpleSessionManagementSetting.EzySimpleMaxRequestPerSecond())
            .tokenGenerator(new EzySimpleSessionTokenGenerator())
            .build();
    }

    private EzyNioSecureSocketChannel newSecureChannel(boolean handshakeTimeout) {
        EzyNioSecureSocketChannel channel = mock(EzyNioSecureSocketChannel.class);
        when(channel.getConnection()).thenReturn(mock(SocketChannel.class));
        when(channel.getConnectionType()).thenReturn(EzyConnectionType.SOCKET.getName());
        when(channel.isHandshakeTimeout()).thenReturn(handshakeTimeout);
        return channel;
    }

    private EzyNioSession newSession(EzyNioSessionManagerImpl manager, EzyChannel channel) {
        EzyNioSession session = manager.provideSession(channel);
        session.setActivated(true);
        session.setCreationTime(System.currentTimeMillis());
        session.setMaxWaitingTime(60000);
        return session;
    }
}
