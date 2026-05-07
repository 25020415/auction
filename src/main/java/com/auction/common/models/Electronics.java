package com.auction.common.models;

public class Electronics extends Item {
    private int warrantyMonths;

    public Electronics(String title, String description, double startPrice, long sellerId, int warrantyMonths) {
        super(title, description, startPrice, sellerId);
        this.warrantyMonths = warrantyMonths;
    }

    public int getWarrantyMonths() { 
        return warrantyMonths; 
    }

    public void setWarrantyMonths(int warrantyMonths) { 
        this.warrantyMonths = warrantyMonths; 
    }

    @Override
    public void printInfo() {
        System.out.println("[Do Dien Tu] " + getTitle() + " - Gia: " + getStartPrice() + " - Nguoi ban ID: " + getSellerId() + " - Bao hanh: " + getWarrantyMonths() + " thang");
    }
}