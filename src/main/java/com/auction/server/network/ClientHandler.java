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
    // mỗi clienthandler là 1 công nhân làm việc trên 1 thread riêng biệt
    private Socket socket;
    private volatile ObjectOutputStream out;
    private volatile ObjectInputStream in;
    private UserManager userManager = UserManager.getInstance();
    private AuthService authService;
    private AuctionService auctionService=AuctionService.getInstance();

    public ClientHandler(Socket socket) {
        this.socket = socket;
        this.authService = new AuthService();
    }

    @Override
    public void run() {
        // nếu gọi in trước thì nó sẽ đợi đến khi nào nhận đc dữ liệu thì mới chạy tiếp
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
                            out.writeObject("LOGIN_SUCCESS");
                            out.writeObject(user);
                            System.out.println("Đăng nhập thành công: " + username);
                        } catch (Exception e) {
                            out.writeObject("LOGIN_FAILED|" + e.getMessage());
                            out.flush();
                            System.err.println("Lỗi đăng nhập: " + e.getMessage());

                        }
                        break;

                    case "LOGOUT":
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
                            // Gọi luồng xử lý Auto-Bid đã được xây dựng trong AuctionService
                            auctionService.enableAutoBid(authService.getCurrentUser(), autoBidAuctionId, maxBid, increment);

                            out.writeObject("AUTOBID_SUCCESS");
                        } catch (Exception e) {
                            out.writeObject("AUTOBID_FAILED|" + e.getMessage());
                        }
                        break;

                    case "CANCEL_AUTO_BID":
                        long cancelAuctionId = in.readLong();
                        try {
                            // Gọi luồng xóa Bot trong AuctionService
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
                            // 2. Đọc dữ liệu chuẩn xác theo luồng Client gửi
                            Item item = (Item) in.readObject();
                            double startPrice = (double) in.readObject();
                            java.time.LocalDateTime startTime = (java.time.LocalDateTime) in.readObject();
                            java.time.LocalDateTime endTime = (java.time.LocalDateTime) in.readObject();

                            // 3. Gọi AuctionService
                            auctionService.createNewAuction(authService.getCurrentUser(), item, startPrice, startTime, endTime);

                            // 4. Phản hồi thành công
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
                            out.writeObject("BID_HISTORY_SUCCESS"); // THÊM DÒNG NÀY ĐỂ GẮN NHÃN
                            out.writeObject(auctionService.getBidAuctionHistory(histAuctionId));
                            out.reset();
                            out.flush();
                        }
                        break;

                    case "SEND_ITEM":
                        try {
                            // Đọc đối tượng Item từ luồng vào
                            Item receivedItem = (Item) in.readObject();

                            System.out.println("\n[SERVER] Đã nhận được 1 sản phẩm thử nghiệm từ Client!");
                            // Gọi hàm in thông tin (tương đương logic file cũ)
                            receivedItem.printInfo();

                            // Có thể phản hồi lại cho Client để xác nhận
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
                            
                            // Báo cho toàn hệ thống cập nhật lại bảng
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
                            
                            // Báo cho toàn hệ thống cập nhật lại bảng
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
                            System.out.println("[Server] Đã gửi toàn bộ " + (allAuctions != null ? allAuctions.size() : 0) + " phiên đấu giá cho Admin.");
                        }
                        break;

                    case "GET_BY_STATUS":
                        synchronized (out) {
                            // 1. Đọc dữ liệu dưới dạng String (vì Client gửi String)
                            String statusString = (String) in.readObject();

                            try {
                                // 2. Chuyển chuỗi String thành Enum AuctionStatus
                                AuctionStatus statusEnum = AuctionStatus.valueOf(statusString);

                                // 3. Gọi Service lọc danh sách theo trạng thái truyền lên
                                List<Auction> filteredAuctions = auctionService.getAuctionsByStatus(statusEnum);

                                out.writeObject(filteredAuctions);
                                out.reset();
                                out.flush();
                                System.out.println("[Server] Admin lọc trạng thái [" + statusEnum + "], tìm thấy: " + filteredAuctions.size());
                            } catch (IllegalArgumentException e) {
                                // Xử lý trường hợp chuỗi gửi lên không khớp với bất kỳ giá trị nào trong Enum
                                System.err.println("[Server] Lỗi: Client gửi trạng thái không hợp lệ: " + statusString);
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
                                System.out.println("[Server] Nhận lệnh BAN người dùng có ID: " + userIdToBan);

                                // BỔ SUNG LOGIC CHẶN BAN TRÙNG LẶP Ở ĐÂY
                                com.auction.common.models.User targetUser = com.auction.server.repository.UserDAO.getInstance().getUserById(userIdToBan);
                                if (targetUser == null) {
                                    throw new Exception("Không tìm thấy người dùng này trong hệ thống!");
                                }
                                if (targetUser.getStatus() == com.auction.common.models.UserStatus.BANNED) {
                                    // Nếu đã BANNED từ trước, ném ra lỗi để giao diện hiển thị Popup Thất bại
                                    throw new Exception("Tài khoản này đã bị khóa từ trước!");
                                }

                                // Gọi hàm xử lý cập nhật trạng thái trong UserManager
                                userManager.banUser(authService.getCurrentUser(), userIdToBan);

                                synchronized (out) {
                                    // 1. Phản hồi chuỗi thành công về cho Client biết
                                    out.writeObject("BAN_USER_SUCCESS");
                                    out.reset();
                                    out.flush();

                                    // 2. Lấy TOÀN BỘ User (Cả ACTIVE lẫn BANNED) gửi về để Client cập nhật giao diện
                                    List<User> allUsers = userManager.getAllUsers(authService.getCurrentUser());
                                    out.writeObject(allUsers);
                                    out.reset();
                                    out.flush();
                                    System.out.println("[Server] Đã cập nhật trạng thái và gửi lại danh sách toàn bộ " + allUsers.size() + " người dùng.");
                                }
                            } else {
                                System.err.println("[Server] Lỗi: Dữ liệu ID truyền lên không đúng kiểu Long! Kiểu thực tế: " + idObj.getClass().getName());
                            }
                        } catch (Exception e) {
                            System.err.println("[Server] Lỗi xử lý BAN_USER: " + e.getMessage());
                            e.printStackTrace();
                            synchronized (out) {
                                // 🌟 Gửi kèm câu thông báo lỗi về cho Client hiển thị Popup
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
                                System.out.println("[Server] Nhận lệnh UNBAN người dùng có ID: " + userIdToUnban);

                                userManager.unbanUser(authService.getCurrentUser(), userIdToUnban);

                                synchronized (out) {
                                    out.writeObject("UNBAN_USER_SUCCESS");
                                    out.reset();
                                    out.flush();

                                    List<User> allUsers = userManager.getAllUsers(authService.getCurrentUser());
                                    out.writeObject(allUsers);
                                    out.reset();
                                    out.flush();
                                    System.out.println("[Server] Đã mở khóa và gửi lại danh sách toàn bộ " + allUsers.size() + " người dùng.");
                                }
                            }
                        } catch (Exception e) {
                            System.err.println("[Server] Lỗi xử lý UNBAN_USER: " + e.getMessage());
                            e.printStackTrace();
                            synchronized (out) {
                                out.writeObject("UNBAN_USER_FAILED|" + e.getMessage());
                                out.flush();
                            }
                        }
                        break;

                    case "GET_ALL_USERS":
                        List<User> allUsers = userManager.getAllUsers(authService.getCurrentUser());

                        // 2. Gửi trả mảng danh sách này về cho Client
                        synchronized (out) {
                            out.writeObject(allUsers);
                            out.reset();
                            out.flush();
                        }
                        System.out.println("[Server] Đã gửi danh sách " + allUsers.size() + " tài khoản cho Admin.");
                        break;
                }
                out.flush();
                }
        } catch (EOFException e) {
        // Client đóng ứng dụng đột ngột hoặc tắt máy
        System.out.println("[Server] Client đã ngắt kết nối bình thường.");
        }catch(Exception e){
            System.err.println("Lỗi xử lý Client: " + e.getMessage());
            e.printStackTrace();
        }finally{
            ClientManager.getInstance().removeClient(this);
            closeResources();
        }
    }

    private void handleBid(long auctionId,  double amount) throws Exception {
        try{
        auctionService.handlePlaceBid(authService.getCurrentUser(),auctionId,amount);
        out.writeObject("BID_SUCCESS");
        out.writeObject(amount);
        } catch (Exception e) {
            out.writeObject("BID_FAILED|" + e.getMessage());
        }
    }

    public void sendMessage(Object msg) throws IOException {
        if (out == null) return;
        synchronized (out) { // Tránh xung đột khi 2 thread cùng ghi vào 1 socket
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