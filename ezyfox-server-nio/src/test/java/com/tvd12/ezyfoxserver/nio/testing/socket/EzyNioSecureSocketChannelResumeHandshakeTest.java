package com.tvd12.ezyfoxserver.nio.testing.socket;

import com.tvd12.ezyfoxserver.nio.socket.EzyNioSecureSocketChannel;
import com.tvd12.ezyfoxserver.ssl.EzySslContextProxy;
import com.tvd12.test.assertion.Asserts;
import com.tvd12.test.reflect.FieldUtil;
import org.testng.annotations.AfterMethod;
import org.testng.annotations.BeforeMethod;
import org.testng.annotations.Test;

import javax.net.ssl.SSLContext;
import javax.net.ssl.SSLEngine;
import javax.net.ssl.SSLEngineResult;
import javax.net.ssl.SSLException;
import javax.net.ssl.SSLSession;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.ByteBuffer;
import java.nio.channels.ServerSocketChannel;
import java.nio.channels.SocketChannel;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;

import static com.tvd12.ezyfox.util.EzyProcessor.processWithLogException;
import static org.mockito.Matchers.any;
import static org.mockito.Mockito.*;

public class EzyNioSecureSocketChannelResumeHandshakeTest {

    private ServerSocketChannel serverChannel;
    private SocketChannel clientChannel;
    private SocketChannel acceptedChannel;

    @BeforeMethod
    public void setup() throws IOException {
        serverChannel = ServerSocketChannel.open();
        serverChannel.bind(new InetSocketAddress("127.0.0.1", 0));
        clientChannel = SocketChannel.open(
            new InetSocketAddress("127.0.0.1", serverChannel.socket().getLocalPort())
        );
        acceptedChannel = serverChannel.accept();
        acceptedChannel.configureBlocking(false);
    }

    @AfterMethod
    public void tearDown() {
        processWithLogException(acceptedChannel::close);
        processWithLogException(clientChannel::close);
        processWithLogException(serverChannel::close);
    }

    @Test
    public void handshakeReturnsWhenNoDataThenResumesTest() throws Exception {
        // given
        SSLEngine sslEngine = mockSslEngine();
        AtomicBoolean finished = new AtomicBoolean();
        when(sslEngine.getHandshakeStatus()).thenAnswer(it ->
            finished.get()
                ? SSLEngineResult.HandshakeStatus.FINISHED
                : SSLEngineResult.HandshakeStatus.NEED_UNWRAP
        );
        AtomicInteger unwrapCallCount = new AtomicInteger();
        when(sslEngine.unwrap(any(ByteBuffer.class), any(ByteBuffer.class))).thenAnswer(it -> {
            ByteBuffer src = it.getArgumentAt(0, ByteBuffer.class);
            unwrapCallCount.incrementAndGet();
            if (!src.hasRemaining()) {
                return new SSLEngineResult(
                    SSLEngineResult.Status.BUFFER_UNDERFLOW,
                    SSLEngineResult.HandshakeStatus.NEED_UNWRAP,
                    0,
                    0
                );
            }
            int consumed = src.remaining();
            src.position(src.limit());
            finished.set(true);
            return new SSLEngineResult(
                SSLEngineResult.Status.OK,
                SSLEngineResult.HandshakeStatus.FINISHED,
                consumed,
                0
            );
        });
        EzyNioSecureSocketChannel sut = newSecureChannel(sslEngine, 5000);

        // when
        long startTime = System.currentTimeMillis();
        sut.handshake();
        long elapsedTime = System.currentTimeMillis() - startTime;

        // then
        Asserts.assertFalse(sut.isHandshakeComplete());
        Asserts.assertTrue(elapsedTime < 1000);
        Asserts.assertEquals(unwrapCallCount.get(), 1);

        // when
        clientChannel.write(ByteBuffer.wrap(new byte[] {1, 2, 3}));
        Thread.sleep(100);
        sut.handshake();

        // then
        Asserts.assertTrue(sut.isHandshakeComplete());
        Asserts.assertEquals(unwrapCallCount.get(), 2);
        Asserts.assertNull(FieldUtil.getFieldValue(sut, "peerNetData"));
        Asserts.assertNull(FieldUtil.getFieldValue(sut, "peerAppData"));
        verify(sslEngine, times(1)).beginHandshake();
    }

    @Test
    public void isHandshakeTimeoutTest() throws Exception {
        // given
        EzyNioSecureSocketChannel sut = newSecureChannel(mockSslEngine(), 100);

        // when
        boolean beforeTimeout = sut.isHandshakeTimeout();
        Thread.sleep(150);
        boolean afterTimeout = sut.isHandshakeTimeout();
        ((AtomicBoolean) FieldUtil.getFieldValue(sut, "handshakeComplete")).set(true);
        boolean afterComplete = sut.isHandshakeTimeout();

        // then
        Asserts.assertFalse(beforeTimeout);
        Asserts.assertTrue(afterTimeout);
        Asserts.assertFalse(afterComplete);
    }

    @Test
    public void handshakeResumeAfterTimeoutTest() throws Exception {
        // given
        SSLEngine sslEngine = mockSslEngine();
        when(sslEngine.unwrap(any(ByteBuffer.class), any(ByteBuffer.class))).thenReturn(
            new SSLEngineResult(
                SSLEngineResult.Status.BUFFER_UNDERFLOW,
                SSLEngineResult.HandshakeStatus.NEED_UNWRAP,
                0,
                0
            )
        );
        EzyNioSecureSocketChannel sut = newSecureChannel(sslEngine, 200);
        sut.handshake();
        Thread.sleep(300);

        // when
        Throwable e = Asserts.assertThrows(sut::handshake);

        // then
        Asserts.assertEqualsType(e, SSLException.class);
        Asserts.assertEquals(e.getMessage(), "Timeout");
        Asserts.assertFalse(sut.isHandshakeComplete());
    }

    @Test
    public void writeOrTimeoutTimeoutTest() throws Exception {
        // given
        SocketChannel channel = mock(SocketChannel.class);
        EzyNioSecureSocketChannel sut = newSecureChannel(mockSslEngine(), 5000);
        ByteBuffer buffer = ByteBuffer.allocate(8);
        buffer.put(new byte[] {1, 2, 3});

        // when
        Throwable e = Asserts.assertThrows(() ->
            sut.writeOrTimeout(channel, buffer, System.currentTimeMillis() - 1)
        );

        // then
        Asserts.assertEqualsType(e, SSLException.class);
        Asserts.assertEquals(e.getMessage(), "Timeout");
        verify(channel, never()).write(any(ByteBuffer.class));
    }

    @Test
    public void writeOrTimeoutPeerNotReadingTest() throws Exception {
        // given
        SocketChannel channel = mock(SocketChannel.class);
        when(channel.write(any(ByteBuffer.class))).thenReturn(0);
        EzyNioSecureSocketChannel sut = newSecureChannel(mockSslEngine(), 5000);
        ByteBuffer buffer = ByteBuffer.allocate(8);
        buffer.put(new byte[] {1, 2, 3});

        // when
        Throwable e = Asserts.assertThrows(() ->
            sut.writeOrTimeout(channel, buffer, System.currentTimeMillis() + 5000)
        );

        // then
        Asserts.assertEqualsType(e, SSLException.class);
        verify(channel, times(1)).write(any(ByteBuffer.class));
    }

    @Test
    public void handshakeAbortedWhenPeerSendsSshBannerTest() throws Exception {
        // given
        EzyNioSecureSocketChannel sut = newRealSecureChannel(5000);
        clientChannel.write(
            ByteBuffer.wrap(
                "SSH-2.0-OpenSSH_9.6p1 Ubuntu-3ubuntu13\r\n".getBytes(StandardCharsets.US_ASCII)
            )
        );
        Thread.sleep(100);

        // when
        long startTime = System.currentTimeMillis();
        Throwable e = Asserts.assertThrows(sut::handshake);
        long elapsedTime = System.currentTimeMillis() - startTime;

        // then
        Asserts.assertEqualsType(e, SSLException.class);
        Asserts.assertEquals(e.getMessage(), "SSL handshake aborted");
        Asserts.assertFalse(sut.isHandshakeComplete());
        Asserts.assertTrue(elapsedTime < 1000);
    }

    @Test
    public void handshakeAbortedWhenPeerSendsPlainBytesTest() throws Exception {
        // given
        EzyNioSecureSocketChannel sut = newRealSecureChannel(5000);
        clientChannel.write(ByteBuffer.wrap(new byte[] {0x00, 0x00, 0x09, 0x41, 0x0b, 0x01, 0x02, 0x03, 0x04, 0x05, 0x06}));
        Thread.sleep(100);

        // when
        Throwable e = Asserts.assertThrows(sut::handshake);

        // then
        Asserts.assertEqualsType(e, SSLException.class);
        Asserts.assertEquals(e.getMessage(), "SSL handshake aborted");
        Asserts.assertFalse(sut.isHandshakeComplete());
    }

    @Test
    public void handshakeAbortedWhenPeerClosesBeforeHandshakeTest() throws Exception {
        // given
        EzyNioSecureSocketChannel sut = newRealSecureChannel(5000);
        clientChannel.close();
        Thread.sleep(100);

        // when
        Throwable e = Asserts.assertThrows(sut::handshake);

        // then
        Asserts.assertEqualsType(e, SSLException.class);
        Asserts.assertFalse(sut.isHandshakeComplete());
    }

    @Test
    public void handshakeNotAbortedWhenPeerSendsPartialClientHelloTest() throws Exception {
        // given
        EzyNioSecureSocketChannel sut = newRealSecureChannel(5000);
        clientChannel.write(ByteBuffer.wrap(new byte[] {0x16, 0x03, 0x01, 0x02, 0x00, 0x01}));
        Thread.sleep(100);

        // when
        sut.handshake();

        // then
        Asserts.assertFalse(sut.isHandshakeComplete());
        Asserts.assertFalse(sut.isHandshakeTimeout());
    }

    private SSLEngine mockSslEngine() {
        SSLEngine sslEngine = mock(SSLEngine.class);
        SSLSession sslSession = mock(SSLSession.class);
        when(sslEngine.getSession()).thenReturn(sslSession);
        when(sslSession.getPacketBufferSize()).thenReturn(128);
        when(sslSession.getApplicationBufferSize()).thenReturn(128);
        when(sslEngine.getHandshakeStatus()).thenReturn(SSLEngineResult.HandshakeStatus.NEED_UNWRAP);
        return sslEngine;
    }

    private EzyNioSecureSocketChannel newRealSecureChannel(int handshakeTimeout) throws Exception {
        SSLContext sslContext = SSLContext.getInstance("TLS");
        sslContext.init(null, null, null);
        return new EzyNioSecureSocketChannel(
            acceptedChannel,
            new EzySslContextProxy(() -> sslContext),
            handshakeTimeout,
            128
        );
    }

    private EzyNioSecureSocketChannel newSecureChannel(SSLEngine sslEngine, int handshakeTimeout) {
        SSLContext sslContext = mock(SSLContext.class);
        EzySSLContextSpiForTest sslContextSpi = mock(EzySSLContextSpiForTest.class);
        FieldUtil.setFieldValue(sslContext, "contextSpi", sslContextSpi);
        when(sslContextSpi.engineCreateSSLEngine()).thenReturn(sslEngine);
        return new EzyNioSecureSocketChannel(
            acceptedChannel,
            new EzySslContextProxy(() -> sslContext),
            handshakeTimeout,
            128
        );
    }
}
