package com.auction.server.service;

import com.auction.common.models.Auction;
import com.auction.common.models.AuctionStatus;
import com.auction.server.network.ClientManager;
import com.auction.server.repository.AuctionDAO;
import com.auction.server.repository.BidDAO; // Dù có thể không dùng nhưng giữ nguyên import gốc của bạn

import java.time.LocalDateTime;
import java.util.List;
import java.util.logging.Logger;


public class AuctionManager {
    private static final AuctionDAO auctionDAO = AuctionDAO.getInstance();

    private static final Logger logger = Logger.getLogger(AuctionManager.class.getName());
    // Bộ đếm giờ ngầm (Worker) chạy độc lập để đếm ngược 30 phút thanh toán
    private static final java.util.concurrent.ScheduledExecutorService scheduler = java.util.concurrent.Executors.newScheduledThreadPool(5);
    // Singleton - Holder pattern (thread-safe, lazy)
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

    public void startAuction(long auctionId) throws Exception{
        Auction auction = auctionDAO.getAuctionById(auctionId);
        if (auction==null){
            throw new Exception("Không tìm thấy phiên đấu giá để bắt đầu!");
        }
        auction.startAuction();
        auctionDAO.updateAuction(auction);
        System.out.println("[AuctionManager] Đã bắt đầu phiên: " + auctionId);

        // Báo cho Client tải lại bảng khi phiên bắt đầu
        ClientManager.getInstance().broadcast("REFRESH_AUCTIONS");
    }

    public void loadPendingAuctions() {
        try {
            List<Auction> activeAuctions = auctionDAO.getAllRunningAuctions();
            for (Auction a : activeAuctions) {
                if (a.getStatus() == AuctionStatus.OPEN || a.getStatus() == AuctionStatus.RUNNING) {
                    if (a.getEndTime().isAfter(LocalDateTime.now())) {
                        a.startAuction();
                    } else {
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
                                        a.setStatus(AuctionStatus.CANCELED); // Trảm nếu bị Ban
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

                        if (a.getStatus() == AuctionStatus.CANCELED) {
                            ClientManager.getInstance().broadcast("ROOM_CLOSED|" + a.getAuctionId());
                        } else {
                            // Phát tín hiệu kèm ID người thắng chính xác về cho Client
                            ClientManager.getInstance().broadcast("AUCTION_WINNER|" + a.getAuctionId() + "|" + winnerId + "|" + winnerName + "|" + a.getItem().getTitle());

                            // Kích hoạt đồng hồ đếm ngược 30 phút hủy đơn nếu không thanh toán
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
        Auction  auction = auctionDAO.getAuctionById(auctionId);
        if (auction==null){
            throw new Exception("Không tồn tại phiên đấu giá này");
        }
        auctionDAO.updateAuctionStatus(auctionId, AuctionStatus.CANCELED);
        System.out.println("[AuctionManager] Đã xóa phiên đấu giá ID: " + auctionId);

        ClientManager.getInstance().broadcast("REFRESH_AUCTIONS");
    }

    public void updateAuctionStatus(long auctionId, AuctionStatus status) throws Exception {
        // 1. Đọc dữ liệu thời gian thực hiện tại từ Database lên để kiểm tra
        Auction auction = auctionDAO.getAuctionById(auctionId);
        if (auction == null) {
            throw new Exception("Phiên đấu giá không tồn tại trên hệ thống!");
        }

        // 2. CHỐT CHẶN BẢO MẬT: Nếu khách bấm THANH TOÁN (PAID) nhưng phiên đã bị HỦY (CANCELED) do Ban Seller
        if (status == AuctionStatus.PAID && auction.getStatus() == AuctionStatus.CANCELED) {
            throw new Exception("Giao dịch thất bại: Phiên đấu giá này đã bị hủy bỏ hoặc tài khoản Người bán đã bị khóa!");
        }

        // 3. CHỐT CHẶN TỔNG QUÁT: Chỉ cho phép THANH TOÁN khi phiên đang thực sự chờ thanh toán (FINISHED)
        if (status == AuctionStatus.PAID && auction.getStatus() != AuctionStatus.FINISHED) {
            throw new Exception("Thao tác không hợp lệ: Phiên đấu giá không ở trạng thái chờ thanh toán!");
        }

        // Nếu vượt qua các chốt chặn trên thì mới cho phép cập nhật vào DB
        auctionDAO.updateAuctionStatus(auctionId, status);
        System.out.println("[AuctionManager] Đã cập nhật trạng thái phiên đấu giá ID: " + auctionId + " thành " + status);

        ClientManager.getInstance().broadcast("REFRESH_AUCTIONS");
    }
}
