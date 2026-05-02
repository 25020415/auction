package com.auction.common.models;

import com.auction.common.exceptions.AuctionClosedException;
import com.auction.common.exceptions.InvalidBidException;

import java.time.LocalDateTime;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

public class Auction {
    private final String auctionId;
    private final String itemId;
    private double currentHighestPrice;
    private BidTransaction winningBid;
    private AuctionStatus status;
    private LocalDateTime endTime;

    // Bộ đếm ngược chạy ngầm
    private ScheduledExecutorService scheduler;

    public Auction(String auctionId, String itemId, double startingPrice, long durationInSeconds) {
        this.auctionId = auctionId;
        this.itemId = itemId;
        this.currentHighestPrice = startingPrice;
        this.status = AuctionStatus.OPEN;
        this.winningBid = null;

        // Tính toán thời gian kết thúc
        this.endTime = LocalDateTime.now().plusSeconds(durationInSeconds);
        this.scheduler = Executors.newScheduledThreadPool(1);
    }

    // Hàm đổi trạng thái sang RUNNING và bắt đầu đếm ngược
    public void startAuction() {
        this.status = AuctionStatus.RUNNING;
        long delay = java.time.Duration.between(LocalDateTime.now(), endTime).getSeconds();

        // Lên lịch tự động gọi hàm endAuction() sau khoảng thời gian delay
        scheduler.schedule(this::endAuction, delay, TimeUnit.SECONDS);
    }

    /**
     * Logic đặt giá (Thread-safe)
     * Từ khóa 'synchronized' đảm bảo tính toàn vẹn dữ liệu khi nhiều người giành giật.
     */
    public synchronized boolean placeBid(String bidderId, double bidAmount)
            throws AuctionClosedException, InvalidBidException {

        // 1. Kiểm tra trạng thái
        if (this.status != AuctionStatus.RUNNING) {
            throw new AuctionClosedException("Phiên đấu giá không trong trạng thái hoạt động!");
        }

        // 2. Kiểm tra tính hợp lệ của giá đấu
        if (bidAmount <= this.currentHighestPrice) {
            throw new InvalidBidException("Giá đặt (" + bidAmount + ") phải cao hơn giá hiện tại (" + currentHighestPrice + ")");
        }

        // 3. Cập nhật người dẫn đầu
        this.currentHighestPrice = bidAmount;
        this.winningBid = new BidTransaction(bidderId, bidAmount);

        // Ghi chú: Ở hệ thống thực tế, chỗ này sẽ gọi hàm notifyObservers()
        // để gửi Realtime Update qua Socket cho Client.

        return true;
    }

    /**
     * Logic kết thúc phiên
     */
    public synchronized void endAuction() {
        if (this.status == AuctionStatus.RUNNING) {
            this.status = AuctionStatus.FINISHED;

            if (winningBid != null) {
                System.out.println("Phiên " + auctionId + " kết thúc. Người thắng: "
                        + winningBid.getBidderId() + " với giá " + winningBid.getBidAmount());
            } else {
                System.out.println("Phiên " + auctionId + " kết thúc. Không có ai trả giá.");
                this.status = AuctionStatus.CANCELED; // Không ai mua thì hủy
            }

            // Dọn dẹp luồng chạy ngầm
            scheduler.shutdown();
        }
    }

    // Các hàm phụ trợ chuyển trạng thái sau khi thanh toán
    public void markAsPaid() {
        if (this.status == AuctionStatus.FINISHED && winningBid != null) {
            this.status = AuctionStatus.PAID;
        }
    }

    // Getters...
    public AuctionStatus getStatus() { return status; }
    public double getCurrentHighestPrice() { return currentHighestPrice; }
    public BidTransaction getWinningBid() { return winningBid; }
}
