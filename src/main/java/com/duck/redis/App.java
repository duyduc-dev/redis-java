package com.duck.redis;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.ConfigurableApplicationContext;

import com.duck.redis.configs.RedisConfig;
import com.duck.redis.servers.MasterTcpServer;
import com.duck.redis.servers.SlaveTcpServer;

@SpringBootApplication
public class App {

    private static final int DEFAULT_PORT = 6379;
    private static final String DEFAULT_ROLE = "master";

    public static void main(String[] args) {
        ConfigurableApplicationContext context = SpringApplication.run(App.class, args);

        RedisConfig redisConfig = context.getBean(RedisConfig.class);
        MasterTcpServer masterTcpServer = context.getBean(MasterTcpServer.class);
        SlaveTcpServer slaveTcpServer = context.getBean(SlaveTcpServer.class);

        parseArgs(args, redisConfig);

        if (redisConfig.getRole().equalsIgnoreCase("master")) {
            masterTcpServer.start();
        } else {
            slaveTcpServer.start();
        }
    }

    private static void parseArgs(String[] args, RedisConfig redisConfig) {
        redisConfig.setPort(DEFAULT_PORT);
        redisConfig.setRole(DEFAULT_ROLE);

        for (int i = 0; i < args.length; i++) {
            switch (args[i]) {

                case "--port" -> {
                    if (i + 1 < args.length) {
                        redisConfig.setPort(
                                parsePort(args[++i], DEFAULT_PORT));
                    }
                }

                case "--replicaof" -> {
                    if (i + 1 < args.length) {
                        String[] parts = args[++i]
                                .trim()
                                .split("\\s+");

                        if (parts.length != 2) {
                            System.err.println(
                                    "Invalid --replicaof format. Expected: \"host port\"");
                            continue;
                        }

                        redisConfig.setMasterHost(parts[0]);
                        redisConfig.setMasterPort(
                                parsePort(parts[1], DEFAULT_PORT));
                        redisConfig.setRole("slave");
                    }
                }

                default -> {
                    // Ignore unknown arguments for now
                }
            }
        }
    }

    private static int parsePort(String value, int defaultPort) {
        try {
            return Integer.parseInt(value);
        } catch (NumberFormatException e) {
            System.err.printf(
                    "Invalid port '%s'. Using default port %d.%n",
                    value,
                    defaultPort);

            return defaultPort;
        }
    }
}