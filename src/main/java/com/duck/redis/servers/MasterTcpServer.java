package com.duck.redis.servers;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.ServerSocket;
import java.net.Socket;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.CompletableFuture;

import org.springframework.stereotype.Component;

import com.duck.redis.configs.ConnectionPool;
import com.duck.redis.configs.RedisConfig;
import com.duck.redis.models.Client;
import com.duck.redis.services.CommandHandler;
import com.duck.redis.services.RespSerializer;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Component
@Slf4j
@RequiredArgsConstructor
public class MasterTcpServer {

    private final RespSerializer respSerializer;
    private final CommandHandler commandHandler;
    private final RedisConfig redisConfig;
    private final ConnectionPool connectionPool;

    public void start() {
        int port = redisConfig.getPort();
        log.info("Listening on port " + port);

        try (ServerSocket serverSocket = new ServerSocket(port)) {
            serverSocket.setReuseAddress(true);
            int id = 0;
            while (true) {
                log.info("Accepted client with id " + id);
                Socket clientSocket = serverSocket.accept();
                Client client = Client.builder()
                        .socket(clientSocket)
                        .id(++id)
                        .build();
                CompletableFuture.runAsync(() -> handleClient(client));
            }
        } catch (IOException e) {
            log.error("IOException: " + e.getMessage());
        }
    }

    private void handleClient(Client client) {
        connectionPool.addClient(client);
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
            log.warn("Error: " + e.getMessage());
            throw new RuntimeException(e);
        } finally {
            connectionPool.removeClient(client);
            connectionPool.removeSlave(client);
        }
    }
}