package com.tvd12.ezyfoxserver.testing.exception;

import com.tvd12.ezyfox.entity.EzyArray;
import com.tvd12.ezyfox.factory.EzyEntityFactory;
import com.tvd12.ezyfoxserver.constant.EzyCommand;
import com.tvd12.ezyfoxserver.entity.EzySession;
import com.tvd12.ezyfoxserver.exception.EzyRequestHandleException;
import com.tvd12.test.assertion.Asserts;
import org.mockito.Mockito;
import org.testng.Assert;
import org.testng.annotations.Test;

public class EzyRequestHandleExceptionPerformanceTest {

    @Test
    public void deepRequestDataTest() {
        // given
        EzySession session = Mockito.mock(EzySession.class);
        Mockito.when(session.getName()).thenReturn("attacker");

        for (int depth : new int[] {4_095, 8_191, 100_000}) {
            EzyArray data = newDeepArray(depth);

            // when
            long startTime = System.currentTimeMillis();
            for (int i = 0; i < 50; ++i) {
                EzyRequestHandleException exception = EzyRequestHandleException
                    .requestHandleException(session, EzyCommand.APP_REQUEST, data, new Exception());
                Asserts.assertTrue(exception.getData() == data);
            }
            long elapsedTime = System.currentTimeMillis() - startTime;

            // then
            Assert.assertTrue(
                elapsedTime < 1000,
                "depth " + depth + ": 50 exceptions took: " + elapsedTime + " ms"
            );
        }
    }

    private static EzyArray newDeepArray(int depth) {
        EzyArray root = EzyEntityFactory.newArray();
        EzyArray current = root;
        for (int i = 0; i < depth; ++i) {
            EzyArray child = EzyEntityFactory.newArray();
            current.add(child);
            current = child;
        }
        return root;
    }
}
