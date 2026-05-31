package com.auction.server.network;

import java.util.*;
import java.util.logging.Logger;

public class ClientManager {
    private static final Logger logger = Logger.getLogger(ClientManager.class.getName());
    private final Set<ClientHandler> clients = Collections.synchronizedSet(new HashSet<>());

    private static class Holder {
        private static final ClientManager INSTANCE = new ClientManager();
    }

    public static ClientManager getInstance() {
        return Holder.INSTANCE;
    }

    public void addClient(ClientHandler client) {
        clients.add(client);
    }

    public void removeClient(ClientHandler client) {
        clients.remove(client);
    }

    public void broadcast(String message) {
        synchronized (clients) { // Lock danh sách để tránh lỗi khi có người thoát ra giữa chừng
            for (ClientHandler client : clients) {
                try {
                    client.sendMessage(message);
                } catch (Exception e) {
                    logger.severe("Lỗi khi gửi tin nhắn đến client: " + e.getMessage());
                }
            }
        }
    }
}
