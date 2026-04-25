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
        // Lưu ý: ObjectOutputStream phải được tạo TRƯỚC ObjectInputStream để tránh treo kết nối
        try (ObjectOutputStream out = new ObjectOutputStream(socket.getOutputStream());
             ObjectInputStream in = new ObjectInputStream(socket.getInputStream())) {

            while (true) {
                // Đọc lệnh (vẫn dùng String cho lệnh)
                String command = (String) in.readObject();
                System.out.println("Lệnh nhận được: " + command);

                if (command.equals("REGISTER")) {
                    // ĐỌC NGUYÊN ĐỐI TƯỢNG USER GỬI TỪ CLIENT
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
                        out.writeObject(user); // Gửi ngược đối tượng User về cho Client xài
                    } catch (Exception e) {
                        out.writeObject("LOGIN_FAILED|" + e.getMessage());
                    }
                }
                out.flush();
            }
        } catch (Exception e) {
            System.out.println("Kết thúc phiên làm việc với Client.");
        }
    }
}