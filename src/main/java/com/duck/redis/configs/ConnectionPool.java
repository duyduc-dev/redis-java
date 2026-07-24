package com.duck.redis.configs;

import java.util.HashSet;
import java.util.Set;

import org.springframework.stereotype.Component;

import com.duck.redis.models.Client;
import com.duck.redis.models.Slave;

import lombok.Data;

@Component
@Data
public class ConnectionPool {
    private Set<Client> clients = new HashSet<>();
    private Set<Slave> slaves = new HashSet<>();

    public void addClient(Client client) {
        if (client == null) {
            throw new IllegalArgumentException("Client cannot be null");
        }
        clients.add(client);
    }

    public void addSlave(Slave slave) {
        if (slave == null) {
            throw new IllegalArgumentException("Slave cannot be null");
        }
        slaves.add(slave);
    }

    public boolean removeClient(Client client) {
        if (client == null) {
            throw new IllegalArgumentException("Client cannot be null");
        }
        return clients.remove(client);
    }

    public boolean removeSlave(Slave slave) {
        if (slave == null) {
            throw new IllegalArgumentException("Slave cannot be null");
        }
        return slaves.remove(slave);
    }

    public boolean removeSlave(Client client) {
        if (client == null) {
            throw new IllegalArgumentException("Client cannot be null");
        }
        return slaves.removeIf(slave -> slave.getClient().equals(client));
    }

    public Slave getSlave(Client client) {
        if (client == null) {
            throw new IllegalArgumentException("Client cannot be null");
        }
        return slaves.stream()
                .filter(slave -> slave.getClient().equals(client))
                .findFirst()
                .orElse(null);
    }
}
