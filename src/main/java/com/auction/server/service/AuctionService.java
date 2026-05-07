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
    private final AuctionDAO auctionDAO = new AuctionDAO();
    private final BidDAO bidDAO = new BidDAO();

    private static class Holder {
        private static final AuctionService INSTANCE = new AuctionService();
    }

    private AuctionService() {}

    public static AuctionService getInstance() {
        return Holder.INSTANCE;
    }

    public synchronized void handlePlaceBid(User user, long auctionId, double amount) throws AuctionClosedException, InvalidBidException,Exception {
        if (user == null) {
            throw new IllegalArgumentException("Hãy đăng nhập để đấu giá!");
        }
        Auction auction = auctionDAO.getAuctionById(auctionId);
        if (auction == null) {
            throw new Exception("Không tìm thấy phiên đấu giá!");
        }
        // 2. Logic phân quyền: Người bán không được tự đấu giá
        if (user.getId() == auction.getSellerId()) {
            throw new InvalidBidException("Bạn không thể tự đấu giá trên mặt hàng của mình.");
        }
        boolean success = auction.placeBid(user.getId(), amount);

        if (success) {
            // 4. Lưu lịch sử vào BidDAO
            BidTransaction bid = new BidTransaction(user.getId(), amount);
            bidDAO.insertBid(auctionId, bid);
            auctionDAO.updateAuction(auction);
            ClientManager.getInstance().broadcast("UPDATE_PRICE|" + auctionId + "|" + amount);
        }
    }

    public void createNewAuction(User user, Item item, double startPrice, long duration) throws Exception {
        if (user.getRole() != Role.SELLER) {
            throw new Exception("Chỉ người bán mới có quyền tạo phiên đấu giá.");
        }
        Auction auction = new Auction(user.getId(), item.getItemId(), startPrice, duration);
        auctionDAO.createAuction(auction, item);
    }

    public void deleteAuction(User user, long auctionId) throws Exception {
        Auction auction = auctionDAO.getAuctionById(auctionId);
        if (auction == null) {
            throw new Exception("Phiên đấu giá không tồn tại.");
        }

        if (auction.getStatus()==AuctionStatus.RUNNING) {
            throw new Exception("Không thể xóa phiên đang diễn ra!");
        }

        // Phân quyền: Chỉ ADMIN hoặc chính chủ SELLER mới được xóa
        if (user.getRole() != Role.ADMIN && user.getId() != auction.getSellerId()) {
            throw new Exception("Bạn không có quyền hủy phiên đấu giá này.");
        }
        auction.endAuction(); // Dừng scheduler nếu có
        auctionDAO.deleteAuction(auctionId);
    }

    public List<Auction> getAllRunningAuctions() {
        List<Auction> auctions = auctionDAO.getAllRunningAuctions();
        LocalDateTime now = LocalDateTime.now();
        // (Tùy chọn) Trước khi gửi về Client, ta có thể kiểm tra thời gian
        // để cập nhật trạng thái RUNNING -> FINISHED nếu cần.
        for (Auction a : auctions) {
            if ((a.getStatus() == AuctionStatus.RUNNING) && (now.isAfter(a.getEndTime()))) {
                try {
                    a.setStatus(AuctionStatus.FINISHED);
                    auctionDAO.updateAuction(a);
                } catch (Exception e) {
                    e.printStackTrace();
                }
            }
        }
        return auctions;
    }

    public List<BidTransaction> getBidAuctionHistory(long auctionId) {
        return bidDAO.getBidsByAuction(auctionId);
    }
}
