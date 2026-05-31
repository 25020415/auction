package com.auction.client.network;

import com.auction.common.ConfigLoader;
import com.auction.common.models.*;
import java.io.*;
import java.net.Socket;
import java.net.SocketException;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;

public class SocketClient {
    private Socket socket;
    private ObjectOutputStream out;
    private ObjectInputStream in;
    private static SocketClient instance;
    private final String HOST = ConfigLoader.getHost();;
    private final int PORT = ConfigLoader.getPort();

    private volatile Thread listenerThread;
    private volatile ClientListener clientListener;
    private static final Logger logger = Logger.getLogger(SocketClient.class.getName());

    private SocketClient(){}

    public static SocketClient getInstance(){
        if (instance == null){
            instance = new SocketClient();
        }
        return instance;
    }

    public synchronized void connect() throws IOException {
        if (socket == null || socket.isClosed()) {
            socket = new Socket(HOST, PORT);
            out = new ObjectOutputStream(socket.getOutputStream());
            out.flush();
            in = new ObjectInputStream(socket.getInputStream());
            logger.info("Connected to server " + HOST + ":" + PORT);
        }
    }

    // lazy-get: đảm bảo connect trước khi trả về stream (giữ tương thích)
    public synchronized ObjectInputStream getIn() throws IOException {
        if (in == null) {
            connect();
        }
        return this.in;
    }

    // Bắt đầu listener do SocketClient quản lý
    public synchronized void startListener(AuctionEventListener eventListener) throws IOException {
        connect(); // ensure streams exist

        if (listenerThread != null && listenerThread.isAlive()) {
            logger.info("Listener already running");
            return;
        }

        clientListener = new ClientListener(in, eventListener);
        listenerThread = new Thread(clientListener, "ClientListenerThread");
        listenerThread.setDaemon(true);
        listenerThread.start();
        logger.info("Started ClientListener thread");
    }

    // Dừng listener và đóng stream để giải phóng blocking readObject
    public synchronized void stopListener() {
        try {
            closeConnection();
        } catch (IOException e) {
            logger.log(Level.WARNING, "Error while closing connection", e);
        }

        if (listenerThread != null) {
            try {
                listenerThread.join(2000);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
            listenerThread = null;
        }

        clientListener = null;
        logger.info("Stopped ClientListener");
    }

    // Ngắt hoàn toàn kết nối
    public synchronized void disconnect() {
        stopListener();
        try {
            if (socket != null && !socket.isClosed()) socket.close();
        } catch (IOException e) {
            logger.log(Level.WARNING, "Error while disconnecting socket", e);
        }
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
            newUser = new Bidder(0, username, password, UserStatus.ACTIVE);
        } else if (role.equals("SELLER")) {
            newUser = new Seller(0, username, password, UserStatus.ACTIVE);
        } else{
            newUser = new Admin(0, username, password, UserStatus.ACTIVE);
        }

        out.writeObject("REGISTER");
        out.writeObject(newUser);
        out.flush();
    }
    public void sendBidRequest(long auctionId, double bidAmount) throws Exception {
        connect();
        out.writeObject("BID");
        out.writeObject(auctionId); // Gửi dạng Object để Server dùng readObject()
        out.writeObject(bidAmount);
        out.flush();
    }

    public void sendCreateAuctionRequest(Item item, double startPrice, java.time.LocalDateTime startTime, java.time.LocalDateTime endTime) throws Exception {
        connect();
        out.writeObject("CREATE_AUCTION");
        out.writeObject(item);
        out.writeObject(startPrice);
        out.writeObject(startTime);
        out.writeObject(endTime);
        out.flush();
    }

    public void getAllRunningAuctions() throws Exception {
        out.writeObject("GET_ALL_RUNNING_AUCTIONS");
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
        logger.info("[SocketClient] Đã gửi item test lên Server!");
    }

    public void sendAutoBidConfig(long auctionId, double maxBid, double increment) throws Exception {
        connect();
        out.writeObject("SETUP_AUTO_BID");
        out.writeLong(auctionId);
        out.writeDouble(maxBid);
        out.writeDouble(increment);
        out.flush();
    }

    public void sendCancelAutoBid(long auctionId) throws Exception {
        connect();
        out.writeObject("CANCEL_AUTO_BID");
        out.writeLong(auctionId);
        out.flush();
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
    public void getSellerAuctions() throws Exception {
        connect();
        out.writeObject("GET_SELLER_AUCTIONS");
        out.flush();
    }

    public void getWonAuctions() throws Exception {
        connect();
        out.writeObject("GET_WON_AUCTIONS");
        out.flush();
    }

    public void updateAuctionStatus(long auctionId, String newStatus) throws Exception {
        connect();
        out.writeObject("UPDATE_AUCTION_STATUS");
        out.writeObject(auctionId);
        out.writeObject(newStatus);
        out.flush();
    }

    public void requestBidHistory(long auctionId) throws Exception {
        connect();
        out.writeObject("GET_BID_HISTORY");
        out.writeObject(auctionId);
        out.flush();
    }

    public void sendLogoutRequest() throws IOException {
        if (out != null && socket != null && !socket.isClosed()) {
            // Dùng synchronized để ép luồng đăng xuất phải được gửi trọn vẹn
            synchronized(out) {
                out.writeObject("LOGOUT");
                out.flush();
            }
        }
    }

    // public closeConnection để stop listener bằng cách đóng stream/socket
    public synchronized void closeConnection() throws IOException {
        if (in != null) {
            try { in.close(); } catch (IOException ignored) {}
            in = null;
        }
        if (out != null) {
            try { out.close(); } catch (IOException ignored) {}
            out = null;
        }
        if (socket != null) {
            try { socket.close(); } catch (IOException ignored) {}
            socket = null;
        }
    }

    // giả sử clientListener là đối tượng ClientListener đang chạy (được tạo trong startListener)
    public synchronized void setEventListener(AuctionEventListener newListener) {
        if (clientListener != null) {
            clientListener.setListener(newListener);
        } else {
            // nếu listener chưa chạy → khởi chạy mới
            try {
                startListener(newListener);
            } catch (IOException e) {
                // log lỗi, caller sẽ phải xử lý
                e.printStackTrace();
            }
        }
    }

    public void getAuctionsByStatus(AuctionStatus status) throws Exception {
        connect(); // 🌟 Bảo đảm kết nối luôn sống
        if (status == null) {
            System.err.println("[Client] Trạng thái truyền vào bị null!");
            return;
        }
        if (out != null) {
            out.writeObject("GET_BY_STATUS"); // Gửi lệnh trước
            out.writeObject(status.name());    // Gửi tham số sau
            out.flush();
            System.out.println("[Client] Đã gửi lệnh GET_BY_STATUS: " + status.name());
        }
    }

    // 2. Hàm lấy toàn bộ danh sách đấu giá
    public void getAllAuctions() throws Exception {
        connect(); // 🌟 Bảo đảm kết nối luôn sống
        if (out != null) {
            out.writeObject("GET_ALL_AUCTIONS");
            out.flush();
            System.out.println("[Client] Đã gửi yêu cầu lấy toàn bộ danh sách phiên (Admin)");
        } else {
            System.err.println("[Client] Lỗi: Chưa kết nối đến Server (out là null)");
        }
    }
    /**
     * Gửi yêu cầu khóa tài khoản người dùng lên Server (Dạng Object Stream)
     */
    public void sendBanUserRequest(long userId) throws Exception {
        try {
            synchronized (out) {
                // 🌟 Bước 1: Gửi chuỗi lệnh để Server nhảy vào đúng switch-case
                out.writeObject("BAN_USER");

                // 🌟 Bước 2: Gửi dữ liệu đi sau dưới dạng Object
                out.writeObject(Long.valueOf(userId));
                out.reset();
                out.flush();
            }
            System.out.println("[Client] Đã gửi yêu cầu BAN_USER cho ID: " + userId);
        } catch (Exception e) {
            System.err.println("Lỗi gửi yêu cầu khóa: " + e.getMessage());
        }
    }

    public void sendUnbanUserRequest(long userId) throws Exception {
        try {
            synchronized (out) {
                out.writeObject("UNBAN_USER");
                out.writeObject(Long.valueOf(userId));
                out.reset();
                out.flush();
            }
            System.out.println("[Client] Đã gửi yêu cầu UNBAN_USER cho ID: " + userId);
        } catch (Exception e) {
            System.err.println("Lỗi gửi yêu cầu mở khóa: " + e.getMessage());
        }
    }

    public void sendGetAllUsersRequest() throws Exception {
        connect(); // Đảm bảo kết nối sống
        if (out != null) {
            out.writeObject("GET_ALL_USERS");
            out.flush();
            System.out.println("[Client] Đã gửi yêu cầu lấy danh sách người dùng lên Server.");
        }
    }

    public void sendEditAuctionRequest(long auctionId, Item item, double startPrice, java.time.LocalDateTime startTime, java.time.LocalDateTime endTime) throws Exception {
        connect();
        out.writeObject("EDIT_AUCTION");
        out.writeObject(auctionId);
        out.writeObject(item);
        out.writeObject(startPrice);
        out.writeObject(startTime);
        out.writeObject(endTime);
        out.flush();
    }
}