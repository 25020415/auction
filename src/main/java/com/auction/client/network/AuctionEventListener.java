package com.auction.client.network;

import com.auction.common.models.Auction;
import com.auction.common.models.BidTransaction;
import com.auction.common.models.User;

import java.time.LocalDateTime;
import java.util.List;

public interface AuctionEventListener {
    default void onLoginResponse(boolean success, Object data) {}
    default void onRegisterResponse(boolean success, String message) {}
    default void onAuctionListReceived(List<Auction> auctions) {}
    default void onPriceUpdated(long auctionId, double newPrice, String bidderName, String timeStamp) {}
    default void onBidResponse(boolean success, String message) {}
    default void onBidHistoryReceived(List<BidTransaction> history) {}
    default void onUserListReceived(List<User> list) {}
    default void onRefreshRequested() {}
    default void onTimeExtended(long auctionId, LocalDateTime newEndTime, int currentExt, int maxExt) {}
    default void onForceLogout(long userId) {}
    default void onRoomClosed(long auctionId) {}
}

