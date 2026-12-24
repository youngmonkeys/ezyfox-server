package com.tvd12.ezyfoxserver.nio.socket;

import com.tvd12.ezyfoxserver.constant.EzyDisconnectReason;
import com.tvd12.ezyfoxserver.nio.handler.EzyNioHandlerGroup;
import com.tvd12.ezyfoxserver.socket.EzyChannel;

import java.nio.ByteBuffer;
import java.nio.channels.SocketChannel;

public class EzySecureSocketDataReceiver extends EzySocketDataReceiver {

    private static final byte[] EMPTY_BYTES =
        new byte[0];
    private static final ByteBuffer EMPTY_BUFFER =
        ByteBuffer.allocate(0);

    public EzySecureSocketDataReceiver(Builder builder) {
        super(builder);
    }

    @Override
    protected void tcpReadBytes(
        SocketChannel channel,
        ByteBuffer buffer
    ) throws Throwable {
        EzyNioHandlerGroup handlerGroup =
            handlerGroupManager.getHandlerGroup(channel);
        if (handlerGroup != null) {
            EzyNioSecureSocketChannel secureChannel =
                (EzyNioSecureSocketChannel) handlerGroup.getChannel();
            if (!secureChannel.isHandshakeComplete()) {
                byte[] pendingBytes;
                try {
                    secureChannel.handshake();
                    pendingBytes = readPendingBytes(secureChannel);
                } catch (Throwable e) {
                    throttledLogger.infoWithoutStackTrace("handshake failed on channel: {}", channel, e);
                    handlerGroup.enqueueDisconnection(
                        EzyDisconnectReason.SSH_HANDSHAKE_FAILED
                    );
                    return;
                }
                if (pendingBytes.length > 0) {
                    handlerGroup.fireBytesReceived(pendingBytes);
                }
                return;
            }
            super.tcpReadBytes(channel, buffer);
        }
    }

    private byte[] readPendingBytes(
        EzyNioSecureSocketChannel secureChannel
    ) throws Exception {
        return secureChannel.isHandshakeComplete()
            ? secureChannel.read(EMPTY_BUFFER)
            : EMPTY_BYTES;
    }

    @Override
    protected byte[] readTcpBytesFromBuffer(
        EzyChannel channel,
        ByteBuffer buffer
    ) throws Exception {
        EzyNioSecureSocketChannel secureChannel =
            (EzyNioSecureSocketChannel) channel;
        return secureChannel.read(buffer);
    }

    public static Builder builder() {
        return new Builder();
    }

    public static class Builder extends EzySocketDataReceiver.Builder {

        @Override
        public EzySocketDataReceiver build() {
            return new EzySecureSocketDataReceiver(this);
        }
    }
}
