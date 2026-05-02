package com.auction.common.models;

import java.time.LocalDateTime;

public class BidTransaction {
    private final String bidderId;
    private final double bidAmount;
    private final LocalDateTime timestamp;

    public BidTransaction(String bidderId, double bidAmount) {
        this.bidderId = bidderId;
        this.bidAmount = bidAmount;
        this.timestamp = LocalDateTime.now();
    }

    public String getBidderId() { return bidderId; }
    public double getBidAmount() { return bidAmount; }
    public LocalDateTime getTimestamp() { return timestamp; }
}
