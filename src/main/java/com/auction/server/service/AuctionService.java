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

    private final Map<Long, List<AutoBidConfig>> autoBidsMap = new ConcurrentHashMap<>();

    private final Map<Long, Integer> extensionCounts = new ConcurrentHashMap<>();

    private static class Holder {
        private static final AuctionService INSTANCE = new AuctionService();
    }

    private AuctionService() {
        startRealtimeClock();
    }

    private void startRealtimeClock() {
        Thread clockThread = new Thread(() -> {
            while (true) {
                try {
                    Thread.sleep(1000); // Quét 1 giây 1 lần
                    checkAndUpdateTimeStatus();
                } catch (InterruptedException e) {
                    break;
                } catch (Exception e) {
                    // 🌟 Đã bọc lỗi: Nếu đồng hồ ngầm bị lỗi nó sẽ in ra đây chứ không chết ngầm nữa
                    System.err.println("[LỖI ĐỒNG HỒ NGẦM]: " + e.getMessage());
                }
            }
        });
        clockThread.setDaemon(true);
        clockThread.start();
        System.out.println("[AuctionService] Đã kích hoạt Đồng hồ hệ thống tự động!");
    }

    private synchronized void checkAndUpdateTimeStatus() throws Exception {
        List<Auction> runningAuctions = auctionDAO.getAllRunningAuctions();
        LocalDateTime now = LocalDateTime.now();
        boolean hasChanged = false;

        for (Auction a : runningAuctions) {
            try {
                // 1. Mở phiên khi đến giờ
                if (a.getStatus() == AuctionStatus.OPEN && !now.isBefore(a.getStartTime())) {
                    a.setStatus(AuctionStatus.RUNNING);
                    auctionDAO.updateAuctionStatusOnly(a.getAuctionId(), "RUNNING"); // 🌟 Dùng hàm updateStatusOnly cho an toàn
                    hasChanged = true;
                    System.out.println("[Server] Phiên " + a.getAuctionId() + " tự động MỞ CỬA.");
                }
                // 2. Đóng phiên khi hết giờ
                else if (a.getStatus() == AuctionStatus.RUNNING && !now.isBefore(a.getEndTime())) {
                    if (a.getWinningBid() != null) {
                        a.setStatus(AuctionStatus.FINISHED);
                        auctionDAO.updateAuctionStatusOnly(a.getAuctionId(), "FINISHED");
                        hasChanged = true;
                        try {
                            User winner = com.auction.server.repository.UserDAO.getInstance().getUserById(a.getWinningBid().getBidderId());
                            if (winner != null) {
                                ClientManager.getInstance().broadcast("AUCTION_WINNER|" + a.getAuctionId() + "|" + winner.getUsername() + " đã thắng thầu");
                            }
                        } catch(Exception ignored) {}
                    } else {
                        a.setStatus(AuctionStatus.CANCELED);
                        auctionDAO.updateAuctionStatusOnly(a.getAuctionId(), "CANCELED");
                        hasChanged = true;
                        ClientManager.getInstance().broadcast("AUCTION_NO_WINNER|" + a.getAuctionId());
                        System.out.println("[Server] Phiên " + a.getAuctionId() + " ế hàng -> Đã chuyển sang CANCELED!");
                    }
                }
            } catch (Exception e) {
                System.err.println("[LỖI XỬ LÝ PHIÊN " + a.getAuctionId() + "]: " + e.getMessage());
            }
        }

        if (hasChanged) {
            ClientManager.getInstance().broadcast("REFRESH_AUCTIONS");
        }
    }

    public static AuctionService getInstance() {
        return Holder.INSTANCE;
    }

    public synchronized void enableAutoBid(User user, long auctionId, double maxBid, double increment) throws Exception {
        Auction auction = auctionDAO.getAuctionById(auctionId);
        if (auction == null) throw new Exception("Không tìm thấy phiên đấu giá!");

        LocalDateTime now = LocalDateTime.now();
        if (auction.getStatus() == AuctionStatus.OPEN && !now.isBefore(auction.getStartTime())) {
            auction.setStatus(AuctionStatus.RUNNING);
            auctionDAO.updateAuctionStatusOnly(auctionId, "RUNNING");
        }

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

    public synchronized void processUserBan(long userId) throws Exception {
        // 1. Dùng removeIf để dọn sạch bóng Bot Zombie của User này trên mọi phiên đấu giá
        for (java.util.List<AutoBidConfig> configs : autoBidsMap.values()) {
            configs.removeIf(config -> config.user.getId() == userId);
        }

        // 2. Nếu là SELLER: Hủy toàn bộ phiên đang chờ, đang chạy, hoặc vừa xong chưa kịp thanh toán
        List<Auction> sellerAuctions = auctionDAO.getAuctionsBySellerId(userId);
        for (Auction a : sellerAuctions) {
            if (a.getStatus() == AuctionStatus.OPEN || a.getStatus() == AuctionStatus.RUNNING || a.getStatus() == AuctionStatus.FINISHED) {
                auctionDAO.updateAuctionStatusOnly(a.getAuctionId(), "CANCELED");
                // Phát loa yêu cầu đóng phòng khẩn cấp nếu có ai đang xem
                com.auction.server.network.ClientManager.getInstance().broadcast("ROOM_CLOSED|" + a.getAuctionId());
            }
        }

        // 3. Nếu là BIDDER: Hủy các đơn họ đã trúng thầu nhưng chưa thanh toán
        List<Auction> wonAuctions = auctionDAO.getWonAuctionsByBidderId(userId);
        for (Auction a : wonAuctions) {
            if (a.getStatus() == AuctionStatus.FINISHED) {
                auctionDAO.updateAuctionStatusOnly(a.getAuctionId(), "CANCELED");
            }
        }

        // 4. Phát lệnh truy nã: Đá văng tài khoản này khỏi hệ thống ngay lập tức
        com.auction.server.network.ClientManager.getInstance().broadcast("FORCE_LOGOUT|" + userId);

        // Cập nhật lại toàn bộ bảng cho những người còn lại
        com.auction.server.network.ClientManager.getInstance().broadcast("REFRESH_AUCTIONS");
    }

    public synchronized void cancelAutoBid(long userId, long auctionId) {
        List<AutoBidConfig> configs = autoBidsMap.get(auctionId);
        if (configs != null) {
            configs.removeIf(config -> config.user.getId() == userId);
            System.out.println("[Auto-Bid] Đã TẮT tính năng cho user ID " + userId + " tại phiên " + auctionId);
        }
    }

    public synchronized void handlePlaceBid(User user, long auctionId, double amount) throws Exception {
        if (user == null) throw new IllegalArgumentException("Hãy đăng nhập để đấu giá!");

        Auction auction = auctionDAO.getAuctionById(auctionId);
        if (auction == null) throw new Exception("Không tìm thấy phiên đấu giá!");

        LocalDateTime now = LocalDateTime.now();
        if (auction.getStatus() == AuctionStatus.OPEN && !now.isBefore(auction.getStartTime())) {
            auction.setStatus(AuctionStatus.RUNNING);
            auctionDAO.updateAuctionStatusOnly(auctionId, "RUNNING");
        }
        if (auction.getStatus() == AuctionStatus.RUNNING && now.isAfter(auction.getEndTime())) {
            if (auction.getWinningBid() != null) auctionDAO.updateAuctionStatusOnly(auctionId, "FINISHED");
            else auctionDAO.updateAuctionStatusOnly(auctionId, "CANCELED");

            ClientManager.getInstance().broadcast("REFRESH_AUCTIONS");
            throw new Exception("Phiên đấu giá đã kết thúc!");
        }

        long X_SECONDS = 10;
        long Y_SECONDS = 30;
        int MAX_EXTENSIONS = 2;

        java.time.Duration timeRemaining = java.time.Duration.between(now, auction.getEndTime());
        if (timeRemaining.getSeconds() > 0 && timeRemaining.getSeconds() <= X_SECONDS) {

            int currentExtensions = extensionCounts.getOrDefault(auctionId, 0);

            if (currentExtensions < MAX_EXTENSIONS) {
                auction.setEndTime(auction.getEndTime().plusSeconds(Y_SECONDS));
                auctionDAO.updateAuction(auction);

                extensionCounts.put(auctionId, currentExtensions + 1);

                System.out.println("[ANTI-SNIPING] Phiên " + auctionId + " được cộng thêm " + Y_SECONDS + " giây! (" + (currentExtensions + 1) + "/" + MAX_EXTENSIONS + ")");
                ClientManager.getInstance().broadcast("TIME_EXTENDED|" + auctionId + "|" + auction.getEndTime().toString() + "|" + (currentExtensions + 1) + "|" + MAX_EXTENSIONS);
            }
        }

        boolean success = auction.placeBid(user.getId(), amount);

        if (success) {
            BidTransaction bid = new BidTransaction(user.getId(), amount);
            bidDAO.insertBid(auctionId, bid);
            auctionDAO.updateAuction(auction);
            String serverTime = java.time.LocalTime.now().format(java.time.format.DateTimeFormatter.ofPattern("HH:mm:ss"));
            ClientManager.getInstance().broadcast("UPDATE_PRICE|" + auctionId + "|" + amount + "|" + user.getUsername());
            triggerAutoBids(auctionId);
        } else {
            throw new Exception("Mức giá không hợp lệ hoặc phiên đấu giá không trong trạng thái hoạt động!");
        }
    }

    private synchronized void triggerAutoBids(long auctionId) throws Exception {
        Auction auction = auctionDAO.getAuctionById(auctionId);
        if (auction == null) return;

        List<AutoBidConfig> configs = autoBidsMap.get(auctionId);
        if (configs == null || configs.isEmpty()) return;

        boolean botHasBidded = true;
        while (botHasBidded) {
            botHasBidded = false;

            for (AutoBidConfig config : configs) {
                // 1. Cập nhật người dẫn đầu và giá hiện tại NGAY TRONG vòng lặp để bot bắt sóng kịp thời
                long currentLeader = auction.getWinningBid() != null ? auction.getWinningBid().getBidderId() : -1;

                // Nếu bản thân đang là người dẫn đầu thì nhường quyền cho bot khác
                if (config.user.getId() == currentLeader) continue;

                double currentPrice = auction.getCurrentHighestPrice();
                double nextBid = currentPrice + config.increment;

                if (nextBid <= config.maxBid) {
                    boolean success = auction.placeBid(config.user.getId(), nextBid);
                    if (success) {
                        BidTransaction bid = new BidTransaction(config.user.getId(), nextBid);
                        bidDAO.insertBid(auctionId, bid);
                        auctionDAO.updateAuction(auction);
                        String serverTime = java.time.LocalTime.now().format(java.time.format.DateTimeFormatter.ofPattern("HH:mm:ss"));
                        com.auction.server.network.ClientManager.getInstance().broadcast("UPDATE_PRICE|" + auctionId + "|" + nextBid + "|" + config.user.getUsername() + " [Auto]");

                        botHasBidded = true;
                    }
                }
            }
        }
    }

    public void createNewAuction(User user, Item item, double startPrice, LocalDateTime startTime, LocalDateTime endTime) throws Exception {
        if (user == null) throw new IllegalArgumentException("Hãy đăng nhập để đấu giá!");
        if (user.getRole() != Role.SELLER && user.getRole() != Role.ADMIN)
            throw new Exception("Chỉ người bán hoặc Admin mới có quyền tạo phiên đấu giá.");
        Auction auction = new Auction(item, user.getId(), item.getItemId(), startPrice, startTime, endTime);
        auctionDAO.createAuction(auction, item);
        auctionManager.startAuction(auction.getAuctionId());
    }

    // 🌟 ĐÃ XÓA HÀM synchronizeAuctionStatuses GÂY XUNG ĐỘT Ở ĐÂY

    public List<Auction> getAllRunningAuctions() throws Exception {
        return auctionDAO.getAllRunningAuctions();
    }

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
        com.auction.server.network.ClientManager.getInstance().broadcast("REFRESH_AUCTIONS");
    }

    public List<BidTransaction> getBidAuctionHistory(long auctionId) throws Exception {
        return bidDAO.getBidsByAuction(auctionId);
    }

    public synchronized void deleteAuction(User user, long auctionId) throws Exception {
        if (user == null) throw new IllegalArgumentException("Hãy đăng nhập để thao tác!");

        Auction auction = auctionDAO.getAuctionById(auctionId);
        if (auction == null) throw new Exception("Phiên đấu giá không tồn tại.");

        if (user.getRole() == Role.ADMIN) {
            System.out.println("[SERVICE] Admin đang thực thi quyền xóa tối cao cho phiên: " + auctionId);
        } else if (user.getRole() == Role.SELLER && user.getId() == auction.getSellerId()) {
            if (auction.getStatus() != AuctionStatus.OPEN && auction.getStatus() != AuctionStatus.CANCELED) {
                throw new Exception("Bạn chỉ được phép xóa phiên đấu giá khi nó đang chờ mở (OPEN) hoặc đã bị hủy (CANCELED)!");
            }
        } else {
            throw new Exception("Bạn không có quyền gỡ bỏ hoặc hủy phiên đấu giá này.");
        }

        // 🌟 1. Đuổi tất cả người dùng đang xem phòng này ra ngoài
        com.auction.server.network.ClientManager.getInstance().broadcast("ROOM_CLOSED|" + auctionId);

        // 🌟 2. Xóa sạch thiết lập Auto-bid của phiên này trên RAM Server
        autoBidsMap.remove(auctionId);

        // 3. Tiến hành xóa khỏi Database
        auctionManager.deleteAuction(auctionId);
        auctionDAO.deleteAuction(auctionId);
        System.out.println("[SERVICE] Đã hoàn tất xóa phiên ID: " + auctionId);
    }

    public synchronized void updateAuctionAndItem(User user, long auctionId, Item updatedItem, double newStartPrice,
                                                  LocalDateTime newStartTime, LocalDateTime newEndTime) throws Exception {
        if (user == null) throw new IllegalArgumentException("Hãy đăng nhập để thao tác!");

        Auction auction = auctionDAO.getAuctionById(auctionId);
        if (auction == null) throw new Exception("Không tìm thấy phiên đấu giá.");

        if (user.getRole() == Role.ADMIN) {
            throw new Exception("Quản trị viên (Admin) không có quyền chỉnh sửa thông tin sản phẩm!");
        }

        if (auction.getSellerId() != user.getId()) {
            throw new Exception("Bạn không có quyền chỉnh sửa thông tin sản phẩm này!");
        }

        if (auction.getStatus() != AuctionStatus.OPEN) {
            throw new Exception("Chỉ được phép sửa thông tin khi phiên đấu giá đang chờ mở (OPEN)!");
        }

        auction.setItem(updatedItem);
        auction.setStartPrice(newStartPrice);
        auction.setCurrentHighestPrice(newStartPrice);
        auction.setStartTime(newStartTime);
        auction.setEndTime(newEndTime);

        auctionDAO.updateFullAuctionDetails(auction);
        System.out.println("[SERVICE] Người dùng " + user.getUsername() + " đã cập nhật thành công phiên ID: " + auctionId);
    }
}