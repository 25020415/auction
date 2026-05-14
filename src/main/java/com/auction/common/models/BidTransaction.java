package com.auction.common.models;

import java.time.LocalDateTime;

public class BidTransaction {
    private final long bidderId;
    private final double bidAmount;
    private final LocalDateTime timeStamp;

    public BidTransaction(long bidderId, double bidAmount) {
        this.bidderId = bidderId;
        this.bidAmount = bidAmount;
        this.timeStamp = LocalDateTime.now();
    }

    public long getBidderId() { return bidderId; }
    public double getBidAmount() { return bidAmount; }
    public LocalDateTime getTimeStamp() { return timeStamp; }
}
