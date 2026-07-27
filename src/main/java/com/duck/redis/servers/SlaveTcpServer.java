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

import com.duck.redis.configs.RedisConfig;
import com.duck.redis.models.Client;
import com.duck.redis.services.CommandHandler;
import com.duck.redis.services.RespSerializer;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Component
@Slf4j
@RequiredArgsConstructor
public class SlaveTcpServer {

    private final RespSerializer respSerializer;
    private final CommandHandler commandHandler;
    private final RedisConfig redisConfig;

    public void start() {
        int port = redisConfig.getPort();
        log.info("You are running on Slave server");
        log.info("Listening on port " + port);

        try (ServerSocket serverSocket = new ServerSocket(port)) {
            serverSocket.setReuseAddress(true);

            CompletableFuture.runAsync(this::initSlavery)
                    .thenRun(() -> log.info("Slave connection future completed"));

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
        try (
                Socket socket = client.getSocket();
                InputStream inputStream = socket.getInputStream();
                OutputStream outputStream = socket.getOutputStream()) {
            byte[] buffer = new byte[socket.getReceiveBufferSize()];

            while (!socket.isClosed()) {
                int bytesRead = inputStream.read(buffer);

                if (bytesRead == -1) {
                    break;
                }

                if (bytesRead == 0) {
                    continue;
                }

                List<String[]> commands = respSerializer.deserialize(
                        Arrays.copyOf(buffer, bytesRead));

                for (String[] command : commands) {
                    commandHandler.handle(command, client);
                }
            }

        } catch (IOException e) {
            log.warn("Client {} disconnected: {}", client.getId(), e.getMessage());
        }
    }

    private void initSlavery() {
        while (true) {
            try (Socket masterSocket = new Socket(redisConfig.getMasterHost(), redisConfig.getMasterPort())) {
                log.info("Connected to master at " + redisConfig.getMasterHost() + ":" + redisConfig.getMasterPort());
                handleMasterConnection(masterSocket);
            } catch (IOException e) {
                log.error("Failed to connect to master: " + e.getMessage());
                try {
                    Thread.sleep(5000); // Retry after 5 seconds
                } catch (InterruptedException ie) {
                    Thread.currentThread().interrupt();
                }
            }
        }
    }

    private void handleMasterConnection(Socket masterSocket) {
        try (InputStream inputStream = masterSocket.getInputStream();
                OutputStream outputStream = masterSocket.getOutputStream()) {

            // Handshake: Send a PING command to the master to check the connection
            byte[] pingCommand = respSerializer.serializeArray(List.of("PING"));
            outputStream.write(pingCommand);

            // Send REPLCONF command to the master
            List<String> replConf = List.of("REPLCONF", "listening-port", String.valueOf(redisConfig.getPort()));
            byte[] replConfCommand = respSerializer.serializeArray(replConf);
            outputStream.write(replConfCommand);

            List<String> replConfCapa = List.of("REPLCONF", "capa", "psync2");
            byte[] replConfCapaCommand = respSerializer.serializeArray(replConfCapa);
            outputStream.write(replConfCapaCommand);

            // Send PSYNC command to the master
            List<String> psyncCommand = List.of("PSYNC", "?", "-1");
            byte[] psyncCommandBytes = respSerializer.serializeArray(psyncCommand);
            outputStream.write(psyncCommandBytes);

            while (masterSocket.isConnected()) {
                byte[] buffer = new byte[masterSocket.getReceiveBufferSize()];
                int bytesRead = inputStream.read(buffer);
                if (bytesRead > 0) {
                    // Process the data received from the master
                    log.info("Received data from master: " + new String(buffer, 0, bytesRead));
                }
            }
        } catch (IOException e) {
            log.error("Error in master connection: " + e.getMessage());
        }
    }
}