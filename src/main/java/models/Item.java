package models;

import java.io.Serializable;
import java.time.LocalDateTime;

public abstract class Item implements Serializable {
    private static final long serialVersionUID = 1L;

    protected String id;
    protected String name;
    protected String description;
    protected double startingPrice;
    protected double currentPrice;
    protected LocalDateTime startTime;
    protected LocalDateTime endTime;

    public Item(String id, String name, String description, double startingPrice, LocalDateTime startTime, LocalDateTime endTime) throws InvalidPriceException {
        if (startingPrice < 0) {
            throw new InvalidPriceException("Loi: Gia khoi diem khong duoc am!");
        }
        this.id = id;
        this.name = name;
        this.description = description;
        this.startingPrice = startingPrice;
        this.currentPrice = startingPrice; 
        this.startTime = startTime;
        this.endTime = endTime;
    }

    public String getId() { return id; }
    public String getName() { return name; }
    public String getDescription() { return description; }
    public double getStartingPrice() { return startingPrice; }
    public double getCurrentPrice() { return currentPrice; }
    public LocalDateTime getStartTime() { return startTime; }
    public LocalDateTime getEndTime() { return endTime; }

    public void setId(String id) { this.id = id; }
    public void setName(String name) { this.name = name; }
    public void setDescription(String description) { this.description = description; }
    public void setStartingPrice(double startingPrice) throws InvalidPriceException {
        if (startingPrice < 0) {
            throw new InvalidPriceException("Loi: Gia khoi diem khong duoc am!");
        }
        this.startingPrice = startingPrice;
    }
    public void setCurrentPrice(double currentPrice) { this.currentPrice = currentPrice; }
    public void setStartTime(LocalDateTime startTime) { this.startTime = startTime; }
    public void setEndTime(LocalDateTime endTime) { this.endTime = endTime; }

    public abstract void printInfo();
}