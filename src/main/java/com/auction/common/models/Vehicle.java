package com.auction.common.models;

public class Vehicle extends Item {
    private String brand;

    public Vehicle(String title, String description, double startPrice, long sellerId, String brand) {
        super(title, description, startPrice, sellerId);
        this.brand = brand;
    }

    public String getBrand() { 
        return brand; 
    }

    public void setBrand(String brand) { 
        this.brand = brand; 
    }

    @Override
    public void printInfo() {
        System.out.println("[Phuong Tien] " + getTitle() + " (Hang: " + getBrand() + ") - Nguoi ban ID: " + getSellerId());
    }
}