package com.tvd12.ezyfoxserver.testing.util;

import com.tvd12.ezyfoxserver.util.EzyThrottledLogger;
import org.slf4j.Logger;
import org.testng.annotations.Test;

import static org.mockito.Matchers.any;
import static org.mockito.Matchers.anyString;
import static org.mockito.Matchers.eq;
import static org.mockito.Mockito.*;

public class EzyThrottledLoggerTest {

    @Test
    public void logWithinLimitTest() {
        Logger logger = mock(Logger.class);
        when(logger.isInfoEnabled()).thenReturn(true);
        EzyThrottledLogger instance = new EzyThrottledLogger(logger, 60000L, 2);

        instance.info("message: {}", 1);
        instance.info("message: {}", 2);

        verify(logger, times(1)).info("message: {}", new Object[] {1});
        verify(logger, times(1)).info("message: {}", new Object[] {2});
        verify(logger, never()).info(eq("suppressed {} log(s) in the last {} ms like: {}"), any(), any(), any());
    }

    @Test
    public void suppressWhenExceedLimitTest() throws Exception {
        Logger logger = mock(Logger.class);
        when(logger.isInfoEnabled()).thenReturn(true);
        EzyThrottledLogger instance = new EzyThrottledLogger(logger, 100L, 1);

        instance.info("message: {}", 1);
        instance.info("message: {}", 2);
        instance.info("message: {}", 3);
        verify(logger, never()).info("message: {}", new Object[] {2});
        verify(logger, never()).info("message: {}", new Object[] {3});

        Thread.sleep(150L);
        instance.info("message: {}", 4);

        verify(logger, times(1)).info(
            eq("suppressed {} log(s) in the last {} ms like: {}"),
            eq(2),
            any(),
            eq("message: {}")
        );
        verify(logger, times(1)).info("message: {}", new Object[] {4});
    }

    @Test
    public void separateWindowPerFormatTest() {
        Logger logger = mock(Logger.class);
        when(logger.isInfoEnabled()).thenReturn(true);
        EzyThrottledLogger instance = new EzyThrottledLogger(logger, 60000L, 1);

        instance.info("a: {}", 1);
        instance.info("b: {}", 1);
        instance.info("a: {}", 2);

        verify(logger, times(1)).info("a: {}", new Object[] {1});
        verify(logger, times(1)).info("b: {}", new Object[] {1});
        verify(logger, never()).info("a: {}", new Object[] {2});
    }

    @Test
    public void infoKeepStackTraceTest() {
        Logger logger = mock(Logger.class);
        when(logger.isInfoEnabled()).thenReturn(true);
        EzyThrottledLogger instance = new EzyThrottledLogger(logger);
        Exception e = new IllegalStateException("test");

        instance.info("error on: {}", "channel", e);

        verify(logger, times(1)).info("error on: {}", new Object[] {"channel", e});
    }

    @Test
    public void infoWithoutStackTraceTest() {
        Logger logger = mock(Logger.class);
        when(logger.isInfoEnabled()).thenReturn(true);
        EzyThrottledLogger instance = new EzyThrottledLogger(logger);
        Exception e = new IllegalStateException("test");

        instance.infoWithoutStackTrace("error on: {}", "channel", e);

        verify(logger, times(1)).info(
            "error on: {} (error: {})",
            new Object[] {"channel", e.toString()}
        );
    }

    @Test
    public void infoWithoutStackTraceThrowableConsumedTest() {
        Logger logger = mock(Logger.class);
        when(logger.isInfoEnabled()).thenReturn(true);
        EzyThrottledLogger instance = new EzyThrottledLogger(logger);
        Exception e = new IllegalStateException("test");

        instance.infoWithoutStackTrace("error on: {}, {}", "channel", e);
        instance.infoWithoutStackTrace("no args");
        instance.infoWithoutStackTrace("not throwable: {}", "value");

        verify(logger, times(1)).info("error on: {}, {}", new Object[] {"channel", e});
        verify(logger, times(1)).info("no args", new Object[0]);
        verify(logger, times(1)).info("not throwable: {}", new Object[] {"value"});
    }

    @Test
    public void infoDisabledTest() {
        Logger logger = mock(Logger.class);
        when(logger.isInfoEnabled()).thenReturn(false);
        EzyThrottledLogger instance = new EzyThrottledLogger(logger);

        instance.info("message: {}", 1);
        instance.infoWithoutStackTrace("message: {}", 1);

        verify(logger, never()).info(anyString(), any(Object[].class));
    }

    @Test
    public void infoWithoutStackTraceNullArgsTest() {
        Logger logger = mock(Logger.class);
        when(logger.isInfoEnabled()).thenReturn(true);
        EzyThrottledLogger instance = new EzyThrottledLogger(logger);

        instance.infoWithoutStackTrace("null args", (Object[]) null);

        verify(logger, times(1)).info("null args", (Object[]) null);
    }
}
