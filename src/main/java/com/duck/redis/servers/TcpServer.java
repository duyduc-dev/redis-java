package com.duck.redis.servers;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.ServerSocket;
import java.net.Socket;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.logging.Logger;

import org.springframework.stereotype.Component;

import com.duck.redis.models.Client;
import com.duck.redis.services.CommandHandler;
import com.duck.redis.services.RespSerializer;

import lombok.RequiredArgsConstructor;

@Component
@RequiredArgsConstructor
public class TcpServer {
    private static final Logger logger = Logger.getLogger(TcpServer.class.getName());

    private final RespSerializer respSerializer;
    private final CommandHandler commandHandler;

    public void start(int port) {
        logger.info("Listening on port " + port);

        try (ServerSocket serverSocket = new ServerSocket(port)) {
            serverSocket.setReuseAddress(true);
            int id = 0;
            while (true) {
                Socket clientSocket = serverSocket.accept();
                Client client = Client.builder()
                        .socket(clientSocket)
                        .id(++id)
                        .build();
                CompletableFuture.runAsync(() -> handleClient(client));
            }
        } catch (IOException e) {
            logger.severe("IOException: " + e.getMessage());
        }
    }

    private void handleClient(Client client) {
        try (Socket clientSocket = client.getSocket();
                InputStream inputStream = client.getInputStream();
                OutputStream outputStream = client.getOutputStream()) {

            while (clientSocket.isConnected()) {
                byte[] buffer = new byte[clientSocket.getReceiveBufferSize()];
                int bytesRead = inputStream.read(buffer);
                if (bytesRead > 0) {
                    List<String[]> commands = respSerializer.deserialize(Arrays.copyOf(buffer, bytesRead));
                    for (String[] command : commands) {
                        commandHandler.handle(command, client);
                    }
                }
            }

        } catch (IOException e) {
            logger.warning("Error: " + e.getMessage());
            throw new RuntimeException(e);
        }
    }
}