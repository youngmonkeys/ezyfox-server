package com.tvd12.ezyfoxserver.nio.socket;

import com.tvd12.ezyfox.builder.EzyBuilder;
import com.tvd12.ezyfox.codec.EzyMessage;
import com.tvd12.ezyfox.concurrent.EzyExecutors;
import com.tvd12.ezyfox.util.EzyDestroyable;
import com.tvd12.ezyfox.util.EzyLoggable;
import com.tvd12.ezyfoxserver.constant.EzyCoreConstants;
import com.tvd12.ezyfoxserver.exception.EzyConnectionCloseException;
import com.tvd12.ezyfoxserver.nio.handler.EzyHandlerGroup;
import com.tvd12.ezyfoxserver.nio.handler.EzyNioHandlerGroup;
import com.tvd12.ezyfoxserver.nio.websocket.EzyWsHandlerGroup;
import com.tvd12.ezyfoxserver.nio.wrapper.EzyHandlerGroupManager;
import com.tvd12.ezyfoxserver.setting.EzySimpleQueueCapacitySetting;
import com.tvd12.ezyfoxserver.socket.EzyChannel;
import com.tvd12.ezyfoxserver.util.EzyThrottledLogger;
import org.eclipse.jetty.websocket.api.Session;

import java.nio.ByteBuffer;
import java.nio.channels.SocketChannel;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;

public class EzySocketDataReceiver
    extends EzyLoggable
    implements EzyDestroyable {

    protected final int threadPoolSize;
    protected final int queueCapacity;
    protected final ByteBuffer[] tcpByteBuffers;
    protected final ExecutorService[] executorServices;
    protected final EzyHandlerGroupManager handlerGroupManager;
    protected final Set<SocketChannel> pendingTcpChannels =
        ConcurrentHashMap.newKeySet();
    protected final EzyThrottledLogger throttledLogger =
        new EzyThrottledLogger(logger);

    public static final int DEFAULT_QUEUE_CAPACITY =
        EzySimpleQueueCapacitySetting.DEFAULT_SOCKET_DATA_RECEIVER;

    public EzySocketDataReceiver(Builder builder) {
        this.threadPoolSize = builder.threadPoolSize;
        this.queueCapacity = builder.queueCapacity;
        this.handlerGroupManager = builder.handlerGroupManager;
        this.tcpByteBuffers = newTcpByteBuffers(threadPoolSize);
        this.executorServices = newExecutorServices(threadPoolSize);
    }

    public static Builder builder() {
        return new Builder();
    }

    protected ByteBuffer[] newTcpByteBuffers(int size) {
        ByteBuffer[] answer = new ByteBuffer[size];
        for (int i = 0; i < size; ++i) {
            answer[i] = ByteBuffer.allocateDirect(getMaxBufferSize());
        }
        return answer;
    }

    private ExecutorService[] newExecutorServices(int threadPoolSize) {
        ExecutorService[] answer = new ExecutorService[threadPoolSize];
        for (int i = 0; i < threadPoolSize; ++i) {
            answer[i] = new ThreadPoolExecutor(
                1,
                1,
                0L,
                TimeUnit.MILLISECONDS,
                new LinkedBlockingQueue<>(queueCapacity),
                EzyExecutors.newThreadFactory("socket-data-receiver")
            );
        }
        return answer;
    }

    public void tcpReceive(SocketChannel channel) {
        int index = Math.abs(channel.hashCode() % threadPoolSize);
        ByteBuffer buffer = tcpByteBuffers[index];
        ExecutorService executorService = executorServices[index];
        if (!pendingTcpChannels.add(channel)) {
            return;
        }
        try {
            executorService.execute(() -> doTcpReceive(channel, buffer));
        } catch (RejectedExecutionException e) {
            pendingTcpChannels.remove(channel);
            throttledLogger.info("tcp receiving queue is full, retry later (channel: {})", channel);
        }
    }

    private void doTcpReceive(SocketChannel channel, ByteBuffer buffer) {
        try {
            tcpReadBytes(channel, buffer);
        } catch (Throwable e) {
            throttledLogger.infoWithoutStackTrace(
                "I/O error at tcp-data-reader (channel: {})",
                channel,
                e
            );
        } finally {
            pendingTcpChannels.remove(channel);
        }
    }

    protected void tcpReadBytes(
        SocketChannel channel,
        ByteBuffer buffer
    ) throws Throwable {
        int readBytes = -1;
        Throwable exception = null;
        try {
            buffer.clear();
            readBytes = channel.read(buffer);
            if (readBytes > 0) {
                processTcpReadBytes(channel, buffer);
            }
        } catch (EzyConnectionCloseException e) {
            readBytes = -1;
            exception = e;
        } catch (Throwable e) {
            exception = e;
        }
        if (readBytes == -1) {
            tcpCloseConnection(channel);
        }
        if (exception != null) {
            throw exception;
        }
    }

    private void processTcpReadBytes(
        SocketChannel channel,
        ByteBuffer buffer
    ) throws Exception {
        EzyNioHandlerGroup handlerGroup =
            handlerGroupManager.getHandlerGroup(channel);
        if (handlerGroup == null) {
            return;
        }
        buffer.flip();
        byte[] binary = readTcpBytesFromBuffer(
            handlerGroup.getChannel(),
            buffer
        );
        handlerGroup.fireBytesReceived(binary);
    }

    protected byte[] readTcpBytesFromBuffer(
        EzyChannel channel,
        ByteBuffer buffer
    ) throws Exception {
        byte[] binary = new byte[buffer.limit()];
        buffer.get(binary);
        return binary;
    }

    private void tcpCloseConnection(SocketChannel channel) {
        EzyHandlerGroup handlerGroup =
            handlerGroupManager.getHandlerGroup(channel);
        if (handlerGroup != null) {
            handlerGroup.enqueueDisconnection();
        }
    }

    public void udpReceive(Object channel, EzyMessage message) {
        ExecutorService executorService =
            selectedExecutorService(channel);
        execute(executorService, () -> doUdpReceive(channel, message));
    }

    private void doUdpReceive(Object channel, EzyMessage message) {
        try {
            EzyNioHandlerGroup handlerGroup =
                handlerGroupManager.getHandlerGroup(channel);
            if (handlerGroup != null) {
                handlerGroup.fireMessageReceived(message);
            }
        } catch (Throwable e) {
            throttledLogger.infoWithoutStackTrace(
                "I/O error at udp-message-received (channel: {})",
                channel,
                e
            );
        }

    }

    public void wsReceive(Session session, String message) {
        ExecutorService executorService = selectedExecutorService(session);
        execute(executorService, () -> doWsReceive(session, message));
    }

    public void wsReceive(Session session, byte[] payload, int offset, int len) {
        ExecutorService executorService = selectedExecutorService(session);
        execute(executorService, () -> doWsReceive(session, payload, offset, len));
    }

    private void doWsReceive(Session session, String message) {
        try {
            EzyWsHandlerGroup handlerGroup = handlerGroupManager.getHandlerGroup(session);
            if (handlerGroup != null) {
                handlerGroup.fireBytesReceived(message);
            }
        } catch (Throwable e) {
            throttledLogger.infoWithoutStackTrace(
                "I/O error at ws-message-received (session: {})",
                session,
                e
            );
        }
    }

    private void doWsReceive(Session session, byte[] payload, int offset, int len) {
        try {
            EzyWsHandlerGroup handlerGroup = handlerGroupManager.getHandlerGroup(session);
            if (handlerGroup != null) {
                handlerGroup.fireBytesReceived(payload, offset, len);
            }
        } catch (Throwable e) {
            throttledLogger.infoWithoutStackTrace(
                "I/O error at ws-message-received (session: {})",
                session,
                e
            );
        }
    }

    public void wsCloseConnection(Session session) {
        EzyWsHandlerGroup handlerGroup =
            handlerGroupManager.getHandlerGroup(session);
        if (handlerGroup != null) {
            handlerGroup.enqueueDisconnection();
        }
    }

    @Override
    public void destroy() {
        for (ExecutorService executorService : executorServices) {
            executorService.shutdownNow();
        }
    }

    private void execute(ExecutorService executorService, Runnable task) {
        try {
            executorService.execute(task);
        } catch (RejectedExecutionException e) {
            throttledLogger.info("receiving queue is full, drop incoming data");
        }
    }

    private ExecutorService selectedExecutorService(Object channel) {
        int index = Math.abs(channel.hashCode() % threadPoolSize);
        return executorServices[index];
    }

    protected int getMaxBufferSize() {
        return EzyCoreConstants.MAX_READ_BUFFER_SIZE;
    }

    public static class Builder implements EzyBuilder<EzySocketDataReceiver> {
        protected int threadPoolSize;
        protected int queueCapacity = DEFAULT_QUEUE_CAPACITY;
        protected EzyHandlerGroupManager handlerGroupManager;

        public Builder threadPoolSize(int threadPoolSize) {
            this.threadPoolSize = threadPoolSize;
            return this;
        }

        public Builder queueCapacity(int queueCapacity) {
            this.queueCapacity = queueCapacity;
            return this;
        }

        public Builder handlerGroupManager(EzyHandlerGroupManager handlerGroupManager) {
            this.handlerGroupManager = handlerGroupManager;
            return this;
        }

        @Override
        public EzySocketDataReceiver build() {
            return new EzySocketDataReceiver(this);
        }
    }
}
