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
    // final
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

    // Bộ đếm ngược chạy ngầm
    transient private ScheduledExecutorService scheduler;

    public Auction() {
        // Constructor rỗng dành cho việc lấy dữ liệu từ Database
    }

    public Auction(Item item, long sellerId, long itemId, double startingPrice, LocalDateTime startTime, LocalDateTime endTime) {
        if (startingPrice < 0) {
            throw new IllegalArgumentException("Giá khởi điểm không hợp lệ");
        }
        this.item = item;
        this.sellerId = sellerId;
        this.currentHighestPrice = startingPrice;
        this.startPrice = startingPrice;
        this.status = AuctionStatus.OPEN;
        this.winningBid = null;
        this.startTime = startTime;
        this.endTime = endTime;
    }

    // Hàm đổi trạng thái sang RUNNING và bắt đầu đếm ngược
    public synchronized void startAuction() {
        // AuctionService sẽ tự động lo việc chuyển trạng thái thành RUNNING
    }

    /**
     * Logic đặt giá (Thread-safe)
     * Từ khóa 'synchronized' đảm bảo tính toàn vẹn dữ liệu khi nhiều người giành giật.
     */
    public synchronized boolean placeBid(long bidderId, double bidAmount)
            throws AuctionClosedException, InvalidBidException {

        // 1. Kiểm tra trạng thái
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

        // 2. Kiểm tra tính hợp lệ của giá đấu
        if (bidAmount <= this.currentHighestPrice) {
            throw new InvalidBidException("Giá phải cao hơn giá hiện tại:" + currentHighestPrice);
        }

        Duration timeRemaining = Duration.between(LocalDateTime.now(), this.endTime);
        if (timeRemaining.getSeconds() < 10) {
            this.endTime = LocalDateTime.now().plusSeconds(30);  // Gia hạn thêm 30 giây
            System.out.println("[Anti-Sniping] Tự động gia hạn phiên ID " + auctionId +
                    " do có người bid sát giờ!");
        }

        this.currentHighestPrice = bidAmount;
        this.winningBid = new BidTransaction(bidderId, bidAmount);

        // 🎯 VÁ LỖI CỐT LÕI: Luôn luôn trả về true khi đặt giá thành công vượt qua các chốt chặn!
        return true;
    }

    /**
     * Logic kết thúc phiên
     */
    public synchronized void endAuction()  {
        // Hàm này  làm nhiệm vụ cập nhật biến trạng thái (dùng lúc khởi động Server)
        if (this.status != AuctionStatus.RUNNING && this.status != AuctionStatus.OPEN) {
            return;
        }
        if (winningBid != null) {
            this.status = AuctionStatus.FINISHED;
        } else {
            this.status = AuctionStatus.CANCELED;
        }
    }

    // Các hàm phụ trợ chuyển trạng thái sau khi thanh toán
    public void markAsPaid() {
        if (this.status == AuctionStatus.FINISHED && winningBid != null) {
            this.status = AuctionStatus.PAID;
        }
    }

    // Getters
    public AuctionStatus getStatus() { return status; }
    public double getCurrentHighestPrice() { return currentHighestPrice; }
    public BidTransaction getWinningBid() { return winningBid; }
    public LocalDateTime getEndTime(){return  endTime;}
    public long getAuctionId(){return auctionId;}
    public long getSellerId(){return sellerId;}
    public Item getItem() { return item; }
    public LocalDateTime getStartTime() { return startTime; }
    public double getStartPrice() { return startPrice; }
    // Setters

    public void setStartPrice(double startPrice) { this.startPrice = startPrice; }
    public void setStartTime(LocalDateTime startTime) { this.startTime = startTime; }
    public void setSellerId(long sellerId) { this.sellerId = sellerId; }
    public void setCurrentHighestPrice(double price) { this.currentHighestPrice = price; }
    public void setAuctionId(long id) {auctionId = id;}
    public void setEndTime(LocalDateTime endTime) { this.endTime=endTime;}
    public void setItem(Item item) { this.item = item; }


    public synchronized void setStatus(AuctionStatus status) {
        this.status = status;
        // Nếu trạng thái mới là trạng thái kết thúc, chúng ta cần dừng scheduler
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
