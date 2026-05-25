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

    public void loadPendingAuctions(){
        try {
            List<Auction> activeAuctions = auctionDAO.getAllRunningAuctions();
            for (Auction a : activeAuctions) {
                if (a.getStatus() == AuctionStatus.OPEN || a.getStatus() == AuctionStatus.RUNNING) {
                    if (a.getEndTime().isAfter(LocalDateTime.now())) {
                        a.startAuction();
                    } else {
                        a.endAuction();
                        ClientManager.getInstance().broadcast("FINISHED| Phiên đấu giá" + a.getAuctionId());
                        auctionDAO.updateAuction(a);

                        ClientManager.getInstance().broadcast("REFRESH_AUCTIONS");
                    }
                }
            }
        }
        catch (Exception e){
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
        auctionDAO.updateAuctionStatus(auctionId, status);
        System.out.println("[AuctionManager] Đã cập nhật trạng thái phiên đấu giá ID: " + auctionId + " thành " + status);

        ClientManager.getInstance().broadcast("REFRESH_AUCTIONS");
    }
}
