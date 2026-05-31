package com.auction.common.models;

import java.time.LocalDateTime;
import java.io.Serializable;

public class BidTransaction implements Serializable{
    private final long bidderId;
    private String bidderName;
    private final double bidAmount;
    private LocalDateTime timeStamp;

    public BidTransaction(long bidderId, double bidAmount) {
        this.bidderId = bidderId;
        this.bidAmount = bidAmount;
        this.timeStamp = LocalDateTime.now();
    }

    public long getBidderId() { return bidderId; }
    public double getBidAmount() { return bidAmount; }
    public LocalDateTime getTimeStamp() { return timeStamp; }
    public String getBidderName() { return bidderName; }
    public void setBidderName(String bidderName) { this.bidderName = bidderName; }
    public void setTimeStamp(LocalDateTime time) { this.timeStamp = time; }
}
