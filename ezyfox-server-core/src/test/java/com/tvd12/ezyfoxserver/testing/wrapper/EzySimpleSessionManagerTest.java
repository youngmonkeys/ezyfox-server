package com.tvd12.ezyfoxserver.testing.wrapper;

import com.tvd12.ezyfox.collect.Lists;
import com.tvd12.ezyfox.constant.EzyConstant;
import com.tvd12.ezyfoxserver.constant.EzyConnectionType;
import com.tvd12.ezyfoxserver.constant.EzyDisconnectReason;
import com.tvd12.ezyfoxserver.delegate.EzyAbstractSessionDelegate;
import com.tvd12.ezyfoxserver.entity.EzySession;
import com.tvd12.ezyfoxserver.exception.EzyMaxIpConnectionsException;
import com.tvd12.ezyfoxserver.exception.EzyMaxSessionException;
import com.tvd12.ezyfoxserver.service.impl.EzySimpleSessionTokenGenerator;
import com.tvd12.ezyfoxserver.setting.EzyIpConnectionLimitSettingBuilder;
import com.tvd12.ezyfoxserver.socket.EzyChannel;
import com.tvd12.ezyfoxserver.testing.BaseCoreTest;
import com.tvd12.ezyfoxserver.testing.MyTestSession;
import com.tvd12.ezyfoxserver.testing.MyTestSessionManager;
import com.tvd12.ezyfoxserver.wrapper.EzyIpConnectionLimiter;
import com.tvd12.test.assertion.Asserts;
import com.tvd12.test.reflect.MethodInvoker;
import org.testng.annotations.Test;

import java.net.InetSocketAddress;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.testng.Assert.assertEquals;

public class EzySimpleSessionManagerTest extends BaseCoreTest {

    @Test
    public void testNormalCase() throws Exception {
        MyTestSessionManager manager = (MyTestSessionManager) new MyTestSessionManager.Builder()
            .validationDelay(5)
            .validationInterval(5)
            .build();
        MyTestSession session = manager.provideSession(EzyConnectionType.SOCKET.getName());
        manager.removeSession(session);
        session = manager.provideSession(EzyConnectionType.SOCKET.getName());
        session.setDelegate(new EzyAbstractSessionDelegate() {});
        manager.removeSession(session, EzyDisconnectReason.IDLE);
        manager.removeSession(null, EzyDisconnectReason.IDLE);

        session = manager.provideSession(EzyConnectionType.SOCKET.getName());
        session.setDelegate(new EzyAbstractSessionDelegate() {
        });
        session.setLoggedIn(true);
        manager.addLoggedInSession(session);
        assertEquals(manager.getLoggedInSessions(), Lists.newArrayList(session));

        session = manager.provideSession(EzyConnectionType.SOCKET.getName());
        session.setActivated(true);
        session.setLoggedIn(false);
        session.setCreationTime(System.currentTimeMillis() - 1000);
        session.setMaxWaitingTime(100);

        session = manager.provideSession(EzyConnectionType.SOCKET.getName());
        session.setLoggedIn(false);
        session.setCreationTime(System.currentTimeMillis());
        session.setMaxWaitingTime(10000);

        assert manager.getAllSessionCount() == 5;
        assert manager.getAliveSessionCount() == 5;
        assert manager.getLoggedInSessionCount() == 1;

        session = manager.provideSession(EzyConnectionType.SOCKET.getName());
        session.setActivated(true);
        session.setLoggedIn(true);
        session.setLastReadTime(0);
        session.setCreationTime(System.currentTimeMillis());
        session.setMaxWaitingTime(10000);

        try {
            manager.start();
        } catch (Exception e) {
            e.printStackTrace();
        }
        Thread.sleep(300);

        Object connection = new Object();
        EzyChannel channel = mock(EzyChannel.class);
        when(channel.getConnection()).thenReturn(connection);
        when(channel.getConnectionType()).thenReturn(EzyConnectionType.SOCKET.getName());
        session = manager.provideSession(channel);

        assert manager.getSession(session.getId()) == session;
        assert manager.getSession(connection) == session;

        manager.clearSession(session);

        Thread.sleep(300);

        manager.destroy();
    }

    @Test
    public void test1() {
        MyTestSessionManager manager =
            (MyTestSessionManager) new MyTestSessionManager.Builder()
                .tokenGenerator(() -> UUID.randomUUID().toString())
                .build();
        MyTestSession session = manager.provideSession(EzyConnectionType.SOCKET.getName());
        session.setLoggedIn(true);
        manager.addLoggedInSession(session);
        MyTestSession session2 = manager.provideSession(EzyConnectionType.SOCKET.getName());
        assert session.getId() != session2.getId();
        assertEquals(manager.getAllSessions(), Lists.newArrayList(session, session2));
    }

    @Test
    public void clearNullSessionTest() {
        // given
        MyTestSessionManager manager = new MyTestSessionManager.Builder()
            .build();

        // when
        // then
        manager.clearSession(null);
    }

    @Test
    public void checkMaxSessionsTest() {
        // given
        MyTestSessionManager manager = (MyTestSessionManager) new MyTestSessionManager.Builder()
            .maxSessions(0)
            .build();
        // when
        Throwable e = Asserts.assertThrows(() ->
            manager.provideSession(EzyConnectionType.SOCKET.getName())
        );

        // then
        Asserts.assertEquals(EzyMaxSessionException.class, e.getClass());
    }

    @Test
    public void isUnloggedInSessionTrueTest() {
        // given
        MyTestSessionManager manager = new MyTestSessionManager.Builder()
            .build();
        EzySession session = mock(EzySession.class);
        when(session.isLoggedIn()).thenReturn(false);
        when(session.isActivated()).thenReturn(true);
        when(session.getMaxWaitingTime()).thenReturn(0L);
        when(session.getCreationTime()).thenReturn(System.currentTimeMillis() + 1);

        // when
        Boolean result = MethodInvoker.create()
            .object(manager)
            .method("isUnloggedInSession")
            .param(EzySession.class, session)
            .invoke(Boolean.class);

        // then
        Asserts.assertTrue(result);
    }

    @Test
    public void isUnloggedInSessionFalseTest() {
        // given
        MyTestSessionManager manager = new MyTestSessionManager.Builder()
            .build();
        EzySession session = mock(EzySession.class);
        when(session.isLoggedIn()).thenReturn(false);
        when(session.isActivated()).thenReturn(true);
        when(session.getMaxWaitingTime()).thenReturn(1000L);
        when(session.getCreationTime()).thenReturn(System.currentTimeMillis() - 100L);

        // when
        Boolean result = MethodInvoker.create()
            .object(manager)
            .method("isUnloggedInSession")
            .param(EzySession.class, session)
            .invoke(Boolean.class);

        // then
        Asserts.assertFalse(result);
    }

    @Test
    public void ipConnectionLimitTest() {
        // given
        EzyIpConnectionLimiter limiter = new EzyIpConnectionLimiter(
            new EzyIpConnectionLimitSettingBuilder()
                .enable(true)
                .maxConnections(1)
                .maxNewConnectionsPerSecond(0)
                .build()
        );
        MyTestSessionManager manager = (MyTestSessionManager) MyTestSessionManager.builder()
            .ipConnectionLimiter(limiter)
            .build();
        EzyChannel channel1 = newChannel("10.0.0.1");
        EzyChannel channel2 = newChannel("10.0.0.1");

        // when
        MyTestSession session1 = manager.provideSession(channel1);
        Throwable e = Asserts.assertThrows(() -> manager.provideSession(channel2));

        // then
        Asserts.assertEqualsType(e, EzyMaxIpConnectionsException.class);
        Asserts.assertEquals(limiter.getConnectionCount("10.0.0.1"), 1);
        Asserts.assertNull(manager.getSession(channel2.getConnection()));

        manager.clearSession(session1);
        Asserts.assertEquals(limiter.getConnectionCount("10.0.0.1"), 0);
        manager.clearSession(session1);
        Asserts.assertEquals(limiter.getConnectionCount("10.0.0.1"), 0);

        MyTestSession session2 = manager.provideSession(channel2);
        Asserts.assertEquals(manager.getSession(channel2.getConnection()), session2);
        Asserts.assertEquals(limiter.getConnectionCount("10.0.0.1"), 1);
        manager.destroy();
    }

    @Test
    public void ipConnectionReleasedWhenMaxSessionsTest() {
        // given
        EzyIpConnectionLimiter limiter = new EzyIpConnectionLimiter(
            new EzyIpConnectionLimitSettingBuilder()
                .enable(true)
                .maxNewConnectionsPerSecond(0)
                .build()
        );
        MyTestSessionManager manager = (MyTestSessionManager) MyTestSessionManager.builder()
            .maxSessions(1)
            .ipConnectionLimiter(limiter)
            .build();
        manager.provideSession(newChannel("10.0.0.1"));

        // when
        Throwable e = Asserts.assertThrows(() ->
            manager.provideSession(newChannel("10.0.0.2"))
        );

        // then
        Asserts.assertEqualsType(e, EzyMaxSessionException.class);
        Asserts.assertEquals(limiter.getConnectionCount("10.0.0.1"), 1);
        Asserts.assertEquals(limiter.getConnectionCount("10.0.0.2"), 0);
        manager.destroy();
    }

    @Test
    public void ignoredIpConnectionTest() {
        // given
        EzyIpConnectionLimiter limiter = new EzyIpConnectionLimiter(
            new EzyIpConnectionLimitSettingBuilder()
                .enable(true)
                .maxConnections(1)
                .ignoredIp("10.0.0.9")
                .build()
        );
        MyTestSessionManager manager = (MyTestSessionManager) MyTestSessionManager.builder()
            .ipConnectionLimiter(limiter)
            .build();

        // when
        MyTestSession session1 = manager.provideSession(newChannel("10.0.0.9"));
        MyTestSession session2 = manager.provideSession(newChannel("10.0.0.9"));
        manager.clearSession(session1);

        // then
        Asserts.assertNotNull(session2);
        Asserts.assertEquals(limiter.getTrackedIpCount(), 0);
        manager.destroy();
    }

    @Test
    public void removeHandshakeTimeoutSessionTest() {
        // given
        MyTestSessionManager.Builder builder = new MyTestSessionManager.Builder() {
            @Override
            public MyTestSessionManager build() {
                this.tokenGenerator = new EzySimpleSessionTokenGenerator();
                return new HandshakeTimeoutSessionManager(this);
            }
        };
        MyTestSessionManager manager = builder.build();
        MyTestSession timeoutSession = manager.provideSession(newChannel("10.0.0.1"));
        timeoutSession.setProperty("handshakeTimeout", true);
        MyTestSession normalSession = manager.provideSession(newChannel("10.0.0.2"));
        List<MyTestSession> sessions = Arrays.asList(timeoutSession, normalSession);

        // when
        MethodInvoker.create()
            .object(manager)
            .method("checkAndRemoveSessions")
            .param(List.class, sessions)
            .call();

        // then
        Map<MyTestSession, EzyConstant> removedSessions =
            ((HandshakeTimeoutSessionManager) manager).removedSessions;
        Asserts.assertEquals(
            removedSessions.get(timeoutSession),
            EzyDisconnectReason.SSH_HANDSHAKE_FAILED
        );
        Asserts.assertNotEquals(
            removedSessions.get(normalSession),
            EzyDisconnectReason.SSH_HANDSHAKE_FAILED
        );
        manager.destroy();
    }

    private EzyChannel newChannel(String ip) {
        EzyChannel channel = mock(EzyChannel.class);
        when(channel.getConnection()).thenReturn(new Object());
        when(channel.getConnectionType()).thenReturn(EzyConnectionType.SOCKET.getName());
        when(channel.getClientAddress()).thenReturn(new InetSocketAddress(ip, 3005));
        return channel;
    }

    private static class HandshakeTimeoutSessionManager extends MyTestSessionManager {

        private final Map<MyTestSession, EzyConstant> removedSessions = new HashMap<>();

        protected HandshakeTimeoutSessionManager(Builder builder) {
            super(builder);
        }

        @Override
        public void removeSession(MyTestSession session, EzyConstant reason) {
            removedSessions.put(session, reason);
            super.removeSession(session, reason);
        }

        @Override
        protected boolean isHandshakeTimeoutSession(MyTestSession session) {
            return session.getProperty("handshakeTimeout") != null;
        }
    }
}
