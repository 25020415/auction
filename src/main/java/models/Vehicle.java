package models;

import java.time.LocalDateTime;

public class Vehicle extends Item {
    private String brand;

    public Vehicle(String id, String name, String description, double startingPrice, LocalDateTime startTime, LocalDateTime endTime, String brand) throws InvalidPriceException {
        super(id, name, description, startingPrice, startTime, endTime);
        this.brand = brand;
    }

    public String getBrand() { return brand; }
    public void setBrand(String brand) { this.brand = brand; }

    @Override
    public void printInfo() {
        System.out.println("[Phuong tien]: " + name + " (Hang: " + brand + ") - Gia hien tai: " + currentPrice);
    }
}