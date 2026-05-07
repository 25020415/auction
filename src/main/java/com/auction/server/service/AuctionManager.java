package com.auction.server.service;

import com.auction.common.models.Auction;
import com.auction.common.models.User;
import com.auction.server.network.ClientManager;
import com.auction.server.repository.AuctionDAO;

import java.time.LocalDateTime;
import java.util.List;


public class AuctionManager {
    private static final AuctionDAO auctionDAO = new AuctionDAO();

    public static void initialize() {
        loadPendingAuctions();
    }

    public static void startAuction(long auctionId) throws Exception{
        Auction auction = auctionDAO.getAuctionById(auctionId);
        if (auction==null){
            throw new Exception("Không tìm thấy phiên đấu giá để bắt đầu!");
        }
        auction.startAuction();
        auctionDAO.updateAuction(auction);
    }

    public static void loadPendingAuctions(){
        List<Auction> running=auctionDAO.getAllRunningAuctions();
        for (Auction a: running){
            if (a.getEndTime().isAfter(LocalDateTime.now())){
                a.startAuction(); // chưa đến lúc kết thúc thì kích hoạt lại
            }
            else{
                ClientManager.getInstance().broadcast("FINISHED| Phiên đấu giá" + a.getAuctionId());
                a.endAuction();
            }
        }
    }

    public static void removeAuction(long auctionId) throws Exception {
        Auction  auction = auctionDAO.getAuctionById(auctionId);
        if (auction==null){
            throw new Exception("Không tồn tại phiên đấu giá này");
        }
        auctionDAO.removeAuction(auctionId);
    }
}
