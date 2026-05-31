package com.auction.server.repository;

import com.auction.common.models.Auction;
import com.auction.common.models.BidTransaction;
import java.sql.*;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.logging.Logger;

import com.auction.server.database.DBConnection;
import com.auction.server.network.ClientHandler;

public class BidDAO{
    private static final Logger logger = Logger.getLogger(BidDAO.class.getName());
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
            logger.info("[MySQL] Đã lưu lượt đặt giá cho phiên: " + auctionId);
        } catch (SQLException e) {
            throw new Exception("Lỗi khi lưu lượt đặt giá: " + e.getMessage());
        }
    }

    public List<BidTransaction> getBidsByAuction(long auctionId) throws Exception{
        List<BidTransaction> history = new ArrayList<>();

        String sql = "SELECT b.bidder_id, b.amount, b.bid_time, u.username " +
                "FROM bids b " +
                "JOIN users u ON b.bidder_id = u.id " +
                "WHERE b.auction_id = ? " +
                "ORDER BY b.amount DESC";

        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, auctionId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    BidTransaction bid = new BidTransaction(
                            rs.getLong("bidder_id"),
                            rs.getDouble("amount"));
                    // Gắn thêm thời gian vào đối tượng
                    if (rs.getTimestamp("bid_time") != null) {
                        bid.setTimeStamp(rs.getTimestamp("bid_time").toLocalDateTime());
                    }
                    bid.setBidderName(rs.getString("username"));
                    history.add(bid);
                }
            }
        } catch (SQLException e) {
            throw new Exception("Lỗi khi lấy lịch sử đặt giá: " + e.getMessage());
        }
        return history;
    }

    public BidTransaction getHighestBid(Auction auction) {
        return auction.getWinningBid();
    }
}
