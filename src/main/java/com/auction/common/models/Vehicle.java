package com.auction.common.models;

public class Vehicle extends Item {
    private String brand;

    public Vehicle(String title, String description, String brand) {
        super(title, description);
        this.brand = brand;
    }

    public String getBrand() { 
        return brand; 
    }

    public void setBrand(String brand) { 
        this.brand = brand; 
    }

    public String getType() {
        return "VEHICLE";
    }
    @Override
    public void printInfo() {
        System.out.println("[Phuong Tien] " + getTitle() + " (Hang: " + getBrand() + ") - Mo ta: " + getDescription());
    }
}