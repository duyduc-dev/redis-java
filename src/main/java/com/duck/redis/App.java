package com.duck.redis;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.ConfigurableApplicationContext;

import com.duck.redis.servers.TcpServer;

@SpringBootApplication
public class App {

    public static void main(String[] args) {
        ConfigurableApplicationContext context = SpringApplication.run(App.class, args);
        TcpServer app = context.getBean(TcpServer.class);
        int port = 6379; // Default Redis port
        app.start(port);
    }
}
