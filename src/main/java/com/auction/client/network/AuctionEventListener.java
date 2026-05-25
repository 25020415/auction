package com.auction.client.network;

import com.auction.common.models.Auction;
import com.auction.common.models.User;

import java.util.List;

public interface AuctionEventListener {
    // Sự kiện khi nhận phản hồi đăng nhập
    void onLoginResponse(boolean success, Object data);

    // Sự kiệnkhi nhận phản hồi đăng ký
    void onRegisterResponse(boolean success, String message);

    // Sự kiện cập nhật danh sách đấu giá (Real-time)
    void onAuctionListReceived(List<Auction> auctions);

    // Sự kiện khi có ai đó đặt giá mới (Broadcast từ server)
    void onPriceUpdated(long auctionId, double newPrice, String bidderName, String timeStamp);

    void onBidResponse(boolean success, String message);

    void onBidHistoryReceived(List<com.auction.common.models.BidTransaction> history);

    void onUserListReceived(List<User> list);

    void onRefreshRequested();

    void onTimeExtended(long auctionId, java.time.LocalDateTime newEndTime, int currentExt, int maxExt);

    // Sự kiện bị Admin đá văng
    void onForceLogout(long userId);

    // Sự kiện phòng bị Admin đóng khẩn cấp
    void onRoomClosed(long auctionId);
}

