package com.tvd12.ezyfoxserver.testing.wrapper;

import com.tvd12.ezyfoxserver.setting.EzyIpConnectionLimitSettingBuilder;
import com.tvd12.ezyfoxserver.setting.EzySimpleIpConnectionLimitSetting;
import com.tvd12.ezyfoxserver.wrapper.EzyIpConnectionLimiter;
import com.tvd12.test.assertion.Asserts;
import org.testng.annotations.Test;

import java.net.InetSocketAddress;
import java.net.SocketAddress;

import static org.mockito.Mockito.mock;

public class EzyIpConnectionLimiterTest {

    private static final String IP = "10.0.0.1";

    @Test
    public void disabledTest() {
        // given
        EzyIpConnectionLimiter sut = new EzyIpConnectionLimiter(
            new EzyIpConnectionLimitSettingBuilder()
                .enable(false)
                .maxConnections(1)
                .build()
        );

        // when
        // then
        Asserts.assertTrue(sut.tryAcquire(IP));
        Asserts.assertTrue(sut.tryAcquire(IP));
        Asserts.assertFalse(sut.isLimited(IP));
        Asserts.assertEquals(sut.getTrackedIpCount(), 0);
    }

    @Test
    public void nullSettingTest() {
        // given
        EzyIpConnectionLimiter sut = new EzyIpConnectionLimiter(null);

        // when
        // then
        Asserts.assertFalse(sut.isLimited(IP));
        Asserts.assertTrue(sut.tryAcquire(IP));
    }

    @Test
    public void maxConnectionsTest() {
        // given
        EzyIpConnectionLimiter sut = new EzyIpConnectionLimiter(
            new EzyIpConnectionLimitSettingBuilder()
                .enable(true)
                .maxConnections(2)
                .maxNewConnectionsPerSecond(0)
                .build()
        );

        // when
        boolean first = sut.tryAcquire(IP);
        boolean second = sut.tryAcquire(IP);
        boolean third = sut.tryAcquire(IP);
        boolean otherIp = sut.tryAcquire("10.0.0.2");

        // then
        Asserts.assertTrue(first);
        Asserts.assertTrue(second);
        Asserts.assertFalse(third);
        Asserts.assertTrue(otherIp);
        Asserts.assertEquals(sut.getConnectionCount(IP), 2);

        sut.release(IP);
        Asserts.assertEquals(sut.getConnectionCount(IP), 1);
        Asserts.assertTrue(sut.tryAcquire(IP));
    }

    @Test
    public void maxNewConnectionsPerSecondTest() throws Exception {
        // given
        EzyIpConnectionLimiter sut = new EzyIpConnectionLimiter(
            new EzyIpConnectionLimitSettingBuilder()
                .enable(true)
                .maxConnections(0)
                .maxNewConnectionsPerSecond(2)
                .build()
        );

        // when
        boolean first = sut.tryAcquire(IP);
        sut.release(IP);
        boolean second = sut.tryAcquire(IP);
        sut.release(IP);
        boolean third = sut.tryAcquire(IP);

        // then
        Asserts.assertTrue(first);
        Asserts.assertTrue(second);
        Asserts.assertFalse(third);

        Thread.sleep(1100);
        Asserts.assertTrue(sut.tryAcquire(IP));
    }

    @Test
    public void ignoredIpTest() {
        // given
        EzyIpConnectionLimiter sut = new EzyIpConnectionLimiter(
            new EzyIpConnectionLimitSettingBuilder()
                .enable(true)
                .maxConnections(1)
                .ignoredIp(IP)
                .build()
        );

        // when
        // then
        Asserts.assertFalse(sut.isLimited(IP));
        Asserts.assertFalse(sut.isLimited(null));
        Asserts.assertTrue(sut.tryAcquire(IP));
        Asserts.assertTrue(sut.tryAcquire(IP));
        Asserts.assertTrue(sut.tryAcquire(null));
        Asserts.assertEquals(sut.getTrackedIpCount(), 0);
    }

    @Test
    public void releaseRemovesIdleIpTest() throws Exception {
        // given
        EzyIpConnectionLimiter sut = new EzyIpConnectionLimiter(
            new EzyIpConnectionLimitSettingBuilder()
                .enable(true)
                .build()
        );
        sut.tryAcquire(IP);
        Thread.sleep(1100);

        // when
        sut.release(IP);

        // then
        Asserts.assertEquals(sut.getTrackedIpCount(), 0);
        Asserts.assertEquals(sut.getConnectionCount(IP), 0);
    }

    @Test
    public void cleanUpIdleIpsTest() throws Exception {
        // given
        EzyIpConnectionLimiter sut = new EzyIpConnectionLimiter(
            new EzyIpConnectionLimitSettingBuilder()
                .enable(true)
                .maxConnections(1)
                .build()
        );
        sut.tryAcquire(IP);
        sut.tryAcquire(IP);
        sut.release(IP);
        Asserts.assertEquals(sut.getTrackedIpCount(), 1);
        Thread.sleep(1100);

        // when
        sut.tryAcquire("10.0.0.2");

        // then
        Asserts.assertEquals(sut.getTrackedIpCount(), 1);
        Asserts.assertEquals(sut.getConnectionCount("10.0.0.2"), 1);
        sut.clear();
        Asserts.assertEquals(sut.getTrackedIpCount(), 0);
    }

    @Test
    public void getIpTest() {
        // given
        SocketAddress inetAddress = new InetSocketAddress("127.0.0.1", 3005);
        SocketAddress unresolvedAddress = InetSocketAddress.createUnresolved("example.com", 3005);

        // when
        // then
        Asserts.assertEquals(EzyIpConnectionLimiter.getIp(inetAddress), "127.0.0.1");
        Asserts.assertEquals(EzyIpConnectionLimiter.getIp(unresolvedAddress), "example.com");
        Asserts.assertNull(EzyIpConnectionLimiter.getIp(null));
        Asserts.assertNull(EzyIpConnectionLimiter.getIp(mock(SocketAddress.class)));
    }

    @Test
    public void nullIgnoredIpsTest() {
        // given
        EzySimpleIpConnectionLimitSetting setting = new EzyIpConnectionLimitSettingBuilder()
            .enable(true)
            .build();
        setting.setIgnoredIps(null);

        // when
        EzyIpConnectionLimiter sut = new EzyIpConnectionLimiter(setting);

        // then
        Asserts.assertTrue(sut.isLimited(IP));
    }

    @Test
    public void releaseNotLimitedIpTest() {
        // given
        EzyIpConnectionLimiter sut = new EzyIpConnectionLimiter(
            new EzyIpConnectionLimitSettingBuilder()
                .enable(true)
                .ignoredIp(IP)
                .build()
        );

        // when
        sut.release(IP);
        sut.release(null);

        // then
        Asserts.assertEquals(sut.getTrackedIpCount(), 0);
    }

    @Test
    public void releaseWithoutConnectionTest() {
        // given
        EzyIpConnectionLimiter sut = new EzyIpConnectionLimiter(
            new EzyIpConnectionLimitSettingBuilder()
                .enable(true)
                .maxConnections(1)
                .build()
        );
        sut.tryAcquire(IP);
        sut.release(IP);

        // when
        sut.release(IP);

        // then
        Asserts.assertEquals(sut.getConnectionCount(IP), 0);
        Asserts.assertEquals(sut.getTrackedIpCount(), 1);
    }

    @Test
    public void cleanUpKeepActiveIpTest() throws Exception {
        // given
        EzyIpConnectionLimiter sut = new EzyIpConnectionLimiter(
            new EzyIpConnectionLimitSettingBuilder()
                .enable(true)
                .maxConnections(1)
                .build()
        );
        sut.tryAcquire(IP);
        Thread.sleep(1100);

        // when
        sut.tryAcquire("10.0.0.2");

        // then
        Asserts.assertEquals(sut.getTrackedIpCount(), 2);
        Asserts.assertEquals(sut.getConnectionCount(IP), 1);
    }
}
