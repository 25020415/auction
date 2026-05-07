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
    private final String HOST = "127.0.0.1";
    private final int PORT = 9999;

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

        String status= (String) in.readObject();
        if (status.equals("REGISTER_SUCCESS")) {
            return status;
        }
        else{
            throw new Exception (status);
        }
    }

    public void sendBidRequest(int itemId, double bidAmount) throws Exception {
        connect();
        out.writeObject("PLACE_BID");
        out.writeInt(itemId);
        out.writeDouble(bidAmount);
        out.flush();

        String response = (String) in.readObject();
        if (!response.equals("BID_SUCCESS")) {
            throw new Exception(response);
        }
    }

    public void sendCreateAuctionRequest(Item item, double startPrice, long duration) throws Exception {
        out.writeObject("CREATE_AUCTION");
        out.writeObject(item);
        out.writeObject(startPrice);
        out.writeObject(duration);
        out.flush();
    }

    public void getAllRunningAuctions() throws Exception {
        out.writeObject("GET_ALL_AUCTIONS");
        out.flush();
    }

    public void deleteAuction(long auctionId) throws Exception {
        out.writeObject("DELETE_AUCTION");
        out.writeObject(auctionId);
        out.flush();
    }

    public void sendItemRequest(Item item) throws Exception {
        out.writeObject("SEND_ITEM");
        out.writeObject(item);
        out.flush();
        System.out.println("[SocketClient] Da gui item test len Server!");
    }

    public void sendAutoBidConfig(int itemId, double maxBid, double increment) throws Exception {
        connect();
        out.writeObject("SETUP_AUTO_BID");
        out.writeInt(itemId);
        out.writeDouble(maxBid);
        out.writeDouble(increment);
        out.flush();

        String status = (String) in.readObject();
        if (!status.equals("AUTOBID_ENABLED")) {
            throw new Exception(status);
        }
    }

    public List<Double> getPriceHistory(int itemId) throws Exception {
        connect();
        out.writeObject("GET_PRICE_HISTORY");
        out.writeInt(itemId);
        out.flush();

        return (List<Double>) in.readObject();
    }

    public void checkAntiSniping(int itemId) throws Exception {
        connect();
        out.writeObject("CHECK_ANTI_SNIPE");
        out.writeInt(itemId);
        out.flush();
    }

    public void sendLogoutRequest() throws IOException {
        if (socket != null && !socket.isClosed()) {
            out.writeObject("LOGOUT");
            out.flush();
        }
    }

    private void closeConnection() throws IOException {
        if (in != null) in.close();
        if (out != null) out.close();
        if (socket != null) socket.close();
    }
}

