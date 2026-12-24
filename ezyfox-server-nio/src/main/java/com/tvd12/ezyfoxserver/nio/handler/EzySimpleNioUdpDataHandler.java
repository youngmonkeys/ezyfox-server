package com.tvd12.ezyfoxserver.nio.handler;

import com.tvd12.ezyfox.codec.EzyMessage;
import com.tvd12.ezyfox.codec.EzyMessageHeader;
import com.tvd12.ezyfox.codec.EzyMessageReaders;
import com.tvd12.ezyfox.concurrent.EzyExecutors;
import com.tvd12.ezyfox.entity.EzyArray;
import com.tvd12.ezyfox.factory.EzyEntityFactory;
import com.tvd12.ezyfox.io.EzyBytes;
import com.tvd12.ezyfox.io.EzyInts;
import com.tvd12.ezyfox.io.EzyLongs;
import com.tvd12.ezyfox.util.EzyDestroyable;
import com.tvd12.ezyfox.util.EzyLoggable;
import com.tvd12.ezyfoxserver.api.EzyResponseApi;
import com.tvd12.ezyfoxserver.constant.EzyCommand;
import com.tvd12.ezyfoxserver.constant.EzyTransportType;
import com.tvd12.ezyfoxserver.entity.EzySession;
import com.tvd12.ezyfoxserver.nio.socket.EzySocketDataReceiver;
import com.tvd12.ezyfoxserver.nio.wrapper.EzyHandlerGroupManager;
import com.tvd12.ezyfoxserver.nio.wrapper.EzyHandlerGroupManagerAware;
import com.tvd12.ezyfoxserver.setting.EzySimpleQueueCapacitySetting;
import com.tvd12.ezyfoxserver.socket.*;
import com.tvd12.ezyfoxserver.wrapper.EzySessionManager;
import com.tvd12.ezyfoxserver.wrapper.EzySessionManagerAware;
import com.tvd12.ezyfoxserver.util.EzyThrottledLogger;
import lombok.Setter;

import java.net.InetSocketAddress;
import java.net.SocketAddress;
import java.nio.channels.DatagramChannel;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;

@SuppressWarnings("rawtypes")
public class EzySimpleNioUdpDataHandler
    extends EzyLoggable
    implements
    EzyNioUdpDataHandler,
    EzySessionManagerAware,
    EzyHandlerGroupManagerAware,
    EzyDatagramChannelPoolAware,
    EzyDestroyable {

    protected final ExecutorService executorService;
    @Setter
    protected EzyResponseApi responseApi;
    @Setter
    protected EzySessionManager sessionManager;
    @Setter
    protected EzyHandlerGroupManager handlerGroupManager;
    @Setter
    protected EzyDatagramChannelPool datagramChannelPool;
    @Setter
    protected EzySocketDataReceiver socketDataReceiver;
    protected final EzyThrottledLogger throttledLogger =
        new EzyThrottledLogger(logger);

    public static final int DEFAULT_QUEUE_CAPACITY =
        EzySimpleQueueCapacitySetting.DEFAULT_UDP_DATA_HANDLER;

    public EzySimpleNioUdpDataHandler(int threadPoolSize) {
        this(threadPoolSize, DEFAULT_QUEUE_CAPACITY);
    }

    public EzySimpleNioUdpDataHandler(int threadPoolSize, int queueCapacity) {
        this.executorService = new ThreadPoolExecutor(
            threadPoolSize,
            threadPoolSize,
            0L,
            TimeUnit.MILLISECONDS,
            new LinkedBlockingQueue<>(queueCapacity),
            EzyExecutors.newThreadFactory("udp-data-handler"),
            new ThreadPoolExecutor.DiscardPolicy()
        );
    }

    @Override
    public void fireUdpPacketReceived(EzyUdpReceivedPacket packet) {
        this.executorService.execute(() ->
            handleReceivedUdpPacket(packet)
        );
    }

    protected void handleReceivedUdpPacket(EzyUdpReceivedPacket packet) {
        try {
            EzyMessage message = EzyMessageReaders.bytesToMessage(packet.getBytes());
            if (message == null) {
                return;
            }
            InetSocketAddress udpAddress = packet.getAddress();
            Object socketChannel = handlerGroupManager.getSocketChannel(udpAddress);
            if (socketChannel != null) {
                socketDataReceiver.udpReceive(socketChannel, message);
            } else {
                EzyMessageHeader header = message.getHeader();
                if (header.isUdpHandshake()) {
                    handleUdpHandshake(packet.getChannel(), udpAddress, message);
                }
            }
        } catch (Throwable e) {
            throttledLogger.info(
                "handle received udp package: {} error: {}({})",
                packet,
                e.getClass().getName(),
                e.getMessage()
            );
        }
    }

    protected void handleUdpHandshake(
        DatagramChannel channel,
        InetSocketAddress address,
        EzyMessage message
    ) throws Exception {
        byte[] content = message.getContent();
        if (content.length < 11) {
            return;
        }
        byte[] sessionIdBytes = EzyBytes.copy(content, 0, 8);
        long sessionId = EzyLongs.bin2long(sessionIdBytes);
        byte[] tokenSizeBytes = EzyBytes.copy(content, 8, 2);
        int tokenSize = EzyInts.bin2int(tokenSizeBytes);
        if (tokenSize > 512 || content.length < 10 + tokenSize) {
            return;
        }
        byte[] tokenBytes = EzyBytes.copy(content, 10, tokenSize);
        EzySession session = sessionManager.getSession(sessionId);
        if (session == null) {
            return;
        }
        String sessionToken = session.getToken();
        if (sessionToken == null
            || !MessageDigest.isEqual(
                sessionToken.getBytes(StandardCharsets.UTF_8),
                tokenBytes
            )
        ) {
            throttledLogger.info(
                "udp handshake from: {} has invalid token for session: {}",
                address,
                sessionId
            );
            return;
        }
        SocketAddress oldUdpAddress = session.getUdpClientAddress();
        handlerGroupManager.unmapHandlerGroup(oldUdpAddress);
        handlerGroupManager.mapSocketChannel(address, session);
        ((EzyDatagramChannelAware) session).setDatagramChannel(channel);
        ((EzyUdpClientAddressAware) session).setUdpClientAddress(address);
        ((EzyDatagramChannelPoolAware) session).setDatagramChannelPool(datagramChannelPool);
        response(session, 200);
    }

    protected void response(EzySession recipient, int responseCode) throws Exception {
        EzyArray responseData = EzyEntityFactory.newArray();
        responseData.add(responseCode);
        EzyArray responseCommand = EzyEntityFactory.newArray();
        responseCommand.add(EzyCommand.UDP_HANDSHAKE.getId());
        responseCommand.add(responseData);
        EzySimplePackage response = new EzySimplePackage();
        response.addRecipient(recipient);
        response.setTransportType(EzyTransportType.UDP);
        response.setData(responseCommand);
        responseApi.response(response);
        logger.debug("response udp handshake to: {}, code: {}", recipient, responseCode);
    }

    @Override
    public void destroy() {
        this.executorService.shutdownNow();
    }
}
