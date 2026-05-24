package com.auction.common.models;

import java.io.Serializable;

public abstract class Item implements Serializable {
    private static final long serialVersionUID = 1L;

    private long itemId;
    private String title;
    private String description;

    public Item(String title, String description) {
        this.title = title;
        this.description = description;
    }

    public abstract String getType();

    public String getTitle() { 
        return title; 
    }

    public String getDescription() { 
        return description; 
    }

    public long getItemId() { return itemId;}

    public void setItemId(long id) { this.itemId = id; }

    public void setTitle(String title) { 
        this.title = title; 
    }

    public void setDescription(String description) { 
        this.description = description; 
    }

    public abstract void printInfo();
}