package com.auction.common.models;

public class ItemFactory {
    public static Item createItem(String type, String title, String description, double startPrice, long sellerId, String extraInfo) {
        if (type.equalsIgnoreCase("Electronics")) {
            int warranty = 0;
            try { 
                warranty = Integer.parseInt(extraInfo); 
            } catch (Exception e) {
                System.out.println("Loi: So thang bao hanh phai la so nguyen!");
            }
            return new Electronics(title, description, startPrice, sellerId, warranty);
        } else if (type.equalsIgnoreCase("Art")) {
            return new Art(title, description, startPrice, sellerId, extraInfo);
        } else if (type.equalsIgnoreCase("Vehicle")) {
            return new Vehicle(title, description, startPrice, sellerId, extraInfo);
        }
        return null;
    }
}