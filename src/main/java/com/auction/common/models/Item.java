package com.auction.common.models;

import java.io.Serializable;

public abstract class Item implements Serializable {
    private static final long serialVersionUID = 1L;

    private long id;
    protected String title;
    protected String description;
    protected double startPrice;
    protected long sellerId;
    protected double currentPrice; 

    public Item(String title, String description, double startPrice, long sellerId) {
        this.title = title;
        this.description = description;
        this.startPrice = startPrice;
        this.sellerId = sellerId;
        this.currentPrice = startPrice; 
    }

    public String getTitle() { 
        return title; 
    }

    public String getDescription() { 
        return description; 
    }

    public double getStartPrice() { 
        return startPrice; 
    }

    public long getSellerId() { 
        return sellerId; 
    }

    public double getCurrentPrice() { 
        return currentPrice; 
    }

    public long getItemId() { return id;}

    public void setItemId(long id) { this.id = id; }

    public void setTitle(String title) { 
        this.title = title; 
    }

    public void setDescription(String description) { 
        this.description = description; 
    }

    public void setStartPrice(double startPrice) { 
        this.startPrice = startPrice; 
    }

    public void setSellerId(long sellerId) { 
        this.sellerId = sellerId; 
    }

    public void setCurrentPrice(double currentPrice) { 
        this.currentPrice = currentPrice; 
    }

    public abstract void printInfo();
}