package com.auction.server.repository;

import com.auction.common.models.*;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

public class AuctionDAO {
    // Giả lập bảng "auctions" trong MySQL
    private static final Map<Long, Auction> auctionTable = new ConcurrentHashMap<>();

    // Bộ đếm tự tăng để thay thế cho AUTO_INCREMENT của MySQL
    private static final AtomicLong idGenerator = new AtomicLong(1);
    // final bảo vệ địa chỉ chứ ko phải nội dung

    public void createAuction(Auction auction, Item item)  {
        long newId = idGenerator.getAndIncrement();
        auction.setId(newId);
        // 2. Lưu vào Map (RAM)
        auctionTable.put(newId, auction);
    }

    public void updateAuction(Auction auction) throws Exception {
        if (!auctionTable.containsKey(auction.getAuctionId())) {
            throw new Exception("Lỗi: Không tìm thấy phiên đấu giá với ID " + auction.getAuctionId());
        }
        // Trong RAM, việc update chỉ đơn giản là put lại object đã thay đổi vào ID cũ
        auctionTable.put(auction.getAuctionId(), auction);
        System.out.println("[Memory DB] Đã cập nhật phiên ID: " + auction.getAuctionId());
    }


    public void deleteAuction(long auctionId) throws Exception {
        Auction auction = auctionTable.get(auctionId);
        if (auction==null) {
            throw new Exception("Lỗi: Không tìm thấy phiên đấu giá với ID " + auctionId);
        }
        auctionTable.remove(auctionId);
    }

    public void removeAuction(long auctionId) {
        auctionTable.remove(auctionId);
    }

    public List<Auction> getAllRunningAuctions() {
        List<Auction> runningAuctions = new ArrayList<>();

        // Duyệt qua toàn bộ Map để lọc ra các phiên đang chạy
        for (Auction a : auctionTable.values()) {
            if (a.getStatus()== AuctionStatus.RUNNING) {
                runningAuctions.add(a);
            }
        }
        return runningAuctions;
    }

    // Bổ sung thêm hàm lấy theo ID (Rất cần cho Socket Handler)
    public Auction getAuctionById(long id) {
        return auctionTable.get(id);
    }
}