package com.auction.server.service;

import com.auction.common.models.Auction;
import com.auction.common.models.AuctionStatus;
import com.auction.server.network.ClientManager;
import com.auction.server.repository.AuctionDAO;
import com.auction.server.repository.BidDAO;

import java.time.LocalDateTime;
import java.util.List;
import java.util.logging.Logger;

public class AuctionManager {
    private static final AuctionDAO auctionDAO = AuctionDAO.getInstance();
    private static final Logger logger = Logger.getLogger(AuctionManager.class.getName());
    private static final java.util.concurrent.ScheduledExecutorService scheduler = java.util.concurrent.Executors.newScheduledThreadPool(5);

    private static class Holder {
        private static final AuctionManager INSTANCE = new AuctionManager();
    }

    public static AuctionManager getInstance() {
        return Holder.INSTANCE;
    }

    public void initialize() {
        System.out.println("[AuctionManager] Đang khởi tạo và nạp các phiên đấu giá...");
        loadPendingAuctions();
    }

    public void startAuction(long auctionId) throws Exception {
        Auction auction = auctionDAO.getAuctionById(auctionId);
        if (auction == null) {
            throw new Exception("Không tìm thấy phiên đấu giá để bắt đầu!");
        }
        auction.startAuction();
        auctionDAO.updateAuction(auction);
        System.out.println("[AuctionManager] Đã bắt đầu phiên: " + auctionId);
        ClientManager.getInstance().broadcast("REFRESH_AUCTIONS");
    }

    public void loadPendingAuctions() {
        try {
            List<Auction> activeAuctions = auctionDAO.getAllRunningAuctions();
            for (Auction a : activeAuctions) {
                if (a.getStatus() == AuctionStatus.OPEN) {
                    if (!LocalDateTime.now().isBefore(a.getStartTime())) {
                        a.startAuction();
                        a.setStatus(AuctionStatus.RUNNING);
                        auctionDAO.updateAuctionStatusOnly(a.getAuctionId(), "RUNNING");
                        ClientManager.getInstance().broadcast("REFRESH_AUCTIONS");
                        System.out.println("[Auto-Worker] Phiên " + a.getAuctionId() + " đã tự động MỞ CỬA.");
                    }
                }
                else if ( a.getStatus() == AuctionStatus.RUNNING) {
                    if (a.getEndTime().isBefore(LocalDateTime.now())) {
                        a.endAuction(); // Tạm set thành FINISHED
                        long winnerId = -1;
                        String winnerName = "";

                        // Kiểm tra người thắng
                        if (a.getWinningBid() != null) {
                            try {
                                winnerId = a.getWinningBid().getBidderId();
                                com.auction.common.models.User winner = com.auction.server.repository.UserDAO.getInstance().getUserById(winnerId);

                                if (winner != null) {
                                    if (winner.getStatus() == com.auction.common.models.UserStatus.BANNED) {
                                        a.setStatus(AuctionStatus.CANCELED); // Trảm nếu người thắng bị Ban
                                    } else {
                                        winnerName = winner.getUsername(); // Lấy tên người thắng hợp lệ
                                    }
                                }
                            } catch (Exception ex) {
                                System.err.println("Lỗi kiểm tra người thắng: " + ex.getMessage());
                            }
                        } else {
                            a.setStatus(AuctionStatus.CANCELED); // Không ai đặt giá -> Hủy
                        }

                        auctionDAO.updateAuction(a);

                        // Quét dọn Auto-Bid ngay khi phiên bị ngắt giờ
                        AuctionService.getInstance().clearAutoBidsForAuction(a.getAuctionId());

                        // 🌟 ĐOẠN ĐÃ SỬA LỖI:
                        if (a.getStatus() == AuctionStatus.CANCELED) {
                            if (winnerId == -1) {
                                // Hết giờ không ai mua -> Báo kết thúc bình thường với ID -1
                                ClientManager.getInstance().broadcast("AUCTION_WINNER|" + a.getAuctionId() + "|-1|NONE|" + a.getItem().getTitle());
                            } else {
                                // Canceled do người thắng bị khóa acc -> Đóng phòng khẩn cấp
                                ClientManager.getInstance().broadcast("ROOM_CLOSED|" + a.getAuctionId());
                            }
                        } else {
                            ClientManager.getInstance().broadcast("AUCTION_WINNER|" + a.getAuctionId() + "|" + winnerId + "|" + winnerName + "|" + a.getItem().getTitle());

                            final long finalAucId = a.getAuctionId();
                            scheduler.schedule(() -> {
                                try {
                                    Auction checkAuc = auctionDAO.getAuctionById(finalAucId);
                                    if (checkAuc != null && checkAuc.getStatus() == AuctionStatus.FINISHED) {
                                        auctionDAO.updateAuctionStatus(finalAucId, AuctionStatus.CANCELED);
                                        ClientManager.getInstance().broadcast("REFRESH_AUCTIONS");
                                        System.out.println("[Auto-Worker] Đã tự động hủy phiên " + finalAucId + " do quá 30 phút không thanh toán!");
                                    }
                                } catch (Exception e) {}
                            }, 30, java.util.concurrent.TimeUnit.MINUTES);
                        }
                        ClientManager.getInstance().broadcast("REFRESH_AUCTIONS");
                    }
                }
            }
        } catch (Exception e) {
            System.err.println("[AuctionManager] Lỗi nạp phiên đấu giá: " + e.getMessage());
        }
    }

    public void deleteAuction(long auctionId) throws Exception {
        Auction auction = auctionDAO.getAuctionById(auctionId);
        if (auction == null) {
            throw new Exception("Không tồn tại phiên đấu giá này");
        }
        auctionDAO.updateAuctionStatus(auctionId, AuctionStatus.CANCELED);

        // Dọn dẹp bot
        AuctionService.getInstance().clearAutoBidsForAuction(auctionId);

        System.out.println("[AuctionManager] Đã xóa phiên đấu giá ID: " + auctionId);
        ClientManager.getInstance().broadcast("REFRESH_AUCTIONS");
    }
}
