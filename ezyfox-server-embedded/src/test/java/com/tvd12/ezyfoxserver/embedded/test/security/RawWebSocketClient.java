package com.tvd12.ezyfoxserver.embedded.test.security;

import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.EOFException;
import java.io.IOException;
import java.io.OutputStream;
import java.net.Socket;
import java.nio.charset.StandardCharsets;

public class RawWebSocketClient implements AutoCloseable {

    private final Socket socket;
    private final DataInputStream input;
    private final OutputStream output;

    public static final int NO_CLOSE_CODE = -1;

    public RawWebSocketClient(String host, int port) throws IOException {
        this.socket = new Socket(host, port);
        this.socket.setSoTimeout(5000);
        this.input = new DataInputStream(socket.getInputStream());
        this.output = socket.getOutputStream();
    }

    public int upgrade(String host, int port, String origin) throws IOException {
        StringBuilder request = new StringBuilder()
            .append("GET /ws HTTP/1.1\r\n")
            .append("Host: ").append(host).append(':').append(port).append("\r\n")
            .append("Upgrade: websocket\r\n")
            .append("Connection: Upgrade\r\n")
            .append("Sec-WebSocket-Key: dGhlIHNhbXBsZSBub25jZQ==\r\n")
            .append("Sec-WebSocket-Version: 13\r\n");
        if (origin != null) {
            request.append("Origin: ").append(origin).append("\r\n");
        }
        request.append("\r\n");
        output.write(request.toString().getBytes(StandardCharsets.US_ASCII));
        output.flush();
        String statusLine = readLine();
        String line = statusLine;
        while (!line.isEmpty()) {
            line = readLine();
        }
        return Integer.parseInt(statusLine.split(" ")[1]);
    }

    public void sendText(String text) throws IOException {
        byte[] payload = text.getBytes(StandardCharsets.UTF_8);
        byte[] mask = new byte[] {0x11, 0x22, 0x33, 0x44};
        ByteArrayOutputStream frame = new ByteArrayOutputStream();
        frame.write(0x81);
        if (payload.length < 126) {
            frame.write(0x80 | payload.length);
        } else {
            frame.write(0x80 | 126);
            frame.write((payload.length >> 8) & 0xFF);
            frame.write(payload.length & 0xFF);
        }
        frame.write(mask);
        for (int i = 0; i < payload.length; ++i) {
            frame.write(payload[i] ^ mask[i % 4]);
        }
        output.write(frame.toByteArray());
        output.flush();
    }

    public String readText() throws IOException {
        while (true) {
            int first = input.readUnsignedByte();
            byte[] payload = readPayload();
            int opcode = first & 0x0F;
            if (opcode == 0x01) {
                return new String(payload, StandardCharsets.UTF_8);
            }
            if (opcode == 0x08) {
                throw new EOFException("websocket closed by server");
            }
        }
    }

    private byte[] readPayload() throws IOException {
        int second = input.readUnsignedByte();
        long length = second & 0x7F;
        if (length == 126) {
            length = input.readUnsignedShort();
        } else if (length == 127) {
            length = input.readLong();
        }
        byte[] payload = new byte[(int) length];
        input.readFully(payload);
        return payload;
    }

    public int readCloseCode() throws IOException {
        try {
            while (true) {
                int first = input.readUnsignedByte();
                byte[] payload = readPayload();
                if ((first & 0x0F) == 0x08) {
                    return payload.length >= 2
                        ? ((payload[0] & 0xFF) << 8) | (payload[1] & 0xFF)
                        : NO_CLOSE_CODE;
                }
            }
        } catch (EOFException e) {
            return NO_CLOSE_CODE;
        }
    }

    private String readLine() throws IOException {
        ByteArrayOutputStream buffer = new ByteArrayOutputStream();
        int previous = -1;
        while (true) {
            int current = input.read();
            if (current < 0) {
                throw new EOFException("connection closed while reading http response");
            }
            if (previous == '\r' && current == '\n') {
                byte[] bytes = buffer.toByteArray();
                return new String(bytes, 0, bytes.length - 1, StandardCharsets.US_ASCII);
            }
            buffer.write(current);
            previous = current;
        }
    }

    @Override
    public void close() throws IOException {
        socket.close();
    }
}
