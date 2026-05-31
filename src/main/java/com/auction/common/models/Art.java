package com.auction.common.models;

public class Art extends Item{
    private String artistName;

    public Art(String title, String description, String artistName) {
        super(title, description);
        this.artistName = artistName;
    }

    public String getArtistName() { 
        return artistName; 
    }

    public void setArtistName(String artistName) { 
        this.artistName = artistName; 
    }

    public String getType() {
        return "ART";
    }

    public void printInfo() {
        System.out.println("[Tac Pham Nghe Thuat] " + getTitle() + " (Tac gia: " + getArtistName());
    }
}