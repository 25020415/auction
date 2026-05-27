package com.auction.common.models;

import com.auction.common.exceptions.AuctionClosedException;
import com.auction.common.exceptions.InvalidBidException;

import java.io.Serializable;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

public class Auction implements Serializable {
    private static final long serialVersionUID = 1L;
    private Item item;
    private long sellerId;
    private long auctionId;
    private double startPrice;
    private double currentHighestPrice;
    private BidTransaction winningBid;
    private AuctionStatus status;
    private LocalDateTime startTime;
    private LocalDateTime endTime;

    transient private ScheduledExecutorService scheduler;

    public Auction() {}

    public Auction(Item item, long sellerId, long itemId, double startingPrice, LocalDateTime startTime, LocalDateTime endTime) {
        if (startingPrice < 0) throw new IllegalArgumentException("Giá khởi điểm không hợp lệ");
        this.item = item;
        this.sellerId = sellerId;
        this.currentHighestPrice = startingPrice;
        this.startPrice = startingPrice;
        this.status = AuctionStatus.OPEN;
        this.winningBid = null;
        this.startTime = startTime;
        this.endTime = endTime;
    }

    public synchronized void startAuction() {}

    public synchronized boolean placeBid(long bidderId, double bidAmount)
            throws AuctionClosedException, InvalidBidException {

        if (this.status != AuctionStatus.RUNNING) {
            throw new AuctionClosedException("Phiên đấu giá không trong trạng thái hoạt động!");
        }

        if (LocalDateTime.now().isAfter(endTime)) {
            endAuction();
            throw new AuctionClosedException("Phiên đã kết thúc");
        }

        if (bidderId == this.sellerId) {
            throw new InvalidBidException("Không thể tự đấu giá");
        }

        if (bidAmount <= this.currentHighestPrice) {
            throw new InvalidBidException("Giá phải cao hơn giá hiện tại:" + currentHighestPrice);
        }

        // 🌟 ĐÃ XÓA ĐOẠN GIA HẠN NGẦM 30 GIÂY TẠI ĐÂY!
        // Toàn bộ logic gia hạn Anti-Sniping nay đã được kiểm soát tập trung tại AuctionService.java

        this.currentHighestPrice = bidAmount;
        this.winningBid = new BidTransaction(bidderId, bidAmount);
        return true;
    }

    public synchronized void endAuction()  {
        if (this.status != AuctionStatus.RUNNING && this.status != AuctionStatus.OPEN) {
            return;
        }
        if (winningBid != null) {
            this.status = AuctionStatus.FINISHED;
        } else {
            this.status = AuctionStatus.CANCELED;
        }
    }

    public void markAsPaid() {
        if (this.status == AuctionStatus.FINISHED && winningBid != null) {
            this.status = AuctionStatus.PAID;
        }
    }

    public AuctionStatus getStatus() { return status; }
    public double getCurrentHighestPrice() { return currentHighestPrice; }
    public BidTransaction getWinningBid() { return winningBid; }
    public LocalDateTime getEndTime(){return  endTime;}
    public long getAuctionId(){return auctionId;}
    public long getSellerId(){return sellerId;}
    public Item getItem() { return item; }
    public LocalDateTime getStartTime() { return startTime; }
    public double getStartPrice() { return startPrice; }

    public void setStartPrice(double startPrice) { this.startPrice = startPrice; }
    public void setStartTime(LocalDateTime startTime) { this.startTime = startTime; }
    public void setSellerId(long sellerId) { this.sellerId = sellerId; }
    public void setCurrentHighestPrice(double price) { this.currentHighestPrice = price; }
    public void setAuctionId(long id) {auctionId = id;}
    public void setEndTime(LocalDateTime endTime) { this.endTime=endTime;}
    public void setItem(Item item) { this.item = item; }

    public synchronized void setStatus(AuctionStatus status) {
        this.status = status;
        if (status == AuctionStatus.FINISHED || status == AuctionStatus.CANCELED || status == AuctionStatus.PAID) {
            if (scheduler != null && !scheduler.isShutdown()) {
                scheduler.shutdown();
                System.out.println("[Auction] Đã dừng scheduler cho phiên ID: " + auctionId + " do trạng thái chuyển sang: " + status);
            }
        }
    }

    public void setWinningBid(BidTransaction highestBid) {
        this.winningBid = highestBid;
    }
}
