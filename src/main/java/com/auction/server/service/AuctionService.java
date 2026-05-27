package com.auction.server.service;
import com.auction.server.network.ClientManager;
import com.auction.common.exceptions.InvalidBidException;
import com.auction.common.models.*;
import com.auction.server.repository.AuctionDAO;
import com.auction.server.repository.BidDAO;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

public class AuctionService {
    private final AuctionDAO auctionDAO = AuctionDAO.getInstance();
    private final BidDAO bidDAO = BidDAO.getInstance();
    private final AuctionManager auctionManager = AuctionManager.getInstance();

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

    // SỬA LỖI 1: Sử dụng CopyOnWriteArrayList để chống xung đột khi duyệt mảng và giữ đúng thứ tự A-B-C
    private final Map<Long, List<AutoBidConfig>> autoBidsMap = new ConcurrentHashMap<>();
    private final Map<Long, Integer> extensionCounts = new ConcurrentHashMap<>();

    private static class Holder {
        private static final AuctionService INSTANCE = new AuctionService();
    }
    private AuctionService() {}
    public static AuctionService getInstance() {
        return Holder.INSTANCE;
    }

    // THÊM MỚI: Hàm dọn dẹp Auto-bid để gọi từ AuctionManager khi kết thúc phiên
    public synchronized void clearAutoBidsForAuction(long auctionId) {
        if (autoBidsMap.containsKey(auctionId)) {
            autoBidsMap.remove(auctionId);
            System.out.println("[Auto-Bid] Đã dọn dẹp sạch bot cho phiên ID: " + auctionId);
        }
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

        // Khởi tạo CopyOnWriteArrayList nếu chưa có
        autoBidsMap.putIfAbsent(auctionId, new CopyOnWriteArrayList<>());

        // Remove trước nếu đã tồn tại để tránh trùng lặp
        autoBidsMap.get(auctionId).removeIf(config -> config.user.getId() == user.getId());
        // Thêm vào MẶC ĐỊNH SẼ ĐỨNG Ở CUỐI HÀNG ĐỢI (Đảm bảo logic tắt bật lại thì xuống bét)
        autoBidsMap.get(auctionId).add(new AutoBidConfig(user, maxBid, increment));

        System.out.println("[Auto-Bid] Đã bật cho " + user.getUsername() + " tại phiên " + auctionId);
        triggerAutoBids(auctionId);
    }

    public synchronized void processUserBan(long userId) throws Exception {
        for (List<AutoBidConfig> configs : autoBidsMap.values()) {
            configs.removeIf(config -> config.user.getId() == userId);
        }
        List<Auction> sellerAuctions = auctionDAO.getAuctionsBySellerId(userId);
        for (Auction a : sellerAuctions) {
            if (a.getStatus() == AuctionStatus.OPEN || a.getStatus() == AuctionStatus.RUNNING || a.getStatus() == AuctionStatus.FINISHED) {
                auctionDAO.updateAuctionStatusOnly(a.getAuctionId(), "CANCELED");
                clearAutoBidsForAuction(a.getAuctionId()); // Dọn dẹp bot
                ClientManager.getInstance().broadcast("ROOM_CLOSED|" + a.getAuctionId());
            }
        }
        List<Auction> wonAuctions = auctionDAO.getWonAuctionsByBidderId(userId);
        for (Auction a : wonAuctions) {
            if (a.getStatus() == AuctionStatus.FINISHED) {
                auctionDAO.updateAuctionStatusOnly(a.getAuctionId(), "CANCELED");
            }
        }
        ClientManager.getInstance().broadcast("FORCE_LOGOUT|" + userId);
        ClientManager.getInstance().broadcast("REFRESH_AUCTIONS");
    }

    public synchronized void cancelAutoBid(long userId, long auctionId) {
        List<AutoBidConfig> configs = autoBidsMap.get(auctionId);
        if (configs != null) {
            configs.removeIf(config -> config.user.getId() == userId);
            System.out.println("[Auto-Bid] Đã TẮT tính năng cho user ID " + userId + " tại phiên " + auctionId);
        }
    }

    private void applyAntiSniping(Auction auction) throws Exception {
        long X_SECONDS = 10;
        long Y_SECONDS = 30;
        int MAX_EXTENSIONS = 3;
        LocalDateTime now = LocalDateTime.now();
        java.time.Duration timeRemaining = java.time.Duration.between(now, auction.getEndTime());
        if (timeRemaining.getSeconds() > 0 && timeRemaining.getSeconds() <= X_SECONDS) {
            int currentExtensions = extensionCounts.getOrDefault(auction.getAuctionId(), 0);
            if (currentExtensions < MAX_EXTENSIONS) {
                auction.setEndTime(auction.getEndTime().plusSeconds(Y_SECONDS));
                extensionCounts.put(auction.getAuctionId(), currentExtensions + 1);
                System.out.println("[ANTI-SNIPING] Phiên " + auction.getAuctionId() + " được cộng thêm " + Y_SECONDS + " giây! (" + (currentExtensions + 1) + "/" + MAX_EXTENSIONS + ")");
                ClientManager.getInstance().broadcast("TIME_EXTENDED|" + auction.getAuctionId() + "|" + auction.getEndTime().toString() + "|" + (currentExtensions + 1) + "|" + MAX_EXTENSIONS);
            }
        }
    }

    private boolean executeBid(User user, Auction auction, double amount, boolean isAuto) throws Exception {
        boolean success = auction.placeBid(user.getId(), amount);
        if (success) {
            applyAntiSniping(auction);
            BidTransaction bid = new BidTransaction(user.getId(), amount);
            bidDAO.insertBid(auction.getAuctionId(), bid);
            auctionDAO.updateAuction(auction);
            String displayName = user.getUsername() + (isAuto ? " [Auto]" : "");
            ClientManager.getInstance().broadcast("UPDATE_PRICE|" + auction.getAuctionId() + "|" + amount + "|" + displayName);
            return true;
        }
        return false;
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
            clearAutoBidsForAuction(auctionId); // KẾT THÚC THÌ XÓA BOT
            ClientManager.getInstance().broadcast("REFRESH_AUCTIONS");
            throw new Exception("Phiên đấu giá đã kết thúc!");
        }
        boolean success = executeBid(user, auction, amount, false);
        if (success) {
            triggerAutoBids(auctionId);
        } else {
            throw new Exception("Mức giá không hợp lệ hoặc phiên đấu giá không trong trạng thái hoạt động!");
        }
    }

    private synchronized void triggerAutoBids(long auctionId) throws Exception {
        Auction auction = auctionDAO.getAuctionById(auctionId);
        if (auction == null || auction.getStatus() != AuctionStatus.RUNNING) {
            clearAutoBidsForAuction(auctionId);
            return;
        }

        List<AutoBidConfig> configs = autoBidsMap.get(auctionId);
        if (configs == null || configs.isEmpty()) return;

        boolean botHasBidded = true;
        // Vòng lặp đua giá giữa các bot với nhau
        while (botHasBidded) {
            botHasBidded = false;
            for (AutoBidConfig config : configs) {
                // Kiểm tra lại trạng thái để tránh đâm ngang khi phiên vừa hết giờ
                if (auction.getStatus() != AuctionStatus.RUNNING) {
                    clearAutoBidsForAuction(auctionId);
                    return;
                }

                long currentLeader = auction.getWinningBid() != null ? auction.getWinningBid().getBidderId() : -1;
                if (config.user.getId() == currentLeader) continue;

                double currentPrice = auction.getCurrentHighestPrice();
                double nextBid = currentPrice + config.increment;

                if (nextBid <= config.maxBid) {
                    boolean success = executeBid(config.user, auction, nextBid, true);
                    if (success) {
                        botHasBidded = true; // Có người đặt thành công thì vòng lặp xét lại mảng từ đầu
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

    public List<Auction> getAllRunningAuctions() throws Exception { return auctionDAO.getAllRunningAuctions(); }
    public List<Auction> getAuctionsByStatus(AuctionStatus status) throws Exception { return auctionDAO.getAuctionsByStatus(status); }
    public List<Auction> getAllAuctions() throws Exception { return auctionDAO.getAllAuctions(); }
    public List<Auction> getAuctionsBySeller(long sellerId) throws Exception { return auctionDAO.getAuctionsBySellerId(sellerId); }
    public List<Auction> getWonAuctions(long bidderId) throws Exception { return auctionDAO.getWonAuctionsByBidderId(bidderId); }

    public void updateAuctionStatusOnly(long auctionId, String newStatus) throws Exception {
        auctionDAO.updateAuctionStatusOnly(auctionId, newStatus);
        ClientManager.getInstance().broadcast("REFRESH_AUCTIONS");
    }

    public List<BidTransaction> getBidAuctionHistory(long auctionId) throws Exception {
        return bidDAO.getBidsByAuction(auctionId);
    }

    public synchronized void deleteAuction(User user, long auctionId) throws Exception {
        if (user == null) throw new IllegalArgumentException("Hãy đăng nhập để thao tác!");
        Auction auction = auctionDAO.getAuctionById(auctionId);
        if (auction == null) throw new Exception("Phiên đấu giá không tồn tại.");
        if (user.getRole() == Role.ADMIN) {
            System.out.println("[SERVICE] Admin xóa tối cao cho phiên: " + auctionId);
        } else if (user.getRole() == Role.SELLER && user.getId() == auction.getSellerId()) {
            if (auction.getStatus() != AuctionStatus.OPEN && auction.getStatus() != AuctionStatus.CANCELED) {
                throw new Exception("Bạn chỉ được phép xóa phiên đấu giá khi nó đang chờ mở (OPEN) hoặc đã bị hủy (CANCELED)!");
            }
        } else {
            throw new Exception("Bạn không có quyền gỡ bỏ hoặc hủy phiên đấu giá này.");
        }
        ClientManager.getInstance().broadcast("ROOM_CLOSED|" + auctionId);
        clearAutoBidsForAuction(auctionId); // KẾT THÚC THÌ XÓA BOT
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
        LocalDateTime now = LocalDateTime.now();
        if (auction.getStatus() != AuctionStatus.OPEN || (auction.getStartTime() != null && now.isAfter(auction.getStartTime()))) {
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