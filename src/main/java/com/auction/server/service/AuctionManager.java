package com.auction.server.service;

import com.auction.common.models.Auction;
import com.auction.common.models.AuctionStatus;
import com.auction.common.models.User;
import com.auction.server.network.ClientManager;
import com.auction.server.repository.AuctionDAO;

import java.time.LocalDateTime;
import java.util.List;


public class AuctionManager {
    private static final AuctionDAO auctionDAO = AuctionDAO.getInstance();

    public static void initialize() {
        System.out.println("[AuctionManager] Đang khởi tạo và nạp các phiên đấu giá...");
        loadPendingAuctions();
    }

    public static void startAuction(long auctionId) throws Exception{
        Auction auction = auctionDAO.getAuctionById(auctionId);
        if (auction==null){
            throw new Exception("Không tìm thấy phiên đấu giá để bắt đầu!");
        }
        auction.startAuction();
        auctionDAO.updateAuction(auction);
        System.out.println("[AuctionManager] Đã bắt đầu phiên: " + auctionId);
    }

    public static void loadPendingAuctions(){
        try {
            List<Auction> activeAuctions = auctionDAO.getAllRunningAuctions();
            for (Auction a : activeAuctions) {
                // Kích hoạt lại bộ đếm cho cả phiên đang chờ (OPEN) và đang chạy (RUNNING)
                if (a.getStatus() == AuctionStatus.OPEN || a.getStatus() == AuctionStatus.RUNNING) {
                    if (a.getEndTime().isAfter(LocalDateTime.now())) {
                        a.startAuction();
                    } else {
                        a.endAuction();
                        ClientManager.getInstance().broadcast("FINISHED| Phiên đấu giá" + a.getAuctionId());
                        auctionDAO.updateAuction(a);
                    }
                }
            }
        }
        catch (Exception e){
            System.err.println("[AuctionManager] Lỗi nạp phiên đấu giá: " + e.getMessage());
        }
    }

    public static void removeAuction(long auctionId) throws Exception {
        Auction  auction = auctionDAO.getAuctionById(auctionId);
        if (auction==null){
            throw new Exception("Không tồn tại phiên đấu giá này");
        }
        auction.setStatus(AuctionStatus.CANCELLED);
        auctionDAO.deleteAuction(auctionId);
        System.out.println("[AuctionManager] Đã xóa phiên đấu giá ID: " + auctionId);
    }
}
