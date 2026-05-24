package com.auction.server.service;

import com.auction.server.network.ClientManager;
import com.auction.common.exceptions.InvalidBidException;
import com.auction.common.models.*;
import com.auction.server.repository.AuctionDAO;
import com.auction.server.repository.BidDAO;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public class AuctionService {
    private final AuctionDAO auctionDAO = AuctionDAO.getInstance();
    private final BidDAO bidDAO = BidDAO.getInstance();
    private final AuctionManager auctionManager = AuctionManager.getInstance();

    // ======= BỘ NHỚ LƯU TRỮ AUTO-BID =======
    private static class AutoBidConfig {
        User user;
        double maxBid;
        double increment;

        public AutoBidConfig(User user, double maxBid, double increment) {
            this.user = user;
            this.maxBid = maxBid;
            this.increment = increment;
        }
    }

    // Map lưu danh sách Auto-Bid theo từng Auction ID
    private final Map<Long, List<AutoBidConfig>> autoBidsMap = new ConcurrentHashMap<>();
    // =========================================

    private static class Holder {
        private static final AuctionService INSTANCE = new AuctionService();
    }

    private AuctionService() {
    }

    public static AuctionService getInstance() {
        return Holder.INSTANCE;
    }


    /**
     * BẬT TÍNH NĂNG AUTO-BID CHO NGƯỜI DÙNG
     */
    public synchronized void enableAutoBid(User user, long auctionId, double maxBid, double increment)
            throws Exception {
        Auction auction = auctionDAO.getAuctionById(auctionId);
        if (auction == null)
            throw new Exception("Không tìm thấy phiên đấu giá!");

        // ==========================================
        // TỰ ĐỘNG CẬP NHẬT TRẠNG THÁI CHO AUTO-BID
        // ==========================================
        LocalDateTime now = LocalDateTime.now();
        if (auction.getStatus() == AuctionStatus.OPEN && !now.isBefore(auction.getStartTime())) {
            auction.setStatus(AuctionStatus.RUNNING);
            auctionDAO.updateAuction(auction);
        }
        // ==========================================

        if (auction.getStatus() != AuctionStatus.RUNNING) {
            throw new Exception("Phiên đấu giá không hợp lệ hoặc chưa chạy.");
        }
        if (maxBid <= auction.getCurrentHighestPrice()) {
            throw new Exception("Giá Max phải lớn hơn giá hiện tại!");
        }

        autoBidsMap.putIfAbsent(auctionId, new ArrayList<>());
        autoBidsMap.get(auctionId).removeIf(config -> config.user.getId() == user.getId());
        autoBidsMap.get(auctionId).add(new AutoBidConfig(user, maxBid, increment));

        System.out.println("[Auto-Bid] Đã bật cho " + user.getUsername() + " tại phiên " + auctionId);
        triggerAutoBids(auctionId);
    }

    public synchronized void cancelAutoBid(long userId, long auctionId) {
        List<AutoBidConfig> configs = autoBidsMap.get(auctionId);
        if (configs != null) {
            // Xóa cấu hình của User này ra khỏi danh sách Bot đang chực chờ
            configs.removeIf(config -> config.user.getId() == userId);
            System.out.println("[Auto-Bid] Đã TẮT tính năng cho user ID " + userId + " tại phiên " + auctionId);
        }
    }

    /**
     * XỬ LÝ TRẢ GIÁ & KÍCH HOẠT ĐỌ GIÁ TỰ ĐỘNG
     */
    public synchronized void handlePlaceBid(User user, long auctionId, double amount) throws Exception {
        if (user == null) {
            throw new IllegalArgumentException("Hãy đăng nhập để đấu giá!");
        }

        Auction auction = auctionDAO.getAuctionById(auctionId);
        if (auction == null)
            throw new Exception("Không tìm thấy phiên đấu giá!");

        // ==========================================
        // TỰ ĐỘNG CẬP NHẬT TRẠNG THÁI
        // ==========================================
        LocalDateTime now = LocalDateTime.now();
        if (auction.getStatus() == AuctionStatus.OPEN && !now.isBefore(auction.getStartTime())) {
            auction.setStatus(AuctionStatus.RUNNING);
            auctionDAO.updateAuction(auction); // Cập nhật DB âm thầm ngay lập tức
        }
        if (auction.getStatus() == AuctionStatus.RUNNING && now.isAfter(auction.getEndTime())) {
            auction.endAuction();
            auctionDAO.updateAuction(auction);
            throw new Exception("Phiên đấu giá đã kết thúc!");
        }
        // ==========================================
        long X_SECONDS = 30; // Ngưỡng 30 giây cuối
        long Y_SECONDS = 60; // Gia hạn thêm 60 giây

        java.time.Duration timeRemaining = java.time.Duration.between(now, auction.getEndTime());
        if (timeRemaining.getSeconds() > 0 && timeRemaining.getSeconds() <= X_SECONDS) {
            auction.setEndTime(auction.getEndTime().plusSeconds(Y_SECONDS));
            auctionDAO.updateAuction(auction); // Cập nhật giờ mới xuống DB

            System.out.println("[ANTI-SNIPING] Phiên " + auctionId + " được cộng thêm " + Y_SECONDS + " giây!");

            // Phát thanh cho toàn bộ giao diện của khách hàng biết để lùi đồng hồ
            com.auction.server.network.ClientManager.getInstance().broadcast("TIME_EXTENDED|" + auctionId + "|" + auction.getEndTime().toString());
        }
        if (user.getId() == auction.getSellerId()) {
            throw new InvalidBidException("Bạn không thể tự đấu giá trên mặt hàng của mình.");
        }

        boolean success = auction.placeBid(user.getId(), amount);

        if (success) {
            BidTransaction bid = new BidTransaction(user.getId(), amount);
            bidDAO.insertBid(auctionId, bid);
            auctionDAO.updateAuction(auction);

            // 🌟 ĐÃ KHỬ CONFLICT: Chuẩn hóa về getUsername() theo origin/dev
            ClientManager.getInstance().broadcast("UPDATE_PRICE|" + auctionId + "|" + amount + "|" + user.getUsername());

            triggerAutoBids(auctionId);
        } else {
            throw new Exception("Mức giá không hợp lệ hoặc phiên đấu giá không trong trạng thái hoạt động!");
        }
    }

    /**
     * LOGIC CÁC BOT TỰ ĐỘNG ĐỌ GIÁ NHAU VÒNG LẶP
     */
    private synchronized void triggerAutoBids(long auctionId) throws Exception {
        Auction auction = auctionDAO.getAuctionById(auctionId);
        if (auction == null)
            return;

        List<AutoBidConfig> configs = autoBidsMap.get(auctionId);
        if (configs == null || configs.isEmpty())
            return;

        boolean botHasBidded = true;

        // Vòng lặp cho đến khi không có bot nào đủ sức trả giá cao hơn nữa
        while (botHasBidded) {
            botHasBidded = false;
            long currentLeader = auction.getWinningBid() != null ? auction.getWinningBid().getBidderId() : -1;
            double currentPrice = auction.getCurrentHighestPrice();

            for (AutoBidConfig config : configs) {
                if (config.user.getId() == currentLeader)
                    continue; // Đang dẫn đầu thì thôi không tự đấu chính mình

                double nextBid = currentPrice + config.increment;

                // Nếu giá tiếp theo vẫn nằm trong ngưỡng túi tiền cho phép (Max)
                if (nextBid <= config.maxBid) {
                    boolean success = auction.placeBid(config.user.getId(), nextBid);
                    if (success) {
                        BidTransaction bid = new BidTransaction(config.user.getId(), nextBid);
                        bidDAO.insertBid(auctionId, bid);
                        auctionDAO.updateAuction(auction);

                        // 🌟 ĐÃ KHỬ CONFLICT: Chuẩn hóa về getUsername()
                        ClientManager.getInstance().broadcast("UPDATE_PRICE|" + auctionId + "|" + nextBid + "|" + config.user.getUsername() + " [Auto]");

                        botHasBidded = true;
                        break; // Có bot vừa đặt giá -> Break để quay lại đầu vòng while
                    }
                }
            }
        }
    }

    public void createNewAuction(User user, Item item, double startPrice, LocalDateTime startTime,
                                 LocalDateTime endTime) throws Exception {
        if (user == null)
            throw new IllegalArgumentException("Hãy đăng nhập để đấu giá!");
        if (user.getRole() != Role.SELLER && user.getRole() != Role.ADMIN)
            throw new Exception("Chỉ người bán hoặc Admin mới có quyền tạo phiên đấu giá.");
        Auction auction = new Auction(item, user.getId(), item.getItemId(), startPrice, startTime, endTime);
        auctionDAO.createAuction(auction, item);
        auctionManager.startAuction(auction.getAuctionId());
    }

    public List<Auction> getAllRunningAuctions() throws Exception {
        List<Auction> auctions = auctionDAO.getAllRunningAuctions();
        LocalDateTime now = LocalDateTime.now();
        for (Auction a : auctions) {
            boolean needsUpdate = false;
            if (a.getStatus() == AuctionStatus.OPEN && now.isAfter(a.getStartTime())) {
                a.setStatus(AuctionStatus.RUNNING);
                needsUpdate = true;
            }
            if (now.isAfter(a.getEndTime()) && (a.getStatus() == AuctionStatus.OPEN || a.getStatus() == AuctionStatus.RUNNING)) {
                a.endAuction(); // Đổi trạng thái thành FINISHED
                needsUpdate = true;

                // === BỔ SUNG: XÁC ĐỊNH NGƯỜI THẮNG VÀ BÁO CÁO ===
                if (a.getWinningBid() != null) {
                    long winnerId = a.getWinningBid().getBidderId();
                    try {
                        User winner = com.auction.server.repository.UserDAO.getInstance().getUserById(winnerId);
                        if (winner != null) {
                            // Chuẩn hóa hàm thành getUsername() tránh crash hệ thống
                            String msg = "AUCTION_WINNER|" + a.getAuctionId() + "|" + winner.getUsername() + " đã thắng thầu với giá " + a.getCurrentHighestPrice();
                            com.auction.server.network.ClientManager.getInstance().broadcast(msg);
                            System.out.println("[AUCTION] Phiên " + a.getAuctionId() + " kết thúc. Người thắng: " + winner.getUsername());
                        }
                    } catch (Exception e) {
                        e.printStackTrace();
                    }
                } else {
                    com.auction.server.network.ClientManager.getInstance().broadcast("AUCTION_NO_WINNER|" + a.getAuctionId());
                    System.out.println("[AUCTION] Phiên " + a.getAuctionId() + " kết thúc. Ế hàng!");
                }
                // =================================================
            }
            if (needsUpdate) {
                try {
                    auctionDAO.updateAuction(a);
                } catch (Exception e) {
                }
            }
        }
        return auctions;
    }

    // 🌟 ĐÃ HÒA TRỘN TOÀN BỘ CÁC HÀM NGHIỆP VỤ CỦA CẢ 2 PHÂN NHÁNH RÁC:
    public List<Auction> getAuctionsByStatus(AuctionStatus status) throws Exception {
        return auctionDAO.getAuctionsByStatus(status);
    }

    public List<Auction> getAllAuctions() throws Exception {
        return auctionDAO.getAllAuctions();
    }

    public List<Auction> getAuctionsBySeller(long sellerId) throws Exception {
        return auctionDAO.getAuctionsBySellerId(sellerId);
    }

    public List<Auction> getWonAuctions(long bidderId) throws Exception {
        return auctionDAO.getWonAuctionsByBidderId(bidderId);
    }

    public void updateAuctionStatusOnly(long auctionId, String newStatus) throws Exception {
        auctionDAO.updateAuctionStatusOnly(auctionId, newStatus);
    }

    public List<BidTransaction> getBidAuctionHistory(long auctionId) throws Exception {
        return bidDAO.getBidsByAuction(auctionId);
    }

    /**
     * TÍNH NĂNG: SELLER XÓA PHIÊN & SẢN PHẨM
     */
    public synchronized void deleteAuction(User user, long auctionId) throws Exception {
        if (user == null)
            throw new IllegalArgumentException("Hãy đăng nhập để thao tác!");

        Auction auction = auctionDAO.getAuctionById(auctionId);
        if (auction == null)
            throw new Exception("Phiên đấu giá không tồn tại.");

        // Kiểm tra quyền: Phải là Admin HOẶC chính là Seller tạo ra phiên đó
        if (user.getRole() != Role.ADMIN && user.getId() != auction.getSellerId()) {
            throw new Exception("Bạn không có quyền gỡ bỏ hoặc hủy phiên đấu giá này.");
        }

        // Kiểm tra điều kiện: Chỉ được xóa phòng đang ở trạng thái chuẩn bị (OPEN) hoặc đã hủy (CANCELLED)
        if (auction.getStatus() != AuctionStatus.OPEN && auction.getStatus() != AuctionStatus.CANCELLED) {
            throw new Exception("Không thể xóa phiên đấu giá đang trong tiến trình (RUNNING) hoặc đã kết thúc!");
        }

        // Thực hiện gộp chung 2 cơ chế xử lý:
        auctionManager.deleteAuction(auctionId);  // Ngắt tiến trình Thread chạy ngầm trên RAM Server

        System.out.println("[SERVICE] Người dùng " + user.getUsername() + " đã xóa hoàn toàn phiên ID: " + auctionId);
    }
    /**
     * TÍNH NĂNG: SELLER SỬA SẢN PHẨM (Hồi sinh CANCELLED -> OPEN)
     */
    public synchronized void updateAuctionAndItem(User user, long auctionId, Item updatedItem, double newStartPrice,
                                                  LocalDateTime newStartTime, LocalDateTime newEndTime) throws Exception {
        if (user == null)
            throw new IllegalArgumentException("Hãy đăng nhập để thao tác!");

        Auction auction = auctionDAO.getAuctionById(auctionId);
        if (auction == null)
            throw new Exception("Không tìm thấy phiên đấu giá.");

        // Chỉ chủ phòng hoặc Admin mới được cấu hình sửa đổi
        if (user.getRole() != Role.ADMIN && auction.getSellerId() != user.getId()) {
            throw new Exception("Bạn không có quyền chỉnh sửa thông tin sản phẩm này!");
        }

        if (auction.getStatus() != AuctionStatus.OPEN && auction.getStatus() != AuctionStatus.CANCELLED) {
            throw new Exception("Không thể sửa sản phẩm đang ĐẤU GIÁ (RUNNING) hoặc ĐÃ KẾT THÚC!");
        }

        // Cập nhật thông tin Item mới trực tiếp vào thực thể Auction hiện tại trên RAM
        auction.setItem(updatedItem);
        auction.setStartPrice(newStartPrice);
        auction.setCurrentHighestPrice(newStartPrice); // Đặt lại giá hiện tại bằng mức giá khởi điểm mới
        auction.setStartTime(newStartTime);
        auction.setEndTime(newEndTime);

        // Hồi sinh phòng đấu giá nếu trước đó nó ở trạng thái bị hủy
        if (auction.getStatus() == AuctionStatus.CANCELLED) {
            auction.setStatus(AuctionStatus.OPEN);
        }

        // Đẩy đối tượng Auction xuống DB, hàm updateAuction của DAO sẽ tự ép Item thành chuỗi JSON extra_info
        auctionDAO.updateAuction(auction);
        System.out.println("[SERVICE] Người dùng " + user.getUsername() + " đã cập nhật thành công phiên ID: " + auctionId);
    }
}