package com.auction.client.network;

import com.auction.common.models.*;

import java.io.*;
import java.net.Socket;
import java.util.List;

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

    public ObjectInputStream getIn() {
        return this.in;
    }

    public void sendLoginRequest(String user, String pass) throws Exception {
        connect();
        out.writeObject("LOGIN");
        out.writeObject(user);
        out.writeObject(pass);
        out.flush();
    }


    public void sendRegisterRequest (String username, String password, String role) throws Exception {
        connect();
        User newUser;
        if (role.equals("BIDDER")) {
            newUser = new Bidder(0, username, password);
        } else if (role.equals("SELLER")) {
            newUser = new Seller(0, username, password);
        } else{
            newUser = new Admin(0, username, password);
        }

        // 2. Gửi lệnh REGISTER lên Server
        out.writeObject("REGISTER");
        out.writeObject(newUser);
        out.flush();
    }

    public void sendLogoutRequest() throws IOException {
        if (socket != null && !socket.isClosed()) {
                out.writeObject("LOGOUT");
                out.flush();
            }
    }

    public void sendBidRequest(long auctionId, double amount) throws Exception{
        connect();
        out.writeObject("BID");
        out.writeObject(auctionId);
        out.writeObject(amount);
        out.flush();
    }

    public void sendCreateAuctionRequest(Item item, double startPrice, long duration) throws Exception {
        connect();
        out.writeObject("CREATE_AUCTION");
        out.writeObject(item);
        out.writeObject(startPrice);
        out.writeObject(duration);
        out.flush();
    }

    public void getAllRunningAuctions() throws Exception {
        connect();
        out.writeObject("GET_ALL_AUCTIONS");
        out.flush();
    }

    public void deleteAuction(long auctionId) throws Exception {
        connect();
        out.writeObject("DELETE_AUCTION");
        out.writeObject(auctionId);
        out.flush();
    }

    public void sendItemRequest(Item item) throws Exception {
        connect(); // Đảm bảo luôn có kết nối
        out.writeObject("SEND_ITEM");
        out.writeObject(item);
        out.flush();
        System.out.println("[SocketClient] Da gui item test len Server!");
    }


    private void closeConnection() throws IOException {
        if (in != null) in.close();
        if (out != null) out.close();
        if (socket != null) socket.close();
    }
}

