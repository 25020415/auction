package com.auction.server.network;

import com.auction.common.models.Auction;
import com.auction.common.models.AuctionStatus;
import com.auction.common.models.Item;
import com.auction.server.service.AuctionService;
import com.auction.server.service.AuthService;
import com.auction.common.models.User;
import com.auction.server.service.UserManager;

import java.io.*;
import java.net.Socket;
import java.net.SocketException;
import java.util.List;

public class ClientHandler implements Runnable {
    // 🌟 SỔ GHI DANH: Quản lý các ID đang online
    private static final java.util.Set<Long> activeUsers = java.util.concurrent.ConcurrentHashMap.newKeySet();
    // 🌟 ID CỤC BỘ: Nhớ ID của tài khoản đang dùng luồng này
    private Long currentUserId = null;

    private Socket socket;
    private volatile ObjectOutputStream out;
    private volatile ObjectInputStream in;
    private UserManager userManager = UserManager.getInstance();
    private AuthService authService;
    private AuctionService auctionService = AuctionService.getInstance();

    public ClientHandler(Socket socket) {
        this.socket = socket;
        this.authService = new AuthService();
    }

    @Override
    public void run() {
        try {
            out = new ObjectOutputStream(socket.getOutputStream());
            out.flush();
            in = new ObjectInputStream(socket.getInputStream());
            ClientManager.getInstance().addClient(this);

            while (!socket.isClosed()) {
                Object obj = in.readObject();
                if (obj == null) break;

                String command = (String) obj;
                switch (command) {
                    case "REGISTER":
                        User newUser = (User) in.readObject();
                        try {
                            userManager.register(newUser);
                            out.writeObject("REGISTER_SUCCESS");
                        } catch (Exception e) {
                            out.writeObject("REGISTER_FAILED|" + e.getMessage());
                        }
                        break;

                    case "LOGIN":
                        try{
                            String username = (String) in.readObject();
                            String password = (String) in.readObject();
                            User user = authService.login(username, password);

                            // 🌟 CHỐT CHẶN BẢO MẬT: Kiểm tra ID đã online chưa
                            if (activeUsers.contains(user.getId())) {
                                out.writeObject("LOGIN_FAILED|Tài khoản đang online ở nơi khác!");
                                out.flush();
                                authService.logout();
                                break; // Chặn đứng
                            }

                            // 🌟 GHI DANH ONLINE
                            this.currentUserId = user.getId();
                            activeUsers.add(this.currentUserId);

                            out.writeObject("LOGIN_SUCCESS");
                            out.writeObject(user);
                            out.flush();
                            System.out.println("Đăng nhập thành công: " + username);
                        } catch (Exception e) {
                            out.writeObject("LOGIN_FAILED|" + e.getMessage());
                            out.flush();
                            System.err.println("Lỗi đăng nhập: " + e.getMessage());
                        }
                        break;

                    case "LOGOUT":
                        // 🌟 XÓA DANH ONLINE TRƯỚC KHI HỦY SESSION
                        if (this.currentUserId != null) {
                            activeUsers.remove(this.currentUserId);
                            System.out.println("[Server] Người dùng ID " + this.currentUserId + " đã đăng xuất.");
                            this.currentUserId = null;
                        }
                        authService.logout();
                        out.writeObject("LOGOUT_SUCCESS");
                        break;

                    case "BID":
                        if (!authService.isLoggedIn()) {
                            out.writeObject("BID_FAILED|Bạn cần đăng nhập trước!");
                            break;
                        }
                        if (!authService.isBidder()){
                            out.writeObject("BID_FAILED|Chỉ BIDDER mới được đấu giá!");
                            break;
                        }
                        long auctionId = (long) in.readObject();
                        double bidAmount = (double) in.readObject();
                        System.out.println("[Server] Có lệnh đặt giá: " + bidAmount + " cho phiên " + auctionId);
                        handleBid(auctionId, bidAmount);
                        break;

                    case "SETUP_AUTO_BID":
                        long autoBidAuctionId = in.readLong();
                        double maxBid = in.readDouble();
                        double increment = in.readDouble();
                        try {
                            auctionService.enableAutoBid(authService.getCurrentUser(), autoBidAuctionId, maxBid, increment);
                            out.writeObject("AUTOBID_SUCCESS");
                        } catch (Exception e) {
                            out.writeObject("AUTOBID_FAILED|" + e.getMessage());
                        }
                        break;

                    case "CANCEL_AUTO_BID":
                        long cancelAuctionId = in.readLong();
                        try {
                            auctionService.cancelAutoBid(authService.getCurrentUser().getId(), cancelAuctionId);
                            out.writeObject("CANCEL_AUTOBID_SUCCESS");
                        } catch (Exception e) {
                            out.writeObject("CANCEL_AUTOBID_FAILED|" + e.getMessage());
                        }
                        break;

                    case "CREATE_AUCTION":
                        if (!authService.isLoggedIn()) {
                            out.writeObject("CREATE_FAILED|Bạn cần đăng nhập để thực hiện chức năng này!");
                            break;
                        }
                        if(!authService.isSeller()){
                            out.writeObject("CREATE_FAILED|Chỉ SELLER mới được tạo phiên đấu giá!");
                            break;
                        }
                        try {
                            Item item = (Item) in.readObject();
                            double startPrice = (double) in.readObject();
                            java.time.LocalDateTime startTime = (java.time.LocalDateTime) in.readObject();
                            java.time.LocalDateTime endTime = (java.time.LocalDateTime) in.readObject();
                            auctionService.createNewAuction(authService.getCurrentUser(), item, startPrice, startTime, endTime);
                            out.writeObject("CREATE_SUCCESS");
                        } catch (Exception e) {
                            out.writeObject("CREATE_FAILED|" + e.getMessage());
                        }
                        break;

                    case "GET_ALL_RUNNING_AUCTIONS":
                        synchronized (out) {
                            out.writeObject(auctionService.getAllRunningAuctions());
                            out.reset();
                            out.flush();
                        }
                        break;

                    case "GET_BID_HISTORY":
                        long histAuctionId = (long) in.readObject();
                        synchronized (out) {
                            out.writeObject("BID_HISTORY_SUCCESS");
                            out.writeObject(auctionService.getBidAuctionHistory(histAuctionId));
                            out.reset();
                            out.flush();
                        }
                        break;

                    case "SEND_ITEM":
                        try {
                            Item receivedItem = (Item) in.readObject();
                            System.out.println("\n[SERVER] Đã nhận được 1 sản phẩm thử nghiệm từ Client!");
                            receivedItem.printInfo();
                            out.writeObject("SEND_ITEM_SUCCESS");
                        } catch (Exception e) {
                            out.writeObject("SEND_ITEM_FAILED|" + e.getMessage());
                        }
                        break;

                    case "GET_SELLER_AUCTIONS":
                        synchronized (out) {
                            out.writeObject(auctionService.getAuctionsBySeller(authService.getCurrentUser().getId()));
                            out.reset();
                            out.flush();
                        }
                        break;

                    case "GET_WON_AUCTIONS":
                        synchronized (out) {
                            out.writeObject(auctionService.getWonAuctions(authService.getCurrentUser().getId()));
                            out.reset();
                            out.flush();
                        }
                        break;

                    case "UPDATE_AUCTION_STATUS":
                        long aucId = (long) in.readObject();
                        String newStatus = (String) in.readObject();
                        try {
                            auctionService.updateAuctionStatusOnly(aucId, newStatus);
                            out.writeObject("UPDATE_STATUS_SUCCESS");
                        } catch (Exception e) {
                            out.writeObject("UPDATE_STATUS_FAILED|" + e.getMessage());
                        }
                        break;

                    case "DELETE_AUCTION":
                        try {
                            long auctionIdToDelete = (long) in.readObject();
                            auctionService.deleteAuction(authService.getCurrentUser(), auctionIdToDelete);
                            out.writeObject("DELETE_SUCCESS");
                            com.auction.server.network.ClientManager.getInstance().broadcast("REFRESH_AUCTIONS");
                        } catch (Exception e) {
                            out.writeObject("DELETE_FAILED|" + e.getMessage());
                        }
                        break;

                    case "EDIT_AUCTION":
                        try {
                            long auctionIdToEdit = (long) in.readObject();
                            Item updatedItem = (Item) in.readObject();
                            double newStartPrice = (double) in.readObject();
                            java.time.LocalDateTime newStartTime = (java.time.LocalDateTime) in.readObject();
                            java.time.LocalDateTime newEndTime = (java.time.LocalDateTime) in.readObject();
                            auctionService.updateAuctionAndItem(authService.getCurrentUser(), auctionIdToEdit, updatedItem, newStartPrice, newStartTime, newEndTime);
                            out.writeObject("EDIT_SUCCESS");
                            com.auction.server.network.ClientManager.getInstance().broadcast("REFRESH_AUCTIONS");
                        } catch (Exception e) {
                            out.writeObject("EDIT_FAILED|" + e.getMessage());
                        }
                        break;

                    case "GET_ALL_AUCTIONS":
                        synchronized (out) {
                            List<Auction> allAuctions = auctionService.getAllAuctions();
                            out.writeObject(allAuctions);
                            out.reset();
                            out.flush();
                        }
                        break;

                    case "GET_BY_STATUS":
                        synchronized (out) {
                            String statusString = (String) in.readObject();
                            try {
                                AuctionStatus statusEnum = AuctionStatus.valueOf(statusString);
                                List<Auction> filteredAuctions = auctionService.getAuctionsByStatus(statusEnum);
                                out.writeObject(filteredAuctions);
                                out.reset();
                                out.flush();
                            } catch (IllegalArgumentException e) {
                                out.writeObject("GET_BY_STATUS_FAILED|Trạng thái không hợp lệ");
                                out.flush();
                            }
                        }
                        break;

                    case "BAN_USER":
                        try {
                            Object idObj = in.readObject();
                            if (idObj instanceof Long) {
                                long userIdToBan = (Long) idObj;
                                com.auction.common.models.User targetUser = com.auction.server.repository.UserDAO.getInstance().getUserById(userIdToBan);
                                if (targetUser == null) throw new Exception("Không tìm thấy người dùng này trong hệ thống!");
                                if (targetUser.getStatus() == com.auction.common.models.UserStatus.BANNED) throw new Exception("Tài khoản này đã bị khóa từ trước!");
                                userManager.banUser(authService.getCurrentUser(), userIdToBan);
                                synchronized (out) {
                                    out.writeObject("BAN_USER_SUCCESS");
                                    out.reset();
                                    out.flush();
                                    List<User> allUsers = userManager.getAllUsers(authService.getCurrentUser());
                                    out.writeObject(allUsers);
                                    out.reset();
                                    out.flush();
                                }
                            }
                        } catch (Exception e) {
                            synchronized (out) {
                                out.writeObject("BAN_USER_FAILED|" + e.getMessage());
                                out.flush();
                            }
                        }
                        break;

                    case "UNBAN_USER":
                        try {
                            Object idObjUnban = in.readObject();
                            if (idObjUnban instanceof Long) {
                                long userIdToUnban = (Long) idObjUnban;
                                userManager.unbanUser(authService.getCurrentUser(), userIdToUnban);
                                synchronized (out) {
                                    out.writeObject("UNBAN_USER_SUCCESS");
                                    out.reset();
                                    out.flush();
                                    List<User> allUsers = userManager.getAllUsers(authService.getCurrentUser());
                                    out.writeObject(allUsers);
                                    out.reset();
                                    out.flush();
                                }
                            }
                        } catch (Exception e) {
                            synchronized (out) {
                                out.writeObject("UNBAN_USER_FAILED|" + e.getMessage());
                                out.flush();
                            }
                        }
                        break;

                    case "GET_ALL_USERS":
                        List<User> allUsers = userManager.getAllUsers(authService.getCurrentUser());
                        synchronized (out) {
                            out.writeObject(allUsers);
                            out.reset();
                            out.flush();
                        }
                        break;
                }
                out.flush();
            }
        } catch (EOFException e) {
            System.out.println("[Server] Client đã ngắt kết nối bình thường.");
        } catch(Exception e) {
            System.err.println("Lỗi xử lý Client: " + e.getMessage());
        } finally {
            // 🌟 GIẢI PHÓNG KHI ĐÓNG APP ĐỘT NGỘT HOẶC MẤT MẠNG
            if (this.currentUserId != null) {
                activeUsers.remove(this.currentUserId);
                System.out.println("[Server] Giải phóng ngầm tài khoản ID " + this.currentUserId + " do đóng Launcher.");
            }
            ClientManager.getInstance().removeClient(this);
            closeResources();
        }
    }

    private void handleBid(long auctionId,  double amount) throws Exception {
        try{
            auctionService.handlePlaceBid(authService.getCurrentUser(),auctionId,amount);
            out.writeObject("BID_SUCCESS");
            out.writeObject(amount);
            out.flush();
            String broadcastMsg = "UPDATE_PRICE|" + auctionId + "|" + amount + "|" + authService.getCurrentUser().getUsername();
            com.auction.server.network.ClientManager.getInstance().broadcast(broadcastMsg);
            System.out.println("Đang broadcast giá mới cho tất cả client");
        } catch (Exception e) {
            out.writeObject("BID_FAILED|" + e.getMessage());
        }
    }

    public void sendMessage(Object msg) throws IOException {
        if (out == null) return;
        synchronized (out) {
            out.writeObject(msg);
            out.reset();
            out.flush();
        }
    }

    private void closeResources() {
        try {
            if (in != null) in.close();
            if (out != null) out.close();
            if (socket != null && !socket.isClosed()) socket.close();
        } catch (IOException e) {
            e.printStackTrace();
        }
    }
}