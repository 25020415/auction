package models;

import java.time.LocalDateTime;

public class Electronics extends Item {
    private int warrantyMonths;

    public Electronics(String id, String name, String description, double startingPrice, LocalDateTime startTime, LocalDateTime endTime, int warrantyMonths) throws InvalidPriceException {
        super(id, name, description, startingPrice, startTime, endTime);
        this.warrantyMonths = warrantyMonths;
    }

    public int getWarrantyMonths() { return warrantyMonths; }
    public void setWarrantyMonths(int warrantyMonths) { this.warrantyMonths = warrantyMonths; }

    @Override
    public void printInfo() {
        System.out.println("[Do Dien Tu]: " + name + " - Gia hien tai: " + currentPrice + " - Bao hanh: " + warrantyMonths + " thang");
    }
}