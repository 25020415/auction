package com.auction.server.network;

import java.util.*;

public class ClientManager {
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
                    // Nếu client này bị lỗi, ta có thể tạm bỏ qua hoặc remove sau
                }
            }
        }
    }
}
