package com.auction.client.network;

import com.auction.common.models.*;

import java.io.IOException;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.net.Socket;

public class SocketClient {
    private Socket socket;
    private ObjectOutputStream out;
    private ObjectInputStream in;
    private static SocketClient  instance;

    private SocketClient(){}

    public static SocketClient getInstance(){
        if (instance == null){
            instance=new SocketClient();
        }
        return instance;
    }
    // Kết nối 1 lần duy nhất khi mở App
    public void connect() throws IOException {
        if (socket == null || socket.isClosed()) {
            socket = new Socket("localhost", 9999);
            out = new ObjectOutputStream(socket.getOutputStream());
            in = new ObjectInputStream(socket.getInputStream());
        }
    }

    // Hàm này sẽ được Controller gọi khi nhấn nút Login
    public User sendLoginRequest(String user, String pass) throws Exception {
        out.writeObject("LOGIN");
        out.writeObject(user);
        out.writeObject(pass);
        out.flush();

        String status = (String) in.readObject();
        if (status.equals("LOGIN_SUCCESS")) {
            return (User) in.readObject();
        }
        throw new Exception(status);
    }

    public String sendRegisterrequest (String username, String password, String role) {
        try {
            // 1. Tạo đối tượng phù hợp dựa trên lựa chọn của người dùng
            User newUser;
            String id = "ID" + System.currentTimeMillis(); // Tạo ID tự động

            if (role.equalsIgnoreCase("BIDDER")) {
                newUser = new Bidder(id, username, password, 0.0); // Mới đăng ký thì 0 đồng
            } else {
                newUser = new Seller(id, username, password);
            }

            // 2. Gửi lệnh REGISTER lên Server
            out.writeObject("REGISTER");

            // 3. Gửi nguyên đối tượng User (Bidder hoặc Seller)
            out.writeObject(newUser);
            out.flush();

            return (String) in.readObject();
        } catch (Exception e) {
            return "ERROR|" + e.getMessage();
        }
    }
}

