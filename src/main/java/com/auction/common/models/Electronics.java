package com.auction.common.models;

public class Electronics extends Item {
    private int warrantyMonths;

    public Electronics(String title, String description, int warrantyMonths) {
        super(title, description);
        this.warrantyMonths = warrantyMonths;
    }

    public int getWarrantyMonths() { 
        return warrantyMonths; 
    }

    public void setWarrantyMonths(int warrantyMonths) { 
        this.warrantyMonths = warrantyMonths; 
    }

    public String getType() {
        return "ELECTRONICS";
    }

    @Override
    public void printInfo() {
        System.out.println("[Do Dien Tu] " + getTitle() + " - Gia: " + " - Bao hanh: " + getWarrantyMonths() + " thang");
    }
}