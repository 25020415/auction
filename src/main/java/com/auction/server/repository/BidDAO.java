package com.auction.server.repository;

import com.auction.common.models.Auction;
import com.auction.common.models.BidTransaction;
import java.sql.*;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import com.auction.server.database.DBConnection;
public class BidDAO{
    private static class Holder {
        private static final BidDAO INSTANCE = new BidDAO();
    }

    private BidDAO() {}

    public static BidDAO getInstance() {
        return Holder.INSTANCE;
    }

    public void insertBid(long auctionId, BidTransaction bid) throws Exception {
        String sql = "INSERT INTO bids (auction_id, bidder_id, amount, bid_time) VALUES (?, ?, ?,?)";

        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setLong(1, auctionId);
            ps.setLong(2, bid.getBidderId());
            ps.setDouble(3, bid.getBidAmount());
            ps.setTimestamp(4, Timestamp.valueOf(bid.getTimeStamp()));

            int query=ps.executeUpdate();
            System.out.println("[MySQL] Đã lưu lượt đặt giá cho phiên: " + auctionId);
        } catch (SQLException e) {
            throw new Exception("Lỗi khi lưu lượt đặt giá: " + e.getMessage());
        }
    }

    public List<BidTransaction> getBidsByAuction(long auctionId) throws Exception{
        List<BidTransaction> history = new ArrayList<>();
        String sql = "SELECT bidder_id, amount FROM bids WHERE auction_id = ? ORDER BY bid_time DESC";
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, auctionId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    BidTransaction bid = new BidTransaction(
                            rs.getLong("bidder_id"),
                            rs.getDouble("amount"));
                    history.add(bid);
                }
            }
        }catch (SQLException e) {
            throw new Exception("Lỗi khi lấy lịch sử đặt giá: " + e.getMessage());
        }
        return history;
    }

    public BidTransaction getHighestBid(Auction auction) {
        return auction.getWinningBid();
    }
}
