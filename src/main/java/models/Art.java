package models;

import java.time.LocalDateTime;

public class Art extends Item {
    private String artistName;

    public Art(String id, String name, String description, double startingPrice, LocalDateTime startTime, LocalDateTime endTime, String artistName) throws InvalidPriceException {
        super(id, name, description, startingPrice, startTime, endTime);
        this.artistName = artistName;
    }

    public String getArtistName() { return artistName; }
    public void setArtistName(String artistName) { this.artistName = artistName; }

    @Override
    public void printInfo() {
        System.out.println("[Tac Pham Nghe Thuat]: " + name + " (Tac gia: " + artistName + ") - Gia hien tai: " + currentPrice);
    }
}