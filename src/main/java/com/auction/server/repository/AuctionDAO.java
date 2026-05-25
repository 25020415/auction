package com.auction.server.repository;

import com.auction.common.models.*;
import com.google.gson.Gson;

import java.util.ArrayList;
import java.util.List;
import java.sql.*;
import com.auction.server.database.DBConnection;

public class AuctionDAO {
    private static class Holder {
        private static final AuctionDAO INSTANCE = new AuctionDAO();
    }

    private AuctionDAO() {}
    private static final Gson gson = new Gson();
    public static AuctionDAO getInstance() {
        return Holder.INSTANCE;
    }

    public void createAuction(Auction auction, Item item) throws Exception{
        // 1. Thêm 'start_time' vào chuỗi SQL và tăng số lượng dấu '?' lên 8
        String sql="INSERT INTO auctions(title,type,description,start_price,current_price,seller_id,start_time,end_time,status,extra_info) VALUES (?,?,?,?,?,?,?,?,?,?)";

        try (Connection conn=DBConnection.getConnection();
             PreparedStatement ps=conn.prepareStatement(sql,Statement.RETURN_GENERATED_KEYS)){
            ps.setString(1,item.getTitle());
            ps.setString(2, item.getClass().getSimpleName());
            ps.setString(3,item.getDescription());
            ps.setDouble(4, auction.getStartPrice());
            ps.setDouble(5,auction.getCurrentHighestPrice());
            ps.setLong(6,auction.getSellerId());
            ps.setTimestamp(7, Timestamp.valueOf(auction.getStartTime()));
            ps.setTimestamp(8, Timestamp.valueOf(auction.getEndTime()));
            ps.setString(9, auction.getStatus().name());
            String extraInfoJson = gson.toJson(item);
            ps.setString(10, extraInfoJson);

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
            ps.setTimestamp(3, Timestamp.valueOf(auction.getEndTime()));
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

    public void updateAuctionStatus(long auctionId, AuctionStatus status) throws Exception {
        String sql = "UPDATE auctions SET status = ? WHERE id = ?";
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, status.name());
            ps.setLong(2, auctionId);

            if (ps.executeUpdate() == 0) {
                throw new Exception("Không tìm thấy phiên đấu giá để cập nhật trạng thái!");
            }
        } catch (SQLException e) {
            throw new Exception("Lỗi cập nhật trạng thái đấu giá: " + e.getMessage());
        }
    }


    public List<Auction> getAllRunningAuctions() throws Exception {
        List<Auction> runningAuctions = new ArrayList<>();
        String sql = "SELECT a.*, b.bidder_id, b.amount AS max_bid_amount " +
                "FROM auctions a " +
                "LEFT JOIN bids b ON a.id = b.auction_id " +
                "AND b.amount = (SELECT MAX(amount) FROM bids WHERE auction_id = a.id) " +
                "WHERE a.status IN ('OPEN','RUNNING') ORDER BY a.id ASC";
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
        String sql = "SELECT a.*, b.bidder_id, b.amount AS max_bid_amount " +
                "FROM auctions a " +
                "LEFT JOIN bids b ON a.id = b.auction_id " +
                "AND b.amount = (SELECT MAX(amount) FROM bids WHERE auction_id = a.id) " +
                "WHERE a.id = ?";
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

    public Auction mapResultSetToAuction(ResultSet rs) throws SQLException {
        // 1. Khởi tạo đối tượng Item (Sản phẩm)
        String type = rs.getString("type");
        String title=rs.getString("title"); // Tên cột trong DB của em (ví dụ: title hoặc name)
        String description=rs.getString("description"); // Tên cột mô tả trong DB của em
        String extraInfo = rs.getString("extra_info");
        Item item = ItemFactory.createItem(type, title, description, extraInfo);
        // 2. Khởi tạo đối tượng Auction (Phiên đấu giá)
        Auction auction = new Auction();
        auction.setAuctionId(rs.getLong("id"));
        auction.setItem(item); // Nạp đối tượng item vừa tạo ở trên vào phiên
        auction.setSellerId(rs.getLong("seller_id"));
        auction.setStartPrice(rs.getDouble("start_price"));
        auction.setCurrentHighestPrice(rs.getDouble("current_price"));

        // Chuyển đổi trạng thái Enum
        auction.setStatus(AuctionStatus.valueOf(rs.getString("status")));

        // Đọc dữ liệu thời gian thời gian thực
        java.sql.Timestamp startTs = rs.getTimestamp("start_time");
        if (startTs != null) {
            auction.setStartTime(startTs.toLocalDateTime());
        }

        java.sql.Timestamp endTs = rs.getTimestamp("end_time");
        if (endTs != null) {
            auction.setEndTime(endTs.toLocalDateTime());
        }
        long bidderId = rs.getLong("bidder_id");
        double maxBidAmount = rs.getDouble("max_bid_amount");

        // Nếu trong ResultSet tồn tại bidderId chứng tỏ phiên này đã có ít nhất một lượt bid
        if (bidderId > 0) {
            BidTransaction highestBid = new BidTransaction(bidderId, maxBidAmount);
            auction.setWinningBid(highestBid);
        } else {
            auction.setWinningBid(null);
        }

        return auction;
    }

    public List<Auction> getAuctionsBySellerId(long sellerId) throws Exception {
        List<Auction> list = new ArrayList<>();
        String sql = "SELECT a.*, b.bidder_id, b.amount AS max_bid_amount " +
                "FROM auctions a " +
                "LEFT JOIN bids b ON a.id = b.auction_id " +
                "AND b.amount = (SELECT MAX(amount) FROM bids WHERE auction_id = a.id) " +
                "WHERE a.seller_id = ? ORDER BY a.id ASC";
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

        String sql = "SELECT a.*, b.bidder_id, b.amount AS max_bid_amount " +
                "FROM auctions a " +
                "JOIN bids b ON a.id = b.auction_id " +
                "WHERE a.status IN ('FINISHED', 'PAID', 'CANCELED') " +
                "AND b.bidder_id = ? " +
                "AND b.amount = a.current_price " +
                "ORDER BY a.id ASC";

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

    public List<Auction> getAuctionsByStatus(AuctionStatus status) throws Exception {
        List<Auction> auctionsList = new ArrayList<>();
        String sql = "SELECT a.*, b.bidder_id, b.amount AS max_bid_amount " +
                "FROM auctions a " +
                "LEFT JOIN bids b ON a.id = b.auction_id " +
                "AND b.amount = (SELECT MAX(amount) FROM bids WHERE auction_id = a.id) " +
                "WHERE a.status=? ORDER BY a.id ASC";
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, status.name());

            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    auctionsList.add(mapResultSetToAuction(rs));
                }
            } catch (SQLException e) {
                throw new Exception("Lỗi lấy danh sách đấu giá: " + e.getMessage());
            }
            return auctionsList;
        }
    }


    public List<Auction> getAllAuctions() throws Exception {
        List<Auction> allAuctionsList = new ArrayList<>();
        String sql = "SELECT a.*, b.bidder_id, b.amount AS max_bid_amount " +
                "FROM auctions a " +
                "LEFT JOIN bids b ON a.id = b.auction_id " +
                "AND b.amount = (SELECT MAX(amount) FROM bids WHERE auction_id = a.id) " +
                "ORDER BY a.id ASC";

        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()){
            while (rs.next()) {
                allAuctionsList.add(mapResultSetToAuction(rs));
            }
        } catch (SQLException e) {
            throw new Exception("Lỗi lấy danh sách đấu giá: " + e.getMessage());
        }
        return allAuctionsList;
    }

    public void deleteAuction(long auctionId) throws Exception {
        String sqlDeleteBids = "DELETE FROM bids WHERE auction_id = ?";
        String sqlDeleteAuction = "DELETE FROM auctions WHERE id = ?";

        try (Connection conn = DBConnection.getConnection()) {
            // Tắt auto-commit để gom 2 lệnh xóa vào 1 transaction an toàn
            conn.setAutoCommit(false);

            try (PreparedStatement psBids = conn.prepareStatement(sqlDeleteBids);
                 PreparedStatement psAuction = conn.prepareStatement(sqlDeleteAuction)) {

                // Bước 1: Xóa toàn bộ lịch sử đặt giá (bids) của phiên này trước
                psBids.setLong(1, auctionId);
                psBids.executeUpdate();

                // Bước 2: Xóa phiên đấu giá (auctions)
                psAuction.setLong(1, auctionId);
                psAuction.executeUpdate();

                conn.commit(); // Xác nhận lưu thay đổi xuống CSDL
                System.out.println("[MySQL] Đã xóa vĩnh viễn phiên ID: " + auctionId + " và các lịch sử giá liên quan.");
            } catch (SQLException ex) {
                conn.rollback(); // Nếu có lỗi ở 1 trong 2 bước, hủy bỏ toàn bộ thao tác
                throw ex;
            } finally {
                conn.setAutoCommit(true);
            }
        } catch (SQLException e) {
            throw new Exception("Lỗi xóa phiên đấu giá khỏi CSDL: " + e.getMessage());
        }
    }

    public void updateFullAuctionDetails(Auction auction) throws Exception {
        String sql = "UPDATE auctions SET title=?, type=?, description=?, start_price=?, current_price=?, start_time=?, end_time=?, extra_info=? WHERE id=?";
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, auction.getItem().getTitle());
            ps.setString(2, auction.getItem().getClass().getSimpleName());
            ps.setString(3, auction.getItem().getDescription());
            ps.setDouble(4, auction.getStartPrice());
            ps.setDouble(5, auction.getCurrentHighestPrice());
            ps.setTimestamp(6, Timestamp.valueOf(auction.getStartTime()));
            ps.setTimestamp(7, Timestamp.valueOf(auction.getEndTime()));
            String extraInfoJson = gson.toJson(auction.getItem());
            ps.setString(8, extraInfoJson);
            ps.setLong(9, auction.getAuctionId());
            if (ps.executeUpdate() == 0) throw new Exception ("Phiên đấu giá không tồn tại!");
        } catch (SQLException e) {
            throw new Exception("Lỗi cập nhật CSDL: " + e.getMessage());
        }
    }
}