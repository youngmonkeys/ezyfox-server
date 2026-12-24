package com.tvd12.ezyfoxserver.support.test.exception;

import com.tvd12.ezyfox.entity.EzyObject;
import com.tvd12.ezyfox.factory.EzyEntityFactory;
import com.tvd12.ezyfoxserver.support.exception.EzyUserRequestException;
import com.tvd12.test.assertion.Asserts;
import org.testng.Assert;
import org.testng.annotations.Test;

public class EzyUserRequestExceptionPerformanceTest {

    @Test
    public void deepRequestDataTest() {
        for (int depth : new int[] {1_365, 10_922, 100_000}) {
            // given
            EzyObject data = newDeepObject(depth);

            // when
            long startTime = System.currentTimeMillis();
            for (int i = 0; i < 50; ++i) {
                EzyUserRequestException exception =
                    new EzyUserRequestException("cmd", data, new Exception());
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

    private static EzyObject newDeepObject(int depth) {
        EzyObject root = EzyEntityFactory.newObject();
        EzyObject current = root;
        for (int i = 0; i < depth; ++i) {
            EzyObject child = EzyEntityFactory.newObject();
            current.put("a", child);
            current = child;
        }
        return root;
    }
}
