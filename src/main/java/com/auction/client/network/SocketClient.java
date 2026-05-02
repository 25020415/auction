package com.auction.client.network;

import com.auction.common.models.*;

import java.io.*;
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

    public void connect() throws IOException {
        if (socket == null || socket.isClosed()) {
            socket = new Socket("127.0.0.1", 9999);
            out = new ObjectOutputStream(socket.getOutputStream());
            out.flush();
            // gửi đi luôn
            in = new ObjectInputStream(socket.getInputStream());
        }
    }

    public User sendLoginRequest(String user, String pass) throws Exception {
        connect();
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

    public String sendRegisterRequest (String username, String password, String role) throws Exception {
        connect();
        User newUser;
        if (role.equals("BIDDER")) {
            newUser = new Bidder("0", username, password, 0.0);
        } else if (role.equals("SELLER")) {
            newUser = new Seller("0", username, password);
        } else{
            newUser = new Admin("0", username, password);
        }

        // 2. Gửi lệnh REGISTER lên Server
        out.writeObject("REGISTER");
        out.writeObject(newUser);
        out.flush();

        String status= (String) in.readObject();
        if (status.equals("REGISTER_SUCCESS")) {
            return status;
        }
        else{
            throw new Exception (status);
        }
    }

    public void logout() throws IOException {
        if (socket != null && !socket.isClosed()) {
            out.writeObject("LOGOUT");
            out.flush();
            closeConnection();
        }
    }

    private void closeConnection() throws IOException {
        if (in != null) in.close();
        if (out != null) out.close();
        if (socket != null) socket.close();
    }
}

