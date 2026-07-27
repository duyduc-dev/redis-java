package com.duck.redis.models;

import java.io.InputStream;
import java.io.OutputStream;
import java.net.Socket;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.RequiredArgsConstructor;

@Data
@AllArgsConstructor
@RequiredArgsConstructor
@Builder
public class Client {
    public int id;
    private Socket socket;

    public InputStream getInputStream() {
        try {
            return socket.getInputStream();
        } catch (Exception e) {
            e.printStackTrace();
            return null;
        }
    }

    public OutputStream getOutputStream() {
        try {
            return socket.getOutputStream();
        } catch (Exception e) {
            e.printStackTrace();
            return null;
        }
    }

    public void sendResponse(byte[]... response) throws Exception {
        for (byte[] r : response) {
            if (r != null) {
                getOutputStream().write(r);
            }
        }
    }
}
