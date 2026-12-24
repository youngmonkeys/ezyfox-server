package com.tvd12.ezyfoxserver.nio.testing.builder;

import com.tvd12.ezyfoxserver.nio.builder.impl.EzyWebSocketServerCreator;
import com.tvd12.ezyfoxserver.nio.builder.impl.EzyWebSocketServerCreator.HealthCheckServlet;
import com.tvd12.ezyfoxserver.nio.websocket.EzyWsHandler;
import com.tvd12.ezyfoxserver.setting.EzySimpleWebSocketSetting;
import com.tvd12.test.assertion.Asserts;
import com.tvd12.test.reflect.MethodInvoker;
import org.eclipse.jetty.websocket.servlet.ServletUpgradeRequest;
import org.eclipse.jetty.websocket.servlet.ServletUpgradeResponse;
import org.eclipse.jetty.websocket.servlet.WebSocketCreator;
import org.testng.annotations.Test;

import javax.servlet.ServletOutputStream;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Collections;
import java.util.HashSet;

import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

public class EzyWebSocketServerCreatorTest {

    @Test
    public void createManagementTest() {
        // given
        EzyWebSocketServerCreator creator = new EzyWebSocketServerCreator();
        EzySimpleWebSocketSetting webSocketSetting = new EzySimpleWebSocketSetting();
        webSocketSetting.setManagementEnable(true);

        creator.setting(webSocketSetting);

        // when
        creator.create();

        // then
        EzyWsHandler wsHandler = MethodInvoker.create()
            .object(creator)
            .method("newWsHandler")
            .invoke(EzyWsHandler.class);

        WebSocketCreator webSocketCreator = MethodInvoker.create()
            .object(creator)
            .method("newWebSocketCreator")
            .param(EzyWsHandler.class, wsHandler)
            .invoke(WebSocketCreator.class);
        Object webSocket = webSocketCreator.createWebSocket(
            mock(ServletUpgradeRequest.class),
            mock(ServletUpgradeResponse.class)
        );
        Asserts.assertEquals(webSocket, wsHandler);
    }

    @Test
    public void createWebSocketAllowedOriginTest() {
        // given
        EzyWebSocketServerCreator creator = newCreatorWithAllowedOrigins();
        EzyWsHandler wsHandler = mock(EzyWsHandler.class);
        WebSocketCreator webSocketCreator = newWebSocketCreator(creator, wsHandler);
        ServletUpgradeRequest request = mock(ServletUpgradeRequest.class);
        when(request.getOrigin()).thenReturn("https://Game.Example.com/");
        ServletUpgradeResponse response = mock(ServletUpgradeResponse.class);

        // when
        Object webSocket = webSocketCreator.createWebSocket(request, response);

        // then
        Asserts.assertEquals(webSocket, wsHandler);
        verifyNoMoreInteractions(response);
    }

    @Test
    public void createWebSocketRejectedOriginTest() throws Exception {
        // given
        EzyWebSocketServerCreator creator = newCreatorWithAllowedOrigins();
        EzyWsHandler wsHandler = mock(EzyWsHandler.class);
        WebSocketCreator webSocketCreator = newWebSocketCreator(creator, wsHandler);
        ServletUpgradeRequest request = mock(ServletUpgradeRequest.class);
        when(request.getOrigin()).thenReturn("https://evil.example.com");
        ServletUpgradeResponse response = mock(ServletUpgradeResponse.class);

        // when
        Object webSocket = webSocketCreator.createWebSocket(request, response);

        // then
        Asserts.assertNull(webSocket);
        verify(response, times(1)).sendForbidden("origin not allowed");
    }

    @Test
    public void createWebSocketRejectedOriginSendForbiddenErrorTest() throws Exception {
        // given
        EzyWebSocketServerCreator creator = newCreatorWithAllowedOrigins();
        EzyWsHandler wsHandler = mock(EzyWsHandler.class);
        WebSocketCreator webSocketCreator = newWebSocketCreator(creator, wsHandler);
        ServletUpgradeRequest request = mock(ServletUpgradeRequest.class);
        when(request.getOrigin()).thenReturn("https://evil.example.com");
        ServletUpgradeResponse response = mock(ServletUpgradeResponse.class);
        doThrow(new IOException("test")).when(response).sendForbidden("origin not allowed");

        // when
        Object webSocket = webSocketCreator.createWebSocket(request, response);

        // then
        Asserts.assertNull(webSocket);
        verify(response, times(1)).sendForbidden("origin not allowed");
    }

    private EzyWebSocketServerCreator newCreatorWithAllowedOrigins() {
        EzySimpleWebSocketSetting webSocketSetting = new EzySimpleWebSocketSetting();
        webSocketSetting.setAllowedOrigins(
            new HashSet<>(Collections.singletonList("https://game.example.com"))
        );
        return new EzyWebSocketServerCreator().setting(webSocketSetting);
    }

    private WebSocketCreator newWebSocketCreator(
        EzyWebSocketServerCreator creator,
        EzyWsHandler wsHandler
    ) {
        return MethodInvoker.create()
            .object(creator)
            .method("newWebSocketCreator")
            .param(EzyWsHandler.class, wsHandler)
            .invoke(WebSocketCreator.class);
    }

    @Test
    public void healthCheckServletTest() throws Exception {
        // given
        HealthCheckServlet sut = new HealthCheckServlet();

        HttpServletRequest request = mock(HttpServletRequest.class);
        HttpServletResponse response = mock(HttpServletResponse.class);
        ServletOutputStream outputStream = mock(ServletOutputStream.class);
        when(response.getOutputStream()).thenReturn(outputStream);

        // when
        MethodInvoker.create()
            .object(sut)
            .method("doGet")
            .param(HttpServletRequest.class, request)
            .param(HttpServletResponse.class, response)
            .call();

        // then
        verify(response, times(1)).setStatus(200);
        verify(response, times(1)).getOutputStream();
        verify(response, times(1))
            .setContentType("text/plain;charset=UTF-8");
        verify(outputStream, times(1))
            .write("OK".getBytes(StandardCharsets.UTF_8));

        verifyNoMoreInteractions(
            request,
            response,
            outputStream
        );
    }
}
