package models;

import java.time.LocalDateTime;

public class ItemFactory {
    public static Item createItem(String type, String id, String name, String description, double startingPrice, LocalDateTime startTime, LocalDateTime endTime, String extraInfo) throws InvalidPriceException {
        
        if (type.equalsIgnoreCase("Electronics")) {
            int warranty = 0;
            try {
                warranty = Integer.parseInt(extraInfo);
            } catch (NumberFormatException e) {
                System.out.println("Loi: so thang bao hanh phai la so nguyen!");
            }
            return new Electronics(id, name, description, startingPrice, startTime, endTime, warranty);
            
        } else if (type.equalsIgnoreCase("Art")) {
            return new Art(id, name, description, startingPrice, startTime, endTime, extraInfo);
            
        } else if (type.equalsIgnoreCase("Vehicle")) {
            return new Vehicle(id, name, description, startingPrice, startTime, endTime, extraInfo);
        }
        
        throw new IllegalArgumentException("Loai san pham khong hop le!");
    }
}
