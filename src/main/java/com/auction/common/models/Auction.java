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
    private String type;
    private Item item;
    private long sellerId;
    private long auctionId=0;
    private long itemId;
    private double startPrice;
    private double currentHighestPrice;
    private BidTransaction winningBid;
    private AuctionStatus status;
    private String title;
    private String description;
    private LocalDateTime startTime;
    private LocalDateTime endTime;

    // Bộ đếm ngược chạy ngầm
    transient private ScheduledExecutorService scheduler;

    public Auction() {
        // Constructor rỗng dành cho việc lấy dữ liệu từ Database
    }
    public Auction(long id, long itemId, double startPrice, LocalDateTime startTime, LocalDateTime endTime){};

    public Auction(Item item, long sellerId, long itemId, double startingPrice, LocalDateTime startTime, LocalDateTime endTime) {
        if (startingPrice < 0) {
            throw new IllegalArgumentException("Giá khởi điểm không hợp lệ");
        }
        this.item = item;
        this.sellerId = sellerId;
        this.itemId = itemId;
        this.currentHighestPrice = startingPrice;
        this.startPrice = startingPrice;
        this.status = AuctionStatus.OPEN;
        this.winningBid = null;
        this.startTime = startTime;
        this.endTime = endTime;
        this.scheduler = Executors.newSingleThreadScheduledExecutor();
    }

    // Hàm đổi trạng thái sang RUNNING và bắt đầu đếm ngược
    public synchronized void startAuction() {
        if (status == AuctionStatus.FINISHED || status == AuctionStatus.CANCELLED || status == AuctionStatus.PAID) {
            return;
        }

        if (scheduler == null || scheduler.isShutdown()) {
            scheduler = Executors.newSingleThreadScheduledExecutor();
        }

        LocalDateTime now = LocalDateTime.now();

        if (status == AuctionStatus.OPEN) {
            if (now.isBefore(startTime)) {
                // Nhịp 1: Đếm ngược chờ đến giờ MỞ phiên
                long delayToStart = Duration.between(now, startTime).getSeconds();
                scheduler.schedule(() -> {
                    this.status = AuctionStatus.RUNNING;
                    System.out.println("[Auction] Phiên " + auctionId + " đã đến giờ, chuyển sang RUNNING");
                    scheduleEndTime(); // Lên lịch tiếp nhịp 2
                }, delayToStart, TimeUnit.SECONDS);
            } else {
                this.status = AuctionStatus.RUNNING;
                scheduleEndTime();
            }
        } else if (status == AuctionStatus.RUNNING) {
            scheduleEndTime();
        }
    }

    private void scheduleEndTime() {
        long delayToEnd = Math.max(0, Duration.between(LocalDateTime.now(), endTime).getSeconds());
        scheduler.schedule(this::endAuction, delayToEnd, TimeUnit.SECONDS);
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
        // Logic Anti-sniping: Nếu có người đặt giá trong 30 giây cuối, cộng thêm 60 giây
        long secondsLeft = java.time.Duration.between(LocalDateTime.now(), this.endTime).getSeconds();
        if (secondsLeft <= 30 && secondsLeft > 0) {
            this.endTime = this.endTime.plusSeconds(60);
            
            // Hủy bộ đếm ngược cũ
            if (scheduler != null && !scheduler.isShutdown()) {
                scheduler.shutdownNow();
            }
            
            // Khởi động lại bộ đếm ngược mới
            this.scheduler = Executors.newSingleThreadScheduledExecutor();
            long newDelay = java.time.Duration.between(LocalDateTime.now(), this.endTime).getSeconds();
            scheduler.schedule(this::endAuction, newDelay, TimeUnit.SECONDS);
            
            System.out.println("Kích hoạt Anti-sniping! Phiên " + auctionId + " được gia hạn thêm 60 giây.");
        }

        // 3. Cập nhật người dẫn đầu
        this.currentHighestPrice = bidAmount;
        this.winningBid = new BidTransaction(bidderId, bidAmount);

        return true;
    }

    /**
     * Logic kết thúc phiên
     */
    public synchronized void endAuction()  {
        if (this.status != AuctionStatus.RUNNING) {
            return;
        }

        if (winningBid != null) {
            this.status = AuctionStatus.FINISHED;
            System.out.println("Phiên " + auctionId + " kết thúc. Người thắng: "
                    + winningBid.getBidderId() + " với giá " + winningBid.getBidAmount());
        } else {
            System.out.println("Phiên " + auctionId + " kết thúc. Không có ai trả giá.");
            this.status = AuctionStatus.CANCELLED; // Không ai mua thì hủy
        }

        if (scheduler != null && !scheduler.isShutdown()) {
            scheduler.shutdown();
        }

    }

    // Các hàm phụ trợ chuyển trạng thái sau khi thanh toán
    public void markAsPaid() {
        if (this.status == AuctionStatus.FINISHED && winningBid != null) {
            this.status = AuctionStatus.PAID;
        }
    }

    // Getters
    public long getItemId(){ return itemId;}
    public AuctionStatus getStatus() { return status; }
    public double getCurrentHighestPrice() { return currentHighestPrice; }
    public BidTransaction getWinningBid() { return winningBid; }
    public LocalDateTime getEndTime(){return  endTime;}
    public long getAuctionId(){return auctionId;}
    public long getSellerId(){return sellerId;}
    public Item getItem() { return item; }
    public String getType() { return type; }
    public LocalDateTime getStartTime() { return startTime; }
    public String getTitle() { return title; }
    public String getDescription() { return description; }
    public double getStartPrice() { return startPrice; }
    // Setters

    public void setType(String type) { this.type = type; }
    public void setStartPrice(double startPrice) { this.startPrice = startPrice; }
    public void setStartTime(LocalDateTime startTime) { this.startTime = startTime; }
    public void setSellerId(long sellerId) { this.sellerId = sellerId; }
    public void setItemId(long itemId) { this.itemId = itemId; }
    public void setDescription(String description) { this.description = description; }
    public void setCurrentHighestPrice(double price) { this.currentHighestPrice = price; }
    public void setAuctionId(long id) {
        if (auctionId!=0){
            throw new IllegalStateException("ID đã tồn tại và không thể thay đổi!");
        }
        auctionId = id;
    }
    public void setTitle(String title) { this.title = title; }
    public void setEndTime(LocalDateTime endTime) { this.endTime=endTime;}

    public synchronized void setStatus(AuctionStatus status) {
        this.status = status;
        // Nếu trạng thái mới là trạng thái kết thúc, chúng ta cần dừng scheduler
        if (status == AuctionStatus.FINISHED || status == AuctionStatus.CANCELLED || status == AuctionStatus.PAID) {
            if (scheduler != null && !scheduler.isShutdown()) {
                scheduler.shutdown();
                System.out.println("[Auction] Đã dừng scheduler cho phiên ID: " + auctionId + " do trạng thái chuyển sang: " + status);
            }
        }
    }
}
