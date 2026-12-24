package com.tvd12.ezyfoxserver.nio.testing.socket;

import com.tvd12.ezyfox.codec.*;
import com.tvd12.ezyfox.collect.Sets;
import com.tvd12.ezyfox.concurrent.EzyExecutors;
import com.tvd12.ezyfox.factory.EzyEntityFactory;
import com.tvd12.ezyfoxserver.EzySimpleServer;
import com.tvd12.ezyfoxserver.codec.EzyCodecFactory;
import com.tvd12.ezyfoxserver.constant.EzyCommand;
import com.tvd12.ezyfoxserver.constant.EzyConnectionType;
import com.tvd12.ezyfoxserver.context.EzySimpleServerContext;
import com.tvd12.ezyfoxserver.exception.EzyMaxIpConnectionsException;
import com.tvd12.ezyfoxserver.exception.EzyMaxSessionException;
import com.tvd12.ezyfoxserver.nio.builder.impl.EzyHandlerGroupBuilderFactoryImpl;
import com.tvd12.ezyfoxserver.nio.entity.EzyNioSession;
import com.tvd12.ezyfoxserver.nio.factory.EzyHandlerGroupBuilderFactory;
import com.tvd12.ezyfoxserver.nio.handler.EzyNioHandlerGroup;
import com.tvd12.ezyfoxserver.nio.socket.EzyNioSocketAcceptor;
import com.tvd12.ezyfoxserver.nio.wrapper.EzyHandlerGroupManager;
import com.tvd12.ezyfoxserver.nio.wrapper.EzyNioSessionManager;
import com.tvd12.ezyfoxserver.nio.wrapper.impl.EzyHandlerGroupManagerImpl;
import com.tvd12.ezyfoxserver.nio.wrapper.impl.EzyNioSessionManagerImpl;
import com.tvd12.ezyfoxserver.service.impl.EzySimpleSessionTokenGenerator;
import com.tvd12.ezyfoxserver.setting.EzySimpleSessionManagementSetting;
import com.tvd12.ezyfoxserver.setting.EzySimpleSettings;
import com.tvd12.ezyfoxserver.setting.EzySimpleStreamingSetting;
import com.tvd12.ezyfoxserver.socket.*;
import com.tvd12.ezyfoxserver.statistics.EzySimpleStatistics;
import com.tvd12.ezyfoxserver.statistics.EzyStatistics;
import com.tvd12.test.base.BaseTest;
import com.tvd12.test.reflect.FieldUtil;
import com.tvd12.test.reflect.MethodInvoker;
import org.testng.annotations.Test;

import java.io.IOException;
import java.net.Socket;
import java.nio.ByteBuffer;
import java.nio.channels.SelectionKey;
import java.nio.channels.Selector;
import java.nio.channels.ServerSocketChannel;
import java.nio.channels.SocketChannel;
import java.nio.channels.spi.AbstractSelector;
import java.nio.channels.spi.SelectorProvider;
import java.util.List;
import java.util.Queue;
import java.util.concurrent.ExecutorService;

import static org.mockito.Matchers.any;
import static org.mockito.Mockito.*;

public class EzyNioSocketAcceptorTest extends BaseTest {

    @Test
    public void test() throws Exception {
        EzyHandlerGroupManager handlerGroupManager = newHandlerGroupManager();

        Selector ownSelector = spy(ExSelector.class);
        SelectionKey selectionKey1 = spy(ExSelectionKey.class);
        SelectionKey selectionKey2 = spy(ExSelectionKey.class);
        when(ownSelector.selectedKeys()).thenReturn(Sets.newHashSet(
            selectionKey1, selectionKey2));
        when(selectionKey1.isValid()).thenReturn(true);
        when(selectionKey1.readyOps()).thenReturn(SelectionKey.OP_ACCEPT);
        ExServerSocketChannel serverChannel1 = spy(ExServerSocketChannel.class);
        when(selectionKey1.channel()).thenReturn(serverChannel1);
        SocketChannel channel1 = spy(ExSocketChannel.class);
        when(serverChannel1.accept()).thenReturn(channel1);
        Socket socket1 = new Socket();
        when(channel1.socket()).thenReturn(socket1);

        Selector readSelector = spy(ExSelector.class);

        channel1.configureBlocking(false);
        when(channel1.register(readSelector, SelectionKey.OP_READ)).thenReturn(selectionKey1);

        EzyNioSocketAcceptor acceptor = new EzyNioSocketAcceptor();
        acceptor.setHandlerGroupManager(handlerGroupManager);
        acceptor.setOwnSelector(ownSelector);
        acceptor.setReadSelector(readSelector);
        acceptor.handleEvent();
        List<SocketChannel> acceptableConnections = FieldUtil.getFieldValue(acceptor, "acceptableConnections");
        assert acceptableConnections.size() == 1;
        acceptor.handleAcceptableConnections();
        assert acceptableConnections.size() == 0;
    }

    @Test
    public void handleEventExceptionCase() throws Exception {
        // given
        EzyNioSocketAcceptor instance = new  EzyNioSocketAcceptor();

        Selector ownSelector = mock(Selector.class);
        IOException error = new IOException("test");
        when(ownSelector.select()).thenThrow(error);
        instance.setOwnSelector(ownSelector);

        // when
        instance.handleEvent();

        // then
        verify(ownSelector, times(1)).select();
        verifyNoMoreInteractions(ownSelector);
    }

    @Test
    public void acceptConnectionExceptionCase() throws Exception {
        EzyHandlerGroupManager handlerGroupManager = newHandlerGroupManager();

        Selector ownSelector = spy(ExSelector.class);
        SelectionKey selectionKey1 = spy(ExSelectionKey.class);
        SelectionKey selectionKey2 = spy(ExSelectionKey.class);
        when(ownSelector.selectedKeys()).thenReturn(Sets.newHashSet(
            selectionKey1, selectionKey2));
        when(selectionKey1.isValid()).thenReturn(true);
        when(selectionKey1.readyOps()).thenReturn(SelectionKey.OP_ACCEPT);
        ExServerSocketChannel serverChannel1 = spy(ExServerSocketChannel.class);
        when(selectionKey1.channel()).thenReturn(serverChannel1);
        SocketChannel channel1 = spy(ExSocketChannel.class);
        when(serverChannel1.accept()).thenReturn(channel1);
        when(channel1.socket()).thenThrow(new IllegalStateException("server maintain"));

        Selector readSelector = spy(ExSelector.class);

        EzyNioSocketAcceptor acceptor = new EzyNioSocketAcceptor();
        acceptor.setHandlerGroupManager(handlerGroupManager);
        acceptor.setOwnSelector(ownSelector);
        acceptor.setReadSelector(readSelector);
        acceptor.handleEvent();
        List<SocketChannel> acceptableConnections = FieldUtil.getFieldValue(acceptor, "acceptableConnections");
        assert acceptableConnections.size() == 1;
        acceptor.handleAcceptableConnections();
        assert acceptableConnections.size() == 0;
        assert !channel1.isOpen();
    }

    @Test
    public void acceptConnectionMaxSessionsCloseChannelTest() throws Exception {
        // given
        EzyHandlerGroupManager handlerGroupManager = mock(EzyHandlerGroupManager.class);
        when(handlerGroupManager.newHandlerGroup(any(EzyChannel.class), any(EzyConnectionType.class)))
            .thenThrow(new EzyMaxSessionException(1, 1));

        Selector ownSelector = spy(ExSelector.class);
        SelectionKey selectionKey1 = spy(ExSelectionKey.class);
        when(ownSelector.selectedKeys()).thenReturn(Sets.newHashSet(selectionKey1));
        when(selectionKey1.isValid()).thenReturn(true);
        when(selectionKey1.readyOps()).thenReturn(SelectionKey.OP_ACCEPT);
        ExServerSocketChannel serverChannel1 = spy(ExServerSocketChannel.class);
        when(selectionKey1.channel()).thenReturn(serverChannel1);
        SocketChannel channel1 = spy(ExSocketChannel.class);
        when(serverChannel1.accept()).thenReturn(channel1);
        when(channel1.socket()).thenReturn(new Socket());

        Selector readSelector = spy(ExSelector.class);
        SelectionKey readSelectionKey = spy(ExSelectionKey.class);
        channel1.configureBlocking(false);
        when(channel1.register(readSelector, SelectionKey.OP_READ)).thenReturn(readSelectionKey);

        EzyNioSocketAcceptor acceptor = new EzyNioSocketAcceptor();
        acceptor.setHandlerGroupManager(handlerGroupManager);
        acceptor.setOwnSelector(ownSelector);
        acceptor.setReadSelector(readSelector);
        acceptor.handleEvent();

        // when
        acceptor.handleAcceptableConnections();

        // then
        assert !channel1.isOpen();
        verify(handlerGroupManager, times(1)).newHandlerGroup(any(EzyChannel.class), any(EzyConnectionType.class));
    }


    private EzyHandlerGroupManager newHandlerGroupManager() {
        EzyNioSessionManager sessionManager = (EzyNioSessionManager) EzyNioSessionManagerImpl.builder()
            .maxRequestPerSecond(new EzySimpleSessionManagementSetting.EzySimpleMaxRequestPerSecond())
            .tokenGenerator(new EzySimpleSessionTokenGenerator())
            .build();
        ExEzyByteToObjectDecoder decoder = new ExEzyByteToObjectDecoder();
        EzyCodecFactory codecFactory = mock(EzyCodecFactory.class);
        when(codecFactory.newDecoder(any())).thenReturn(decoder);
        ExecutorService statsThreadPool = EzyExecutors.newSingleThreadExecutor("stats");
        EzySocketStreamQueue streamQueue = new EzyBlockingSocketStreamQueue();
        EzySocketDisconnectionQueue disconnectionQueue = new EzyBlockingSocketDisconnectionQueue();
        EzySessionTicketsRequestQueues sessionTicketsRequestQueues = new EzySessionTicketsRequestQueues();

        EzySimpleSettings settings = new EzySimpleSettings();
        EzySimpleStreamingSetting streaming = settings.getStreaming();
        streaming.setEnable(true);

        EzySimpleServer server = new EzySimpleServer();
        server.setSettings(settings);
        server.setSessionManager(sessionManager);
        EzySimpleServerContext serverContext = new EzySimpleServerContext();
        serverContext.setServer(server);
        serverContext.init();

        EzySessionTicketsQueue socketSessionTicketsQueue = new EzyBlockingSessionTicketsQueue();
        EzySessionTicketsQueue webSocketSessionTicketsQueue = new EzyBlockingSessionTicketsQueue();
        EzyStatistics statistics = new EzySimpleStatistics();
        EzyHandlerGroupBuilderFactory handlerGroupBuilderFactory = EzyHandlerGroupBuilderFactoryImpl.builder()
            .statistics(statistics)
            .statsThreadPool(statsThreadPool)
            .streamQueue(streamQueue)
            .disconnectionQueue(disconnectionQueue)
            .codecFactory(codecFactory)
            .serverContext(serverContext)
            .socketSessionTicketsQueue(socketSessionTicketsQueue)
            .webSocketSessionTicketsQueue(webSocketSessionTicketsQueue)
            .sessionTicketsRequestQueues(sessionTicketsRequestQueues)
            .build();

        return EzyHandlerGroupManagerImpl.builder()
            .handlerGroupBuilderFactory(handlerGroupBuilderFactory)
            .build();
    }

    @Test
    public void acceptConnectionMaxIpConnectionsCloseChannelTest() throws Exception {
        // given
        EzyHandlerGroupManager handlerGroupManager = mock(EzyHandlerGroupManager.class);
        when(handlerGroupManager.newHandlerGroup(any(EzyChannel.class), any(EzyConnectionType.class)))
            .thenThrow(new EzyMaxIpConnectionsException("127.0.0.1"));

        Selector ownSelector = spy(ExSelector.class);
        SelectionKey selectionKey1 = spy(ExSelectionKey.class);
        when(ownSelector.selectedKeys()).thenReturn(Sets.newHashSet(selectionKey1));
        when(selectionKey1.isValid()).thenReturn(true);
        when(selectionKey1.readyOps()).thenReturn(SelectionKey.OP_ACCEPT);
        ExServerSocketChannel serverChannel1 = spy(ExServerSocketChannel.class);
        when(selectionKey1.channel()).thenReturn(serverChannel1);
        SocketChannel channel1 = spy(ExSocketChannel.class);
        when(serverChannel1.accept()).thenReturn(channel1);
        when(channel1.socket()).thenReturn(new Socket());

        Selector readSelector = spy(ExSelector.class);
        SelectionKey readSelectionKey = spy(ExSelectionKey.class);
        channel1.configureBlocking(false);
        when(channel1.register(readSelector, SelectionKey.OP_READ)).thenReturn(readSelectionKey);

        EzyNioSocketAcceptor acceptor = new EzyNioSocketAcceptor();
        acceptor.setHandlerGroupManager(handlerGroupManager);
        acceptor.setOwnSelector(ownSelector);
        acceptor.setReadSelector(readSelector);
        acceptor.handleEvent();

        // when
        acceptor.handleAcceptableConnections();

        // then
        assert !channel1.isOpen();
        verify(handlerGroupManager, times(1)).newHandlerGroup(any(EzyChannel.class), any(EzyConnectionType.class));
    }

    @Test
    public void acceptConnectionTest() throws Exception {
        // given
        EzyHandlerGroupManager handlerGroupManager = mock(EzyHandlerGroupManager.class);
        EzyNioHandlerGroup handlerGroup = mock(EzyNioHandlerGroup.class);

        Selector readSelector = Selector.open();
        EzyNioSocketAcceptor sut = new EzyNioSocketAcceptor();
        sut.setReadSelector(readSelector);
        SocketChannel clientChannel = SocketChannel.open();

        when(handlerGroupManager.newHandlerGroup(any(EzyChannel.class), any(EzyConnectionType.class))).thenReturn(handlerGroup);
        sut.setHandlerGroupManager(handlerGroupManager);

        EzyNioSession session = mock(EzyNioSession.class);
        when(handlerGroup.getSession()).thenReturn(session);

        // when
        MethodInvoker.create()
            .object(sut)
            .method("acceptConnection")
            .param(SocketChannel.class, clientChannel)
            .call();

        // then
        verify(handlerGroupManager, times(1)).newHandlerGroup(any(EzyChannel.class), any(EzyConnectionType.class));
        verifyNoMoreInteractions(handlerGroupManager);

        verify(handlerGroup, times(1)).getSession();
        verifyNoMoreInteractions(handlerGroup);

        verify(session, times(1)).setProperty(
            any(String.class),
            any(SelectionKey.class)
        );
        verifyNoMoreInteractions(session);
    }

    @Test
    public void acceptConnectionSslTest() throws Exception {
        // given
        EzyHandlerGroupManager handlerGroupManager = mock(EzyHandlerGroupManager.class);
        EzyNioHandlerGroup handlerGroup = mock(EzyNioHandlerGroup.class);

        Selector readSelector = Selector.open();
        EzyNioSocketAcceptor sut = new EzyNioSocketAcceptor();
        sut.setReadSelector(readSelector);
        SocketChannel clientChannel = SocketChannel.open();

        when(handlerGroupManager.newHandlerGroup(any(EzyChannel.class), any(EzyConnectionType.class))).thenReturn(handlerGroup);
        sut.setHandlerGroupManager(handlerGroupManager);

        EzyNioSession session = mock(EzyNioSession.class);
        when(handlerGroup.getSession()).thenReturn(session);

        // when
        MethodInvoker.create()
            .object(sut)
            .method("acceptConnection")
            .param(SocketChannel.class, clientChannel)
            .call();

        // then
        verify(handlerGroupManager, times(1)).newHandlerGroup(any(EzyChannel.class), any(EzyConnectionType.class));
        verifyNoMoreInteractions(handlerGroupManager);

        verify(handlerGroup, times(1)).getSession();
        verifyNoMoreInteractions(handlerGroup);

        verify(session, times(1)).setProperty(
            any(String.class),
            any(SelectionKey.class)
        );
        verifyNoMoreInteractions(session);
    }

    @Test
    public void acceptConnectionSslExceptionTest() throws Exception {
        // given
        EzyHandlerGroupManager handlerGroupManager = mock(EzyHandlerGroupManager.class);
        EzyNioHandlerGroup handlerGroup = mock(EzyNioHandlerGroup.class);

        Selector readSelector = Selector.open();
        EzyNioSocketAcceptor sut = new EzyNioSocketAcceptor();
        sut.setReadSelector(readSelector);
        SocketChannel clientChannel = SocketChannel.open();

        when(handlerGroupManager.newHandlerGroup(any(EzyChannel.class), any(EzyConnectionType.class))).thenReturn(handlerGroup);
        sut.setHandlerGroupManager(handlerGroupManager);

        EzyNioSession session = mock(EzyNioSession.class);
        when(handlerGroup.getSession()).thenReturn(session);

        // when
        MethodInvoker.create()
            .object(sut)
            .method("acceptConnection")
            .param(SocketChannel.class, clientChannel)
            .call();

        // then
        verify(handlerGroupManager, times(1))
            .newHandlerGroup(any(EzyChannel.class), any(EzyConnectionType.class));
        verifyNoMoreInteractions(handlerGroupManager);

        verify(handlerGroup, times(1)).getSession();
        verifyNoMoreInteractions(handlerGroup);

        verify(session, times(1))
            .setProperty(any(String.class), any(SelectionKey.class));
        verifyNoMoreInteractions(session);
    }

    public static abstract class ExServerSocketChannel extends ServerSocketChannel {
        public ExServerSocketChannel() {
            super(SelectorProvider.provider());
        }
    }


    public static abstract class ExSocketChannel extends SocketChannel {

        public ExSocketChannel() {
            super(SelectorProvider.provider());
        }

    }

    public static abstract class ExSelector extends AbstractSelector {
        public ExSelector() {
            super(SelectorProvider.provider());
        }
    }

    public static abstract class ExSelectionKey extends SelectionKey {
        public ExSelectionKey() {}
    }

    public static class ExEzyByteToObjectDecoder implements EzyByteToObjectDecoder {

        @Override
        public void reset() {}

        @Override
        public Object decode(EzyMessage message) {
            return EzyEntityFactory.newArrayBuilder()
                .append(EzyCommand.PING.getId())
                .build();
        }

        @Override
        public void decode(ByteBuffer bytes, Queue<EzyMessage> queue) {
            EzyMessageHeader header = new EzySimpleMessageHeader(false, false, false, false, false, false);
            byte[] content = new byte[bytes.remaining()];
            bytes.get(content);
            EzyMessage message = new EzySimpleMessage(header, content, content.length);
            queue.add(message);
        }

    }
}
