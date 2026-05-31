package com.auction.server.service;

import com.auction.server.network.ClientManager;
import com.auction.common.exceptions.InvalidBidException;
import com.auction.common.models.*;
import com.auction.server.repository.AuctionDAO;
import com.auction.server.repository.BidDAO;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.concurrent.*;
import java.util.logging.Logger;

public class AuctionService {
    private final AuctionDAO auctionDAO = AuctionDAO.getInstance();
    private final BidDAO bidDAO = BidDAO.getInstance();
    private final AuctionManager auctionManager = AuctionManager.getInstance();
    private final ScheduledExecutorService scheduler = Executors.newSingleThreadScheduledExecutor();
    private static final Logger logger = Logger.getLogger(AuctionService.class.getName());

    private AuctionService() {
        startAuctionWatcher();
    }

    private void startAuctionWatcher() {
        // Mỗi 1 phút quét một lần
        scheduler.scheduleAtFixedRate(() -> {
            try {
                // Lấy các phiên đã FINISHED
                List<Auction> finishedAuctions = auctionDAO.getAuctionsByStatus(AuctionStatus.FINISHED);
                for (Auction a : finishedAuctions) {
                    // Logic: Nếu quá 30 phút kể từ lúc kết thúc
                    if (LocalDateTime.now().isAfter(a.getEndTime().plusMinutes(30))) {
                        auctionDAO.updateAuctionStatusOnly(a.getAuctionId(), "CANCELED");
                        ClientManager.getInstance().broadcast("AUCTION_STATUS_CHANGED|" + a.getAuctionId() + "|CANCELED");
                    }
                }
            } catch (Exception e) {
                e.printStackTrace();
            }
        }, 0, 1, TimeUnit.MINUTES);
    }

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
    private final Map<Long, Object> auctionLocks = new ConcurrentHashMap<>();
    private final Map<Long, Boolean> botRunnerMap = new ConcurrentHashMap<>();
    private final java.util.concurrent.ExecutorService botExecutor = java.util.concurrent.Executors.newCachedThreadPool();

    private Object getLock(long auctionId) {
        return auctionLocks.computeIfAbsent(auctionId, k -> new Object());
    }

    private static class Holder {
        private static final AuctionService INSTANCE = new AuctionService();
    }

    public static AuctionService getInstance() {
        return Holder.INSTANCE;
    }

    public void clearAutoBidsForAuction(long auctionId) {
        if (autoBidsMap.containsKey(auctionId)) {
            autoBidsMap.remove(auctionId);
            logger.info("[Auto-Bid] Đã dọn dẹp sạch bot cho phiên ID: " + auctionId);
        }
    }

    public void enableAutoBid(User user, long auctionId, double maxBid, double increment) throws Exception {
        synchronized(getLock(auctionId)) {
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

            autoBidsMap.putIfAbsent(auctionId, new CopyOnWriteArrayList<>());
            autoBidsMap.get(auctionId).removeIf(config -> config.user.getId() == user.getId());
            autoBidsMap.get(auctionId).add(new AutoBidConfig(user, maxBid, increment));

            logger.info("[Auto-Bid] Đã bật cho " + user.getUsername() + " tại phiên " + auctionId);
            triggerAutoBids(auctionId);
        }
    }

    public void cancelAutoBid(long userId, long auctionId) {
        synchronized(getLock(auctionId)) {
            List<AutoBidConfig> configs = autoBidsMap.get(auctionId);
            if (configs != null) {
                configs.removeIf(config -> config.user.getId() == userId);
                logger.info("[Auto-Bid] Đã TẮT tính năng cho user ID " + userId + " tại phiên " + auctionId);
            }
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
                logger.info("[ANTI-SNIPING] Phiên " + auction.getAuctionId() + " được cộng thêm " + Y_SECONDS + " giây! (" + (currentExtensions + 1) + "/" + MAX_EXTENSIONS + ")");
                ClientManager.getInstance().broadcast("TIME_EXTENDED|" + auction.getAuctionId() + "|" + auction.getEndTime().toString() + "|" + (currentExtensions + 1) + "|" + MAX_EXTENSIONS);
            }
        }
    }

    private boolean executeBid(User user, Auction auction, double amount, boolean isAuto) throws Exception {
        try {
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
        } catch (Exception e) {
            // 🌟 ĐÃ SỬA: Bắt TẤT CẢ lỗi (kể cả lỗi hết giờ AuctionClosedException) để trả về false, ép Bot thoát sạch sẽ.
            return false;
        }
    }

    public void handlePlaceBid(User user, long auctionId, double amount) throws Exception {
        if (user == null) throw new IllegalArgumentException("Hãy đăng nhập để đấu giá!");
        synchronized(getLock(auctionId)) {
            Auction auction = auctionDAO.getAuctionById(auctionId);
            if (auction == null) throw new Exception("Không tìm thấy phiên đấu giá!");
            LocalDateTime now = LocalDateTime.now();
            if (auction.getStatus() == AuctionStatus.OPEN && !now.isBefore(auction.getStartTime())) {
                auction.setStatus(AuctionStatus.RUNNING);
                auctionDAO.updateAuctionStatusOnly(auctionId, "RUNNING");
            }
            if (auction.getStatus() == AuctionStatus.RUNNING && now.isAfter(auction.getEndTime())) {
                // Dùng hàm chốt sổ chuẩn
                closeAuctionProperly(auction);
                throw new Exception("Phiên đấu giá đã kết thúc!");
            }
            boolean success = executeBid(user, auction, amount, false);
            if (success) {
                triggerAutoBids(auctionId);
            } else {
                throw new Exception("Mức giá không hợp lệ hoặc phiên đấu giá không trong trạng thái hoạt động!");
            }
        }
    }

    private void triggerAutoBids(long auctionId) {
        synchronized(getLock(auctionId)) {
            if (botRunnerMap.getOrDefault(auctionId, false)) {
                return;
            }
            botRunnerMap.put(auctionId, true);
        }

        botExecutor.submit(() -> {
            try {
                boolean botHasBidded = true;
                while (botHasBidded) {
                    botHasBidded = false;

                    synchronized(getLock(auctionId)) {
                        Auction auction = auctionDAO.getAuctionById(auctionId);
                        // Nếu Server phát hiện phiên đã bị Hủy, Xóa, Hoặc Quá thời gian quy định
                        if (auction == null || auction.getStatus() != AuctionStatus.RUNNING || LocalDateTime.now().isAfter(auction.getEndTime())) {
                            clearAutoBidsForAuction(auctionId);
                            break;
                        }

                        // Ép Bot tự sát và chốt phiên ngay lập tức nếu phát hiện quá giờ
                        if (LocalDateTime.now().isAfter(auction.getEndTime())) {
                            closeAuctionProperly(auction);
                            break;
                        }

                        List<AutoBidConfig> configs = autoBidsMap.get(auctionId);
                        if (configs == null || configs.isEmpty()) break;

                        AutoBidConfig successfulBot = null;
                        for (AutoBidConfig config : configs) {
                            long currentLeader = auction.getWinningBid() != null ? auction.getWinningBid().getBidderId() : -1;
                            if (config.user.getId() == currentLeader) continue;

                            double currentPrice = auction.getCurrentHighestPrice();
                            double nextBid = currentPrice + config.increment;

                            if (nextBid <= config.maxBid) {
                                boolean success = executeBid(config.user, auction, nextBid, true);
                                if (success) {
                                    successfulBot = config;
                                    botHasBidded = true;
                                    break;
                                }
                            }
                        }

                        if (successfulBot != null) {
                            configs.remove(successfulBot);
                            configs.add(successfulBot);
                        }
                    }

                    if (botHasBidded) {
                        Thread.sleep(400);
                    }
                }
            } catch (Exception e) {
                e.printStackTrace();
            } finally {
                botRunnerMap.put(auctionId, false);
            }
        });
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

    public void processUserBan(long userId) throws Exception {
        for (List<AutoBidConfig> configs : autoBidsMap.values()) {
            configs.removeIf(config -> config.user.getId() == userId);
        }
        List<Auction> sellerAuctions = auctionDAO.getAuctionsBySellerId(userId);
        for (Auction a : sellerAuctions) {
            synchronized(getLock(a.getAuctionId())) {
                if (a.getStatus() == AuctionStatus.OPEN || a.getStatus() == AuctionStatus.RUNNING || a.getStatus() == AuctionStatus.FINISHED) {
                    auctionDAO.updateAuctionStatusOnly(a.getAuctionId(), "CANCELED");
                    clearAutoBidsForAuction(a.getAuctionId());
                    ClientManager.getInstance().broadcast("ROOM_CLOSED|" + a.getAuctionId());
                }
            }
        }
        List<Auction> wonAuctions = auctionDAO.getWonAuctionsByBidderId(userId);
        for (Auction a : wonAuctions) {
            synchronized(getLock(a.getAuctionId())) {
                if (a.getStatus() == AuctionStatus.FINISHED) {
                    auctionDAO.updateAuctionStatusOnly(a.getAuctionId(), "CANCELED");
                }
            }
        }
        ClientManager.getInstance().broadcast("FORCE_LOGOUT|" + userId);
        ClientManager.getInstance().broadcast("REFRESH_AUCTIONS");
    }

    public void deleteAuction(User user, long auctionId) throws Exception {
        if (user == null) throw new IllegalArgumentException("Hãy đăng nhập để thao tác!");
        synchronized(getLock(auctionId)) {
            Auction auction = auctionDAO.getAuctionById(auctionId);
            if (auction == null) throw new Exception("Phiên đấu giá không tồn tại.");
            if (user.getRole() == Role.ADMIN) {
                logger.info("[AUCTION SERVICE] Admin xóa tối cao cho phiên: " + auctionId);
            } else if (user.getRole() == Role.SELLER && user.getId() == auction.getSellerId()) {
                if (auction.getStatus() != AuctionStatus.OPEN && auction.getStatus() != AuctionStatus.CANCELED) {
                    throw new Exception("Bạn chỉ được phép xóa phiên đấu giá khi nó đang chờ mở (OPEN) hoặc đã bị hủy (CANCELED)!");
                }
            } else {
                throw new Exception("Bạn không có quyền gỡ bỏ hoặc hủy phiên đấu giá này.");
            }
            ClientManager.getInstance().broadcast("ROOM_CLOSED|" + auctionId);
            clearAutoBidsForAuction(auctionId);
            auctionManager.deleteAuction(auctionId);
            auctionDAO.deleteAuction(auctionId);
            logger.info("[AUCTION SERVICE] Đã hoàn tất xóa phiên ID: " + auctionId);
        }
    }

    public void updateAuctionAndItem(User user, long auctionId, Item updatedItem, double newStartPrice,
                                     LocalDateTime newStartTime, LocalDateTime newEndTime) throws Exception {
        if (user == null) throw new IllegalArgumentException("Hãy đăng nhập để thao tác!");
        synchronized(getLock(auctionId)) {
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
            logger.info("[AUCTION SERVICE] Người dùng " + user.getUsername() + " đã cập nhật thành công phiên ID: " + auctionId);
        }
    }
    // Hàm chuẩn hóa việc đóng phiên và văng thông báo Pop-up
    // Hàm chuẩn hóa việc đóng phiên và văng thông báo Pop-up
    private void closeAuctionProperly(Auction auction) {
        long auctionId = auction.getAuctionId();

        // 🌟 RÚT PHÍCH CẮM: Xóa sạch toàn bộ Bot ngay lập tức trước khi Database kịp xử lý
        // Điều này hoạt động giống hệt việc bạn bấm nút cancelAutoBid cho tất cả mọi người!
        clearAutoBidsForAuction(auctionId);

        try {
            if (auction.getWinningBid() != null) {
                long winnerId = auction.getWinningBid().getBidderId();
                User winner = com.auction.server.repository.UserDAO.getInstance().getUserById(winnerId);

                if (winner != null && winner.getStatus() == UserStatus.BANNED) {
                    auctionDAO.updateAuctionStatusOnly(auctionId, "CANCELED");
                    ClientManager.getInstance().broadcast("ROOM_CLOSED|" + auctionId);
                } else {
                    auctionDAO.updateAuctionStatusOnly(auctionId, "FINISHED");
                    String winnerName = winner != null ? winner.getUsername() : "Unknown";
                    ClientManager.getInstance().broadcast("AUCTION_WINNER|" + auctionId + "|" + winnerId + "|" + winnerName + "|" + auction.getItem().getTitle());
                }
            } else {
                auctionDAO.updateAuctionStatusOnly(auctionId, "CANCELED");
                ClientManager.getInstance().broadcast("AUCTION_WINNER|" + auctionId + "|-1|NONE|" + auction.getItem().getTitle());
            }
            ClientManager.getInstance().broadcast("REFRESH_AUCTIONS");
        } catch (Exception e) {
            e.printStackTrace();
        }
    }
}