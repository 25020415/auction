package com.auction.server.service;

import com.auction.server.network.ClientManager;
import com.auction.common.exceptions.AuctionClosedException;
import com.auction.common.exceptions.InvalidBidException;
import com.auction.common.models.*;
import com.auction.server.repository.AuctionDAO;
import com.auction.server.repository.BidDAO;

import java.time.LocalDateTime;
import java.util.List;

public class AuctionService {
    // Sửa thành Singleton để đồng bộ với Repository
    private final AuctionDAO auctionDAO = AuctionDAO.getInstance();
    private final BidDAO bidDAO = BidDAO.getInstance();

    private static class Holder {
        private static final AuctionService INSTANCE = new AuctionService();
    }

    private AuctionService() {}

    public static AuctionService getInstance() {
        return Holder.INSTANCE;
    }

    /**
     * Xử lý logic đặt giá của người dùng
     */
    public synchronized void handlePlaceBid(User user, long auctionId, double amount) throws Exception {
        if (user == null) {
            throw new IllegalArgumentException("Hãy đăng nhập để đấu giá!");
        }

        Auction auction = auctionDAO.getAuctionById(auctionId);
        if (auction == null) {
            throw new Exception("Không tìm thấy phiên đấu giá!");
        }

        // 1. Kiểm tra quyền: Người bán không được tự đấu giá mặt hàng của mình
        if (user.getId() == auction.getSellerId()) {
            throw new InvalidBidException("Bạn không thể tự đấu giá trên mặt hàng của mình.");
        }

        // 2. Thực hiện đặt giá trong logic của Object Auction (kiểm tra giá, thời gian, trạng thái)
        boolean success = auction.placeBid(user.getId(), amount);

        if (success) {
            // 3. Lưu lượt thầu vào lịch sử thầu (MySQL)
            BidTransaction bid = new BidTransaction(user.getId(), amount);
            bidDAO.insertBid(auctionId, bid);

            // 4. Cập nhật giá cao nhất và thông tin phiên đấu giá (MySQL)
            auctionDAO.updateAuction(auction);

            // 5. Thông báo cho tất cả client đang kết nối về giá mới
            ClientManager.getInstance().broadcast("UPDATE_PRICE|" + auctionId + "|" + amount + "|" + user.getUserName());
        }
    }

    /**
     * Tạo mới một phiên đấu giá
     */
    public void createNewAuction(User user, Item item, double startPrice, LocalDateTime startTime, LocalDateTime endTime) throws Exception {
        if (user == null) {
            throw new IllegalArgumentException("Hãy đăng nhập để đấu giá!");
        }

        if (user.getRole() != Role.SELLER && user.getRole() != Role.ADMIN) {
            throw new Exception("Chỉ người bán hoặc Admin mới có quyền tạo phiên đấu giá.");
        }

        // Truyền đủ thời gian vào Constructor mới
        Auction auction = new Auction(item, user.getId(), item.getItemId(), startPrice, startTime, endTime);

        // Lưu vào MySQL thông qua DAO
        auctionDAO.createAuction(auction, item);

        // Kích hoạt bộ đếm ngược trong RAM
        AuctionManager.startAuction(auction.getAuctionId());

        System.out.println("[AuctionService] Phiên đấu giá mới được tạo bởi: " + user.getUserName());
    }

    /**
     * Xóa/Hủy phiên đấu giá
     */
    public void deleteAuction(User user, long auctionId) throws Exception {
        if (user == null) {
            throw new IllegalArgumentException("Hãy đăng nhập để đấu giá!");
        }

        Auction auction = auctionDAO.getAuctionById(auctionId);
        if (auction == null) {
            throw new Exception("Phiên đấu giá không tồn tại.");
        }

        // Phân quyền: Chỉ ADMIN hoặc chính chủ SELLER mới được xóa
        if (user.getRole() != Role.ADMIN && user.getId() != auction.getSellerId()) {
            throw new Exception("Bạn không có quyền hủy phiên đấu giá này.");
        }

        // Quan trọng: Phải dừng bộ đếm (scheduler) trong RAM nếu đang chạy
        AuctionManager.removeAuction(auctionId);
    }

    /**
     * Lấy danh sách phiên đang chạy và cập nhật trạng thái nếu đã hết hạn
     */
    public List<Auction> getAllRunningAuctions() throws Exception {
        List<Auction> auctions = auctionDAO.getAllRunningAuctions();
        LocalDateTime now = LocalDateTime.now();

        for (Auction a : auctions) {
            boolean needsUpdate = false;

            // Nếu phiên đang OPEN nhưng thời gian hiện tại đã vượt qua giờ mở -> Chuyển thành RUNNING
            if (a.getStatus() == AuctionStatus.OPEN && now.isAfter(a.getStartTime())) {
                a.setStatus(AuctionStatus.RUNNING);
                needsUpdate = true;
            }

            // Nếu thời gian vượt qua giờ đóng -> Đóng phiên
            if (now.isAfter(a.getEndTime()) && (a.getStatus() == AuctionStatus.OPEN || a.getStatus() == AuctionStatus.RUNNING)) {
                a.endAuction();
                needsUpdate = true;
            }

            // Lưu xuống CSDL
            if (needsUpdate) {
                try {
                    auctionDAO.updateAuction(a);
                } catch (Exception e) {
                    System.err.println("Lỗi tự động cập nhật phiên " + a.getAuctionId());
                }
            }
        }
        return auctions;
    }

    public List<Auction> getAuctionsBySeller(long sellerId) throws Exception {
        return auctionDAO.getAuctionsBySellerId(sellerId);
    }

    public List<Auction> getWonAuctions(long bidderId) throws Exception {
        return auctionDAO.getWonAuctionsByBidderId(bidderId);
    }

    public void updateAuctionStatusOnly(long auctionId, String newStatus) throws Exception {
        auctionDAO.updateAuctionStatusOnly(auctionId, newStatus);
    }

    /**
     * Lấy lịch sử các lượt thầu
     */
    public List<BidTransaction> getBidAuctionHistory(long auctionId) throws Exception {
        return bidDAO.getBidsByAuction(auctionId);
    }
}