package com.auction.common.models;

public class Art extends Item{
    private String artistName;

    public Art(String title, String description, double startPrice, long sellerId, String artistName) {
        super(title, description, startPrice, sellerId);
        this.artistName = artistName;
    }

    public String getArtistName() { 
        return artistName; 
    }

    public void setArtistName(String artistName) { 
        this.artistName = artistName; 
    }

    public void printInfo() {
        System.out.println("[Tac Pham Nghe Thuat] " + getTitle() + " (Tac gia: " + getArtistName() + ") - Nguoi ban ID: " + getSellerId());
    }
}