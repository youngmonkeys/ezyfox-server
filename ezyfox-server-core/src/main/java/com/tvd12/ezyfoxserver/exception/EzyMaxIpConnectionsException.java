package com.tvd12.ezyfoxserver.exception;

public class EzyMaxIpConnectionsException extends IllegalStateException {
    private static final long serialVersionUID = -3829518712386102457L;

    public EzyMaxIpConnectionsException(String ip) {
        super("ip: " + ip + " has reached the connection limit");
    }
}
