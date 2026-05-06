package com.auction.common.models;

public class Item {
    private long id;
    private String title;
    private String description;
    private Double startPrice;
    private long sellerId;

    public Item(String title, String description, double startPrice, long sellerId) {
        this.title = title;
        this.description = description;
        this.startPrice = startPrice;
        this.sellerId = sellerId;
    }

    // Getters và Setters
    public String getTitle() { return title; }
    public String getDescription() { return description; }
    public double getStartPrice() { return startPrice; }
    public long getSellerId() { return sellerId; }
    public long getId() { return id; }
    public void setId(long id) { this.id = id; }
}
