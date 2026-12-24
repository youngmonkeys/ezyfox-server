package com.tvd12.ezyfoxserver.testing.builder;

import com.tvd12.ezyfoxserver.EzySimpleServer;
import com.tvd12.ezyfoxserver.constant.SslType;
import com.tvd12.ezyfoxserver.setting.*;
import com.tvd12.ezyfoxserver.ssl.EzySslHandshakeSigner;
import com.tvd12.ezyfoxserver.testing.BaseCoreTest;
import com.tvd12.ezyfoxserver.testing.MyTestServerBootstrapBuilder;
import com.tvd12.test.assertion.Asserts;
import com.tvd12.test.reflect.MethodInvoker;
import com.tvd12.test.reflect.ReflectMethodUtil;
import org.testng.annotations.Test;

import javax.net.ssl.SSLContext;

public class EzyAbstractServerBootstrapBuilderTest extends BaseCoreTest {

    @Test
    public void test() {
        EzySimpleServer server = newServer();
        MyTestServerBootstrapBuilder builder =
            (MyTestServerBootstrapBuilder) new MyTestServerBootstrapBuilder()
                .server(server);
        //noinspection ConstantConditions
        Asserts.assertFalse(builder.equals(null));

        EzySslConfigSetting sslConfigSetting = server.getSettings()
            .getWebsocket()
            .getSslConfig();

        MethodInvoker.create()
            .object(builder)
            .method("newSslContext")
            .param(EzySslConfigSetting.class, sslConfigSetting)
            .invoke();

        MethodInvoker.create()
            .object(builder)
            .method("getSettings")
            .invoke();

        MethodInvoker.create()
            .object(builder)
            .method("getSocketSetting")
            .invoke();

        MethodInvoker.create()
            .object(builder)
            .method("getWebsocketSetting")
            .invoke();

        MethodInvoker.create()
            .object(builder)
            .method("getQueueCapacitySetting")
            .invoke();
    }

    @Test
    public void commonTest() {
        // given
        EzySimpleServer server = newServer();
        MyTestServerBootstrapBuilder builder =
            (MyTestServerBootstrapBuilder) new MyTestServerBootstrapBuilder()
                .server(server);

        // when
        EzyThreadPoolSizeSetting threadPoolSizeSetting =
            (EzyThreadPoolSizeSetting) ReflectMethodUtil.invokeMethod("getThreadPoolSizeSetting", builder);

        // then
        Asserts.assertEquals(server.getSettings().getThreadPoolSize(), threadPoolSizeSetting);
    }

    @Test
    public void newSslContextTest() {
        // given
        EzySimpleServer server = newServer();
        EzySimpleWebSocketSetting webSocketSetting =
            (EzySimpleWebSocketSetting) server.getSettings().getWebsocket();
        webSocketSetting.setSslActive(true);

        MyTestServerBootstrapBuilder builder =
            (MyTestServerBootstrapBuilder) new MyTestServerBootstrapBuilder()
                .server(server);

        EzySimpleSslConfigSetting setting = new EzySimpleSslConfigSetting();

        // when
        SSLContext sslContext = MethodInvoker.create()
            .object(builder)
            .method("newSslContext")
            .param(EzySslConfigSetting.class, setting)
            .invoke(SSLContext.class);

        Asserts.assertNotNull(sslContext);
    }

    @Test
    public void newSslContextCauseBySocketTest() {
        // given
        EzySimpleServer server = newServer();
        EzySimpleSocketSetting socketSetting =
            (EzySimpleSocketSetting) server.getSettings().getSocket();
        socketSetting.setSslActive(true);
        socketSetting.setSslType(SslType.CERTIFICATION);

        MyTestServerBootstrapBuilder builder =
            (MyTestServerBootstrapBuilder) new MyTestServerBootstrapBuilder()
                .server(server);

        EzySimpleSslConfigSetting setting = new EzySimpleSslConfigSetting();

        // when
        SSLContext sslContext = MethodInvoker.create()
            .object(builder)
            .method("newSslContext")
            .param(EzySslConfigSetting.class, setting)
            .invoke(SSLContext.class);

        Asserts.assertNotNull(sslContext);
    }

    @Test
    public void newSslHandshakeSignerTest() {
        // given
        EzySimpleServer server = newServer();
        EzySimpleSocketSetting socketSetting =
            (EzySimpleSocketSetting) server.getSettings().getSocket();
        socketSetting.setSslActive(true);
        socketSetting.setSslType(SslType.CUSTOMIZATION);
        socketSetting.setSslHandshakeSigning(true);

        MyTestServerBootstrapBuilder builder =
            (MyTestServerBootstrapBuilder) new MyTestServerBootstrapBuilder()
                .server(server);

        // when
        EzySslHandshakeSigner signer = invokeNewSslHandshakeSigner(
            builder,
            new EzySimpleSslConfigSetting()
        );

        // then
        Asserts.assertNotNull(signer);
        Asserts.assertTrue(signer.isActive());
    }

    @Test
    public void newSslHandshakeSignerSslConfigNullTest() {
        // given
        EzySimpleServer server = newServer();
        EzySimpleSocketSetting socketSetting =
            (EzySimpleSocketSetting) server.getSettings().getSocket();
        socketSetting.setSslActive(true);
        socketSetting.setSslType(SslType.CUSTOMIZATION);
        socketSetting.setSslHandshakeSigning(true);

        MyTestServerBootstrapBuilder builder =
            (MyTestServerBootstrapBuilder) new MyTestServerBootstrapBuilder()
                .server(server);

        // when
        EzySslHandshakeSigner signer = invokeNewSslHandshakeSigner(builder, null);

        // then
        Asserts.assertNull(signer);
    }

    @Test
    public void newSslHandshakeSignerSslInactiveTest() {
        // given
        EzySimpleServer server = newServer();
        EzySimpleSocketSetting socketSetting =
            (EzySimpleSocketSetting) server.getSettings().getSocket();
        socketSetting.setSslActive(false);
        socketSetting.setSslType(SslType.CUSTOMIZATION);
        socketSetting.setSslHandshakeSigning(true);

        MyTestServerBootstrapBuilder builder =
            (MyTestServerBootstrapBuilder) new MyTestServerBootstrapBuilder()
                .server(server);

        // when
        EzySslHandshakeSigner signer = invokeNewSslHandshakeSigner(
            builder,
            new EzySimpleSslConfigSetting()
        );

        // then
        Asserts.assertNull(signer);
    }

    @Test
    public void newSslHandshakeSignerCertificationSslTest() {
        // given
        EzySimpleServer server = newServer();
        EzySimpleSocketSetting socketSetting =
            (EzySimpleSocketSetting) server.getSettings().getSocket();
        socketSetting.setSslActive(true);
        socketSetting.setSslType(SslType.CERTIFICATION);
        socketSetting.setSslHandshakeSigning(true);

        MyTestServerBootstrapBuilder builder =
            (MyTestServerBootstrapBuilder) new MyTestServerBootstrapBuilder()
                .server(server);

        // when
        EzySslHandshakeSigner signer = invokeNewSslHandshakeSigner(
            builder,
            new EzySimpleSslConfigSetting()
        );

        // then
        Asserts.assertNull(signer);
    }

    @Test
    public void newSslHandshakeSignerSigningDisabledTest() {
        // given
        EzySimpleServer server = newServer();
        EzySimpleSocketSetting socketSetting =
            (EzySimpleSocketSetting) server.getSettings().getSocket();
        socketSetting.setSslActive(true);
        socketSetting.setSslType(SslType.CUSTOMIZATION);
        socketSetting.setSslHandshakeSigning(false);

        MyTestServerBootstrapBuilder builder =
            (MyTestServerBootstrapBuilder) new MyTestServerBootstrapBuilder()
                .server(server);

        // when
        EzySslHandshakeSigner signer = invokeNewSslHandshakeSigner(
            builder,
            new EzySimpleSslConfigSetting()
        );

        // then
        Asserts.assertNull(signer);
    }

    private static EzySslHandshakeSigner invokeNewSslHandshakeSigner(
        MyTestServerBootstrapBuilder builder,
        EzySslConfigSetting sslConfig
    ) {
        return MethodInvoker.create()
            .object(builder)
            .method("newSslHandshakeSigner")
            .param(EzySslConfigSetting.class, sslConfig)
            .invoke(EzySslHandshakeSigner.class);
    }
}
