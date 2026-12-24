package com.tvd12.ezyfoxserver.testing.controller;

import com.tvd12.ezyfox.constant.EzyConstant;
import com.tvd12.ezyfox.entity.EzyArray;
import com.tvd12.ezyfox.security.EzyBase64;
import com.tvd12.ezyfox.security.EzyKeysGenerator;
import com.tvd12.ezyfoxserver.EzyServer;
import com.tvd12.ezyfoxserver.constant.EzyCommand;
import com.tvd12.ezyfoxserver.constant.EzyConnectionType;
import com.tvd12.ezyfoxserver.constant.EzyEventType;
import com.tvd12.ezyfoxserver.context.EzyServerContext;
import com.tvd12.ezyfoxserver.controller.EzyHandshakeController;
import com.tvd12.ezyfoxserver.entity.EzyAbstractSession;
import com.tvd12.ezyfoxserver.entity.EzySession;
import com.tvd12.ezyfoxserver.event.EzyHandshakeEvent;
import com.tvd12.ezyfoxserver.request.EzyHandShakeRequest;
import com.tvd12.ezyfoxserver.request.EzyHandshakeParams;
import com.tvd12.ezyfoxserver.request.EzySimpleHandshakeRequest;
import com.tvd12.ezyfoxserver.response.EzyResponse;
import com.tvd12.ezyfoxserver.setting.EzySettings;
import com.tvd12.ezyfoxserver.setting.EzySocketSetting;
import com.tvd12.ezyfoxserver.ssl.EzySslHandshakeSigner;
import com.tvd12.ezyfoxserver.testing.ssl.EzySslHandshakeSignerTest;
import com.tvd12.test.assertion.Asserts;
import com.tvd12.test.performance.Performance;
import com.tvd12.test.util.RandomUtil;
import org.mockito.ArgumentCaptor;
import org.testng.annotations.Test;

import java.security.KeyPair;

import static org.mockito.Matchers.any;
import static org.mockito.Mockito.*;

public class EzyHandShakeControllerTest extends EzyBaseControllerTest {

    @Test
    public void test() {
        EzyServerContext ctx = newServerContext();
        EzySession session = newSession();
        EzyArray data = newHandShakeData();
        EzyHandshakeController controller = new EzyHandshakeController();
        EzySimpleHandshakeRequest request = new EzySimpleHandshakeRequest();
        request.deserializeParams(data);
        request.setSession(session);
        controller.handle(ctx, request);
    }

    @Test
    public void testDeserializeParamsPerformance() {
        EzyArray data = newHandShakeData();
        long time = Performance.create()
            .test(() -> {
                EzySimpleHandshakeRequest request = new EzySimpleHandshakeRequest();
                request.deserializeParams(data);
            })
            .getTime();
        System.out.println("testDeserializeParamsPerformance, time = " + time);
    }

    @Test
    public void handleAlreadyHandshakedTest() {
        // given
        EzyHandshakeController sut = new EzyHandshakeController();
        EzyServerContext serverContext = mock(EzyServerContext.class);
        EzyHandShakeRequest request = mock(EzyHandShakeRequest.class);

        EzyHandshakeParams params = mock(EzyHandshakeParams.class);
        when(request.getParams()).thenReturn(params);
        String clientId = RandomUtil.randomShortHexString();
        when(params.getClientId()).thenReturn(clientId);

        EzyAbstractSession session = spy(EzyAbstractSession.class);
        when(session.getConnectionType()).thenReturn(EzyConnectionType.WEBSOCKET.getName());
        when(request.getSession()).thenReturn(session);

        sut.handle(serverContext, request);

        // when
        sut.handle(serverContext, request);

        // then
        Asserts.assertTrue(session.isHandshaked());
        verify(session, times(1)).setClientId(clientId);
        verify(serverContext, times(1)).handleEvent(
            any(EzyConstant.class),
            any(EzyHandshakeEvent.class)
        );
        verify(serverContext, times(1)).send(
            any(EzyResponse.class),
            any(EzySession.class),
            anyBoolean()
        );
    }

    @Test
    public void resetHandshakedOnDestroyTest() {
        // given
        EzyAbstractSession session = spy(EzyAbstractSession.class);
        Asserts.assertTrue(session.markHandshaked());
        Asserts.assertFalse(session.markHandshaked());

        // when
        session.destroy();

        // then
        Asserts.assertFalse(session.isHandshaked());
    }

    @Test
    public void handleSocketSSLTest() {
        // given
        EzyHandshakeController sut = new EzyHandshakeController();
        EzyServerContext serverContext = mock(EzyServerContext.class);
        EzyHandShakeRequest request = mock(EzyHandShakeRequest.class);

        EzyHandshakeParams params = mock(EzyHandshakeParams.class);
        when(request.getParams()).thenReturn(params);

        EzySession session = spy(EzyAbstractSession.class);
        when(session.getConnectionType()).thenReturn(EzyConnectionType.SOCKET.getName());
        when(request.getSession()).thenReturn(session);

        EzyServer server = mock(EzyServer.class);
        EzySettings settings = mock(EzySettings.class);
        EzySocketSetting socketSetting = mock(EzySocketSetting.class);
        when(settings.getSocket()).thenReturn(socketSetting);
        when(socketSetting.isCustomizationSslActive()).thenReturn(true);
        when(serverContext.getServer()).thenReturn(server);
        when(server.getSettings()).thenReturn(settings);

        String clientId = RandomUtil.randomShortHexString();
        String clientType = RandomUtil.randomShortAlphabetString();
        String clientVersion = RandomUtil.randomShortAlphabetString();
        String reconnectToken = RandomUtil.randomShortHexString();
        KeyPair keyPair = EzyKeysGenerator.builder()
            .build()
            .generate();
        byte[] clientKey = keyPair.getPublic().getEncoded();
        when(params.getClientId()).thenReturn(clientId);
        when(params.getClientKey()).thenReturn(clientKey);
        when(params.getClientType()).thenReturn(clientType);
        when(params.getClientVersion()).thenReturn(clientVersion);
        when(params.getReconnectToken()).thenReturn(reconnectToken);
        when(params.isEnableEncryption()).thenReturn(true);

        // when
        sut.handle(serverContext, request);

        // then
        verify(socketSetting, times(1)).isCustomizationSslActive();
        verify(session, times(1)).setClientId(clientId);
        verify(session, times(1)).setClientKey(clientKey);
        verify(session, times(1)).setClientType(clientType);
        verify(session, times(1)).setClientVersion(clientVersion);
        verify(session, times(1)).setSessionKey(any(byte[].class));
        Asserts.assertNotNull(session.getSessionKey());
    }

    @Test
    public void handleSocketSSLWithSignerTest() throws Exception {
        // given
        EzyHandshakeController sut = new EzyHandshakeController();
        EzyServerContext serverContext = mock(EzyServerContext.class);
        EzyHandShakeRequest request = mock(EzyHandShakeRequest.class);

        EzyHandshakeParams params = mock(EzyHandshakeParams.class);
        when(request.getParams()).thenReturn(params);

        EzySession session = spy(EzyAbstractSession.class);
        when(session.getConnectionType()).thenReturn(EzyConnectionType.SOCKET.getName());
        when(request.getSession()).thenReturn(session);

        EzyServer server = mock(EzyServer.class);
        EzySettings settings = mock(EzySettings.class);
        EzySocketSetting socketSetting = mock(EzySocketSetting.class);
        when(settings.getSocket()).thenReturn(socketSetting);
        when(socketSetting.isCustomizationSslActive()).thenReturn(true);
        when(serverContext.getServer()).thenReturn(server);
        when(server.getSettings()).thenReturn(settings);

        EzySslHandshakeSigner signer = new EzySslHandshakeSigner(EzySslHandshakeSignerTest::newSslConfig);
        signer.reload();
        when(serverContext.getProperty(EzySslHandshakeSigner.class)).thenReturn(signer);

        KeyPair keyPair = EzyKeysGenerator.builder()
            .build()
            .generate();
        byte[] clientKey = keyPair.getPublic().getEncoded();
        when(params.getClientId()).thenReturn(RandomUtil.randomShortHexString());
        when(params.getClientKey()).thenReturn(clientKey);
        when(params.getClientType()).thenReturn(RandomUtil.randomShortAlphabetString());
        when(params.getClientVersion()).thenReturn(RandomUtil.randomShortAlphabetString());
        when(params.getReconnectToken()).thenReturn(RandomUtil.randomShortHexString());
        when(params.isEnableEncryption()).thenReturn(true);

        // when
        sut.handle(serverContext, request);

        // then
        ArgumentCaptor<EzyResponse> responseCaptor = ArgumentCaptor.forClass(EzyResponse.class);
        verify(serverContext, times(1)).send(responseCaptor.capture(), any(EzySession.class), anyBoolean());
        EzyArray data = responseCaptor.getValue().serialize().get(1, EzyArray.class);
        byte[] proof = data.get(0, byte[].class);
        byte[] encryptedSessionKey = data.get(3, byte[].class);
        Asserts.assertEquals(proof, session.getPublicKey());
        EzySslHandshakeSignerTest.verifyProof(proof, clientKey, encryptedSessionKey);
        verify(serverContext, times(1)).getProperty(EzySslHandshakeSigner.class);
    }

    @Test
    public void handleSocketSSLWithSignerButNoClientKeyTest() {
        // given
        EzyHandshakeController sut = new EzyHandshakeController();
        EzyServerContext serverContext = mock(EzyServerContext.class);
        EzyHandShakeRequest request = mock(EzyHandShakeRequest.class);

        EzyHandshakeParams params = mock(EzyHandshakeParams.class);
        when(request.getParams()).thenReturn(params);

        EzySession session = spy(EzyAbstractSession.class);
        when(session.getConnectionType()).thenReturn(EzyConnectionType.SOCKET.getName());
        when(request.getSession()).thenReturn(session);

        EzyServer server = mock(EzyServer.class);
        EzySettings settings = mock(EzySettings.class);
        EzySocketSetting socketSetting = mock(EzySocketSetting.class);
        when(settings.getSocket()).thenReturn(socketSetting);
        when(socketSetting.isCustomizationSslActive()).thenReturn(true);
        when(serverContext.getServer()).thenReturn(server);
        when(server.getSettings()).thenReturn(settings);

        EzySslHandshakeSigner signer = new EzySslHandshakeSigner(EzySslHandshakeSignerTest::newSslConfig);
        signer.reload();
        when(serverContext.getProperty(EzySslHandshakeSigner.class)).thenReturn(signer);
        when(params.isEnableEncryption()).thenReturn(true);

        // when
        sut.handle(serverContext, request);

        // then
        Asserts.assertNull(session.getPublicKey());
        verify(serverContext, times(0)).getProperty(EzySslHandshakeSigner.class);
    }

    @Test
    public void handleSocketSSLButWebsocketTest() {
        // given
        EzyHandshakeController sut = new EzyHandshakeController();
        EzyServerContext serverContext = mock(EzyServerContext.class);
        EzyHandShakeRequest request = mock(EzyHandShakeRequest.class);

        EzyHandshakeParams params = mock(EzyHandshakeParams.class);
        when(request.getParams()).thenReturn(params);

        EzySession session = spy(EzyAbstractSession.class);
        when(session.getConnectionType()).thenReturn(EzyConnectionType.WEBSOCKET.getName());
        when(request.getSession()).thenReturn(session);

        // when
        sut.handle(serverContext, request);

        // then
        Asserts.assertNull(session.getSessionKey());
    }

    @Test
    public void handleSocketSSLButExtendedConnectionTypeTest() {
        // given
        EzyHandshakeController sut = new EzyHandshakeController();
        EzyServerContext serverContext = mock(EzyServerContext.class);
        EzyHandShakeRequest request = mock(EzyHandShakeRequest.class);

        EzyHandshakeParams params = mock(EzyHandshakeParams.class);
        when(params.isEnableEncryption()).thenReturn(true);
        when(request.getParams()).thenReturn(params);

        EzySession session = spy(EzyAbstractSession.class);
        when(session.getConnectionType()).thenReturn("MQTT");
        when(request.getSession()).thenReturn(session);

        // when
        sut.handle(serverContext, request);

        // then
        verify(serverContext, never()).getServer();
        Asserts.assertNull(session.getSessionKey());
    }

    @Test
    public void handleSocketSSLButEventNoEncryptionTest() {
        // given
        EzyHandshakeController sut = new EzyHandshakeController();
        EzyServerContext serverContext = mock(EzyServerContext.class);
        EzyHandShakeRequest request = mock(EzyHandShakeRequest.class);

        EzyHandshakeParams params = mock(EzyHandshakeParams.class);
        when(request.getParams()).thenReturn(params);

        EzySession session = spy(EzyAbstractSession.class);
        when(session.getConnectionType()).thenReturn(EzyConnectionType.SOCKET.getName());
        when(request.getSession()).thenReturn(session);

        EzyServer server = mock(EzyServer.class);
        EzySettings settings = mock(EzySettings.class);
        EzySocketSetting socketSetting = mock(EzySocketSetting.class);
        when(settings.getSocket()).thenReturn(socketSetting);
        when(socketSetting.isCustomizationSslActive()).thenReturn(true);
        when(serverContext.getServer()).thenReturn(server);
        when(server.getSettings()).thenReturn(settings);

        when(params.isEnableEncryption()).thenReturn(false);

        // when
        sut.handle(serverContext, request);

        // then
        Asserts.assertNull(session.getSessionKey());
    }

    @Test
    public void handleSocketSSLButClientKeyNullTest() {
        // given
        EzyHandshakeController sut = new EzyHandshakeController();
        EzyServerContext serverContext = mock(EzyServerContext.class);
        EzyHandShakeRequest request = mock(EzyHandShakeRequest.class);

        EzyHandshakeParams params = mock(EzyHandshakeParams.class);
        when(request.getParams()).thenReturn(params);

        EzySession session = spy(EzyAbstractSession.class);
        when(session.getConnectionType()).thenReturn(EzyConnectionType.SOCKET.getName());
        when(request.getSession()).thenReturn(session);

        EzyServer server = mock(EzyServer.class);
        EzySettings settings = mock(EzySettings.class);
        EzySocketSetting socketSetting = mock(EzySocketSetting.class);
        when(settings.getSocket()).thenReturn(socketSetting);
        when(socketSetting.isCustomizationSslActive()).thenReturn(true);
        when(serverContext.getServer()).thenReturn(server);
        when(server.getSettings()).thenReturn(settings);

        String clientId = RandomUtil.randomShortHexString();
        String clientType = RandomUtil.randomShortAlphabetString();
        String clientVersion = RandomUtil.randomShortAlphabetString();
        String reconnectToken = RandomUtil.randomShortHexString();
        when(params.getClientId()).thenReturn(clientId);
        when(params.getClientKey()).thenReturn(null);
        when(params.getClientType()).thenReturn(clientType);
        when(params.getClientVersion()).thenReturn(clientVersion);
        when(params.getReconnectToken()).thenReturn(reconnectToken);
        when(params.isEnableEncryption()).thenReturn(true);

        // when
        sut.handle(serverContext, request);

        // then
        verify(session, times(1)).setClientId(clientId);
        verify(session, times(1)).setClientKey(null);
        verify(session, times(1)).setClientType(clientType);
        verify(session, times(1)).setClientVersion(clientVersion);
        verify(session, times(1)).setSessionKey(any(byte[].class));
    }

    @Test
    public void handleSocketSSLButClientKeyEmptyTest() {
        // given
        EzyHandshakeController sut = new EzyHandshakeController();
        EzyServerContext serverContext = mock(EzyServerContext.class);
        EzyHandShakeRequest request = mock(EzyHandShakeRequest.class);

        EzyHandshakeParams params = mock(EzyHandshakeParams.class);
        when(request.getParams()).thenReturn(params);

        EzySession session = spy(EzyAbstractSession.class);
        when(session.getConnectionType()).thenReturn(EzyConnectionType.SOCKET.getName());
        when(request.getSession()).thenReturn(session);

        EzyServer server = mock(EzyServer.class);
        EzySettings settings = mock(EzySettings.class);
        EzySocketSetting socketSetting = mock(EzySocketSetting.class);
        when(settings.getSocket()).thenReturn(socketSetting);
        when(socketSetting.isCustomizationSslActive()).thenReturn(true);
        when(serverContext.getServer()).thenReturn(server);
        when(server.getSettings()).thenReturn(settings);

        String clientId = RandomUtil.randomShortHexString();
        String clientType = RandomUtil.randomShortAlphabetString();
        String clientVersion = RandomUtil.randomShortAlphabetString();
        String reconnectToken = RandomUtil.randomShortHexString();
        byte[] clientKey = new byte[0];
        when(params.getClientId()).thenReturn(clientId);
        when(params.getClientKey()).thenReturn(clientKey);
        when(params.getClientType()).thenReturn(clientType);
        when(params.getClientVersion()).thenReturn(clientVersion);
        when(params.getReconnectToken()).thenReturn(reconnectToken);
        when(params.isEnableEncryption()).thenReturn(true);

        // when
        sut.handle(serverContext, request);

        // then
        verify(session, times(1)).setClientId(clientId);
        verify(session, times(1)).setClientKey(clientKey);
        verify(session, times(1)).setClientType(clientType);
        verify(session, times(1)).setClientVersion(clientVersion);
        verify(session, times(1)).setSessionKey(any(byte[].class));
    }

    @Test
    public void handleSocketSSLButInvalidClientKeyEmptyTest() {
        // given
        EzyHandshakeController sut = new EzyHandshakeController();
        EzyServerContext serverContext = mock(EzyServerContext.class);
        EzyHandShakeRequest request = mock(EzyHandShakeRequest.class);

        EzyHandshakeParams params = mock(EzyHandshakeParams.class);
        when(request.getParams()).thenReturn(params);

        EzySession session = spy(EzyAbstractSession.class);
        when(session.getConnectionType()).thenReturn(EzyConnectionType.SOCKET.getName());
        when(request.getSession()).thenReturn(session);

        EzyServer server = mock(EzyServer.class);
        EzySettings settings = mock(EzySettings.class);
        EzySocketSetting socketSetting = mock(EzySocketSetting.class);
        when(settings.getSocket()).thenReturn(socketSetting);
        when(socketSetting.isCustomizationSslActive()).thenReturn(true);
        when(serverContext.getServer()).thenReturn(server);
        when(server.getSettings()).thenReturn(settings);

        String clientId = RandomUtil.randomShortHexString();
        String clientType = RandomUtil.randomShortAlphabetString();
        String clientVersion = RandomUtil.randomShortAlphabetString();
        String reconnectToken = RandomUtil.randomShortHexString();
        byte[] clientKey = new byte[]{1, 2, 3};
        when(params.getClientId()).thenReturn(clientId);
        when(params.getClientKey()).thenReturn(clientKey);
        when(params.getClientType()).thenReturn(clientType);
        when(params.getClientVersion()).thenReturn(clientVersion);
        when(params.getReconnectToken()).thenReturn(reconnectToken);
        when(params.isEnableEncryption()).thenReturn(true);

        // when
        sut.handle(serverContext, request);

        // then
        verify(session, times(1)).setClientId(clientId);
        verify(session, times(1)).setClientKey(clientKey);
        verify(session, times(1)).setClientType(clientType);
        verify(session, times(1)).setClientVersion(clientVersion);
        verify(session, times(1)).setSessionKey(any(byte[].class));
    }

    @Test
    public void handleSocketSSLButSessionKeyNotNullTest() {
        // given
        EzyHandshakeController sut = new EzyHandshakeController();
        byte[] sessionKey = RandomUtil.randomShortAlphabetString()
            .getBytes();
        byte[] encryptedSessionKey = RandomUtil.randomShortAlphabetString()
            .getBytes();
        EzyServerContext serverContext = mock(EzyServerContext.class);
        doAnswer(it -> {
            EzyHandshakeEvent event = it.getArgumentAt(1, EzyHandshakeEvent.class);
            event.setSessionKey(sessionKey);
            event.setEncryptedSessionKey(encryptedSessionKey);
            return null;
        }).when(serverContext).handleEvent(
            any(EzyEventType.class),
            any(EzyHandshakeEvent.class)
        );
        EzyHandShakeRequest request = mock(EzyHandShakeRequest.class);

        EzyHandshakeParams params = mock(EzyHandshakeParams.class);
        when(request.getParams()).thenReturn(params);

        EzySession session = spy(EzyAbstractSession.class);
        when(session.getConnectionType()).thenReturn(EzyConnectionType.SOCKET.getName());
        when(request.getSession()).thenReturn(session);

        EzyServer server = mock(EzyServer.class);
        EzySettings settings = mock(EzySettings.class);
        EzySocketSetting socketSetting = mock(EzySocketSetting.class);
        when(settings.getSocket()).thenReturn(socketSetting);
        when(socketSetting.isCustomizationSslActive()).thenReturn(true);
        when(serverContext.getServer()).thenReturn(server);
        when(server.getSettings()).thenReturn(settings);

        String clientId = RandomUtil.randomShortHexString();
        String clientType = RandomUtil.randomShortAlphabetString();
        String clientVersion = RandomUtil.randomShortAlphabetString();
        String reconnectToken = RandomUtil.randomShortHexString();
        KeyPair keyPair = EzyKeysGenerator.builder()
            .build()
            .generate();
        byte[] clientKey = keyPair.getPublic().getEncoded();
        when(params.getClientId()).thenReturn(clientId);
        when(params.getClientKey()).thenReturn(clientKey);
        when(params.getClientType()).thenReturn(clientType);
        when(params.getClientVersion()).thenReturn(clientVersion);
        when(params.getReconnectToken()).thenReturn(reconnectToken);
        when(params.isEnableEncryption()).thenReturn(true);

        // when
        sut.handle(serverContext, request);

        // then
        verify(serverContext, times(1)).handleEvent(
            any(EzyEventType.class),
            any(EzyHandshakeEvent.class)
        );
        verify(serverContext, times(1)).send(
            any(com.tvd12.ezyfoxserver.response.EzyResponse.class),
            any(EzySession.class),
            any(boolean.class)
        );
        verify(session, times(1)).setClientId(clientId);
        verify(session, times(1)).setClientKey(clientKey);
        verify(session, times(1)).setClientType(clientType);
        verify(session, times(1)).setClientVersion(clientVersion);
        verify(session, times(1)).setSessionKey(sessionKey);
    }

    private EzyArray newHandShakeData() {
        KeyPair keyPair = newRSAKeys();
        return newArrayBuilder()
            .append("android#1")
            .append(EzyBase64.encode2utf(keyPair.getPublic().getEncoded()))
            .append("android")
            .append("1.0.0")
            .append(true)
            .append("reconnectToken#1")
            .build();
    }

    @Override
    protected EzySession newSession() {
        KeyPair keyPair = newRSAKeys();
        EzySession session = super.newSession();
        session.setToken("reconnectToken#1");
        session.setPublicKey(keyPair.getPublic().getEncoded());
        return session;
    }

    @Override
    protected EzyConstant getCommand() {
        return EzyCommand.HANDSHAKE;
    }

    @Test
    public void signHandshakeTest() throws Exception {
        // given
        TestHandshakeController sut = new TestHandshakeController();
        EzyServerContext serverContext = mock(EzyServerContext.class);
        EzySession session = mock(EzySession.class);
        EzySslHandshakeSigner signer = mock(EzySslHandshakeSigner.class);
        when(signer.isActive()).thenReturn(true);
        byte[] proof = new byte[] {9, 9};
        when(signer.sign(any(byte[].class), any(byte[].class))).thenReturn(proof);
        when(serverContext.getProperty(EzySslHandshakeSigner.class)).thenReturn(signer);
        byte[] clientKey = new byte[] {1, 2};
        byte[] sessionKey = new byte[] {3, 4};
        byte[] encryptedSessionKey = new byte[] {5, 6};

        // when
        sut.signHandshake(serverContext, session, clientKey, sessionKey, encryptedSessionKey);
        sut.signHandshake(serverContext, session, clientKey, sessionKey, encryptedSessionKey);

        // then
        verify(session, times(2)).setPublicKey(proof);
        verify(signer, times(2)).sign(clientKey, encryptedSessionKey);
        verify(serverContext, times(1)).getProperty(EzySslHandshakeSigner.class);
    }

    @Test
    public void signHandshakeClientKeyNullTest() {
        assertSignHandshakeSkipped(null, new byte[] {3}, new byte[] {5});
    }

    @Test
    public void signHandshakeClientKeyEmptyTest() {
        assertSignHandshakeSkipped(new byte[0], new byte[] {3}, new byte[] {5});
    }

    @Test
    public void signHandshakeEncryptedSessionKeyNullTest() {
        assertSignHandshakeSkipped(new byte[] {1}, new byte[] {3}, null);
    }

    @Test
    public void signHandshakeSessionKeyNotEncryptedTest() {
        assertSignHandshakeSkipped(new byte[] {1}, new byte[] {3, 4}, new byte[] {3, 4});
    }

    @Test
    public void signHandshakeSignerNullTest() {
        // given
        TestHandshakeController sut = new TestHandshakeController();
        EzyServerContext serverContext = mock(EzyServerContext.class);
        EzySession session = mock(EzySession.class);

        // when
        sut.signHandshake(serverContext, session, new byte[] {1}, new byte[] {3}, new byte[] {5});
        sut.signHandshake(serverContext, session, new byte[] {1}, new byte[] {3}, new byte[] {5});

        // then
        verify(session, times(0)).setPublicKey(any(byte[].class));
        verify(serverContext, times(2)).getProperty(EzySslHandshakeSigner.class);
    }

    @Test
    public void signHandshakeSignerInactiveTest() throws Exception {
        // given
        TestHandshakeController sut = new TestHandshakeController();
        EzyServerContext serverContext = mock(EzyServerContext.class);
        EzySession session = mock(EzySession.class);
        EzySslHandshakeSigner signer = mock(EzySslHandshakeSigner.class);
        when(signer.isActive()).thenReturn(false);
        when(serverContext.getProperty(EzySslHandshakeSigner.class)).thenReturn(signer);

        // when
        sut.signHandshake(serverContext, session, new byte[] {1}, new byte[] {3}, new byte[] {5});

        // then
        verify(session, times(0)).setPublicKey(any(byte[].class));
        verify(signer, times(1)).isActive();
        verify(signer, times(0)).sign(any(byte[].class), any(byte[].class));
    }

    @Test
    public void signHandshakeSignErrorTest() throws Exception {
        // given
        TestHandshakeController sut = new TestHandshakeController();
        EzyServerContext serverContext = mock(EzyServerContext.class);
        EzySession session = mock(EzySession.class);
        EzySslHandshakeSigner signer = mock(EzySslHandshakeSigner.class);
        when(signer.isActive()).thenReturn(true);
        when(signer.sign(any(byte[].class), any(byte[].class))).thenThrow(new Exception("test"));
        when(serverContext.getProperty(EzySslHandshakeSigner.class)).thenReturn(signer);

        // when
        sut.signHandshake(serverContext, session, new byte[] {1}, new byte[] {3}, new byte[] {5});

        // then
        verify(session, times(0)).setPublicKey(any(byte[].class));
        verify(signer, times(1)).sign(any(byte[].class), any(byte[].class));
    }

    private static void assertSignHandshakeSkipped(
        byte[] clientKey,
        byte[] sessionKey,
        byte[] encryptedSessionKey
    ) {
        // given
        TestHandshakeController sut = new TestHandshakeController();
        EzyServerContext serverContext = mock(EzyServerContext.class);
        EzySession session = mock(EzySession.class);

        // when
        sut.signHandshake(serverContext, session, clientKey, sessionKey, encryptedSessionKey);

        // then
        verify(session, times(0)).setPublicKey(any(byte[].class));
        verify(serverContext, times(0)).getProperty(EzySslHandshakeSigner.class);
    }

    private static class TestHandshakeController extends EzyHandshakeController {

        @Override
        public void signHandshake(
            EzyServerContext ctx,
            EzySession session,
            byte[] clientKey,
            byte[] sessionKey,
            byte[] encryptedSessionKey
        ) {
            super.signHandshake(ctx, session, clientKey, sessionKey, encryptedSessionKey);
        }
    }

    @Test
    public void handleCompressionTest() {
        Asserts.assertTrue(handleCompression(EzyConnectionType.SOCKET, true, true));
        Asserts.assertFalse(handleCompression(EzyConnectionType.SOCKET, false, true));
        Asserts.assertFalse(handleCompression(EzyConnectionType.SOCKET, true, false));
        Asserts.assertFalse(handleCompression(EzyConnectionType.WEBSOCKET, true, true));
    }

    private boolean handleCompression(
        EzyConnectionType connectionType,
        boolean clientEnableCompression,
        boolean serverCompressionEnable
    ) {
        EzyHandshakeController sut = new EzyHandshakeController();
        EzyServerContext serverContext = mock(EzyServerContext.class);
        EzyHandShakeRequest request = mock(EzyHandShakeRequest.class);

        EzyHandshakeParams params = mock(EzyHandshakeParams.class);
        when(params.isEnableCompression()).thenReturn(clientEnableCompression);
        when(request.getParams()).thenReturn(params);

        EzySession session = spy(EzyAbstractSession.class);
        when(session.getConnectionType()).thenReturn(connectionType.getName());
        when(request.getSession()).thenReturn(session);

        EzyServer server = mock(EzyServer.class);
        EzySettings settings = mock(EzySettings.class);
        EzySocketSetting socketSetting = mock(EzySocketSetting.class);
        when(settings.getSocket()).thenReturn(socketSetting);
        when(socketSetting.isCompressionEnable()).thenReturn(serverCompressionEnable);
        when(serverContext.getServer()).thenReturn(server);
        when(server.getSettings()).thenReturn(settings);

        sut.handle(serverContext, request);

        ArgumentCaptor<EzyResponse> responseCaptor = ArgumentCaptor.forClass(EzyResponse.class);
        verify(serverContext, times(1)).send(responseCaptor.capture(), any(EzySession.class), anyBoolean());
        EzyArray responseParams = responseCaptor.getValue().serialize().get(1, EzyArray.class);
        Asserts.assertEquals(responseParams.get(4, boolean.class), session.isCompressionEnable());
        return session.isCompressionEnable();
    }
}
