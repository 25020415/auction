package com.auction.server.repository;

import com.auction.common.models.*;

import java.util.ArrayList;
import java.util.List;
import java.sql.*;
import com.auction.server.database.DBConnection;

public class AuctionDAO {
    private static class Holder {
        private static final AuctionDAO INSTANCE = new AuctionDAO();
    }

    private AuctionDAO() {}

    public static AuctionDAO getInstance() {
        return Holder.INSTANCE;
    }

    public void createAuction(Auction auction, Item item) throws Exception{
        // 1. Thêm 'start_time' vào chuỗi SQL và tăng số lượng dấu '?' lên 8
        String sql="INSERT INTO auctions(title,type,description,start_price,current_price,seller_id,start_time,end_time,status) VALUES (?,?,?,?,?,?,?,?,?)";

        try (Connection conn=DBConnection.getConnection();
             PreparedStatement ps=conn.prepareStatement(sql,Statement.RETURN_GENERATED_KEYS)){
            ps.setString(1,item.getTitle());
            ps.setString(2, item.getClass().getSimpleName());
            ps.setString(3,item.getDescription());
            ps.setDouble(4,item.getStartPrice());
            ps.setDouble(5,auction.getCurrentHighestPrice());
            ps.setLong(6,auction.getSellerId());
            ps.setTimestamp(7, Timestamp.valueOf(auction.getStartTime()));
            ps.setTimestamp(8, Timestamp.valueOf(auction.getEndTime()));
            ps.setString(9, auction.getStatus().name());

            int query=ps.executeUpdate();
            if (query==0){
                throw new Exception ("Không thể khởi tạo phiên đấu giá.Vui lòng thử lại sau!");
            }
            try(ResultSet rs=ps.getGeneratedKeys()){
                if (rs.next()){
                    auction.setAuctionId(rs.getLong(1));
                }
            }
            System.out.println("[MySQL] Đã tạo phiên ID:" + auction.getAuctionId());
        }catch (SQLException e){
            throw new Exception("Lỗi CSDL khi tạo đấu giá: " + e.getMessage());
        }
    }

    public void updateAuction(Auction auction) throws Exception {
        String sql="UPDATE auctions SET status=?, current_price=?,end_time=? WHERE id=?";
        try (Connection conn=DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)){
            ps.setString(1,auction.getStatus().name());
            ps.setDouble(2,auction.getCurrentHighestPrice());
            ps.setObject(3,auction.getEndTime());
            ps.setLong(4,auction.getAuctionId());
            int query=ps.executeUpdate();
            if (query==0){
                throw new Exception ("Phiên đấu giá không tồn tại!");
            }
            System.out.println("[MySQL] Đã cập nhật phiên ID: " + auction.getAuctionId());
        }
        catch (SQLException e) {
            throw new Exception("Lỗi cập nhật đấu giá: " + e.getMessage());
        }
    }


    public void deleteAuction(long auctionId) throws Exception {
        String sql = "DELETE FROM auctions WHERE id = ?";
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setLong(1, auctionId);
            int rows = ps.executeUpdate();
            if (rows == 0) {
                throw new Exception("Không tìm thấy phiên đấu giá để xóa: " + auctionId);
            }
        } catch (SQLException e) {
            throw new Exception("Lỗi khi xóa đấu giá: " + e.getMessage());
        }
    }

    public List<Auction> getAllRunningAuctions() throws Exception {
        List<Auction> runningAuctions = new ArrayList<>();
        String sql = "SELECT * FROM auctions WHERE status IN ('OPEN','RUNNING') ORDER BY id ASC";

        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {

            while (rs.next()) {
                runningAuctions.add(mapResultSetToAuction(rs));
            }
        } catch (SQLException e) {
            throw new Exception("Lỗi lấy danh sách đấu giá: " + e.getMessage());
        }
        return runningAuctions;
    }

    // Bổ sung thêm hàm lấy theo ID (Rất cần cho Socket Handler)
    public Auction getAuctionById(long id) throws Exception {
        String sql = "SELECT * FROM auctions WHERE id = ? ORDER BY id ASC";
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setLong(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return mapResultSetToAuction(rs);
                }
            }
        } catch (SQLException e) {
            throw new Exception("Lỗi truy vấn ID: " + e.getMessage());
        }
        return null;
    }

    private Auction mapResultSetToAuction(ResultSet rs) throws SQLException {
        // 1. Tạo một đối tượng Auction trống
        Auction auction = new Auction();

        // 2. Đọc dữ liệu từ Database (rs) và gắn vào đối tượng
        auction.setAuctionId(rs.getLong("id"));
        auction.setTitle(rs.getString("title"));
        auction.setDescription(rs.getString("description"));
        auction.setType(rs.getString("type"));
        auction.setSellerId(rs.getLong("seller_id"));
        auction.setCurrentHighestPrice(rs.getDouble("current_price"));
        auction.setStartPrice(rs.getDouble("start_price"));

        // 3. Chuyển đổi String từ DB ngược về Enum AuctionStatus
        String statusStr = rs.getString("status");
        if (statusStr != null) {
            auction.setStatus(AuctionStatus.valueOf(statusStr));
        }

        // 4. Chuyển đổi từ java.sql.Timestamp (DB) sang java.time.LocalDateTime (Java)
        Timestamp startTimestamp = rs.getTimestamp("start_time");
        if (startTimestamp != null) {
            auction.setStartTime(startTimestamp.toLocalDateTime());
        }

        Timestamp endTimestamp = rs.getTimestamp("end_time");
        if (endTimestamp != null) {
            auction.setEndTime(endTimestamp.toLocalDateTime());
        }

        return auction;
    }

    public List<Auction> getAuctionsBySellerId(long sellerId) throws Exception {
        List<Auction> list = new ArrayList<>();
        String sql = "SELECT * FROM auctions WHERE seller_id = ? ORDER BY id ASC";
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, sellerId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    list.add(mapResultSetToAuction(rs));
                }
            }
        }
        return list;
    }

    public List<Auction> getWonAuctionsByBidderId(long bidderId) throws Exception {
        List<Auction> list = new ArrayList<>();
        // Tìm các phiên FINISHED mà chính bidder_id này đang nắm giữ mức giá hiện tại cao nhất
        String sql = "SELECT a.* FROM auctions a " +
                "JOIN bids b ON a.id = b.auction_id " +
                "WHERE a.status = 'FINISHED' AND b.bidder_id = ? AND b.amount = a.current_price";

        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, bidderId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    list.add(mapResultSetToAuction(rs));
                }
            }
        }
        return list;
    }

    public void updateAuctionStatusOnly(long auctionId, String status) throws Exception {
        String sql = "UPDATE auctions SET status = ? WHERE id = ?";
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, status);
            ps.setLong(2, auctionId);
            ps.executeUpdate();
            System.out.println("[MySQL] Đã cập nhật trạng thái phiên " + auctionId + " thành: " + status);
        } catch (SQLException e) {
            throw new Exception("Lỗi cập nhật trạng thái DB: " + e.getMessage());
        }
    }
}