package com.auction.server.network;

import com.auction.server.service.AuthService;
import com.auction.common.models.User;
import java.io.*;
import java.net.Socket;

public class ClientHandler implements Runnable {
    // mỗi clienthandler là 1 công nhân làm việc trên 1 thread riêng biệt
    private Socket socket;
    private AuthService authService;

    public ClientHandler(Socket socket) {
        this.socket = socket;
        this.authService = AuthService.getInstance();
    }

    @Override
    public void run() {
        // nếu gọi in trước thì nó sẽ đợi đến khi nào nhận đc dữ liệu thì mới chạy tiếp
        try (ObjectOutputStream out = new ObjectOutputStream(socket.getOutputStream());
             ObjectInputStream in = new ObjectInputStream(socket.getInputStream())) {
            while (true) {
                String command = (String) in.readObject();
                if (command.equals("REGISTER")) {
                    User newUser = (User) in.readObject();
                    try {
                        boolean success = authService.register(newUser);
                        out.writeObject(success ? "REGISTER_SUCCESS" : "REGISTER_FAILED|Trùng tên");
                    } catch (Exception e) {
                        out.writeObject("REGISTER_FAILED|" + e.getMessage());
                    }

                } else if (command.equals("LOGIN")) {
                    String username = (String) in.readObject();
                    String password = (String) in.readObject();
                    try {
                        User user = authService.login(username, password);
                        out.writeObject("LOGIN_SUCCESS");
                        out.writeObject(user);
                    } catch (Exception e) {
                        out.writeObject("LOGIN_FAILED|" + e.getMessage());
                    }
                }
                else{
                    break; // logout
                }
                out.flush();
            }
        } catch (Exception e) {
            System.out.println("Kết thúc phiên làm việc với Client.");
        }
    }
}