package com.tvd12.ezyfoxserver.support.test.exception;

import com.tvd12.ezyfoxserver.support.exception.EzyUserRequestException;
import org.testng.annotations.Test;

public class EzyUserRequestExceptionTest {

    @Test
    public void test() {
        EzyUserRequestException ex = new EzyUserRequestException("cmd", "data", new Exception());
        assert ex.getCommand().equals("cmd");
        assert ex.getData().equals("data");
    }

    @Test
    public void messageContainsDataTypeOnlyTest() {
        EzyUserRequestException ex = new EzyUserRequestException("cmd", "data", new Exception());
        EzyUserRequestException nullDataEx = new EzyUserRequestException("cmd", null, new Exception());
        assert ex.getMessage().equals("handle request: cmd with data type: java.lang.String error");
        assert nullDataEx.getMessage().equals("handle request: cmd with data type: null error");
    }
}
