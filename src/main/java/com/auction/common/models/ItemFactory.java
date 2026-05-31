package com.auction.common.models;

import com.google.gson.Gson;

public class ItemFactory {
    private static final Gson gson = new Gson();

    public static Item createItem(String type, String title, String description, String extraInfoJson) {
        // Nếu chuỗi JSON trống, ta cho nó thành một cặp ngoặc nhọn rỗng "{}" để tránh lỗi NullPointerException
        if (extraInfoJson == null || extraInfoJson.trim().isEmpty()) {
            extraInfoJson = "{}";
        }

        try {
            if ("ELECTRONICS".equalsIgnoreCase(type)) {
                // Tự động đọc chuỗi JSON (ví dụ: {"warrantyMonths":12, "brand":"Sony"})
                // và đổ thẳng vào các thuộc tính tương ứng của Object Electronics
                Electronics electronics = gson.fromJson(extraInfoJson, Electronics.class);
                electronics.setTitle(title);
                electronics.setDescription(description);
                return electronics;

            } else if ("ART".equalsIgnoreCase(type)) {
                // Tự động đọc chuỗi JSON (ví dụ: {"artist":"Van Gogh", "material":"Sơn dầu"})
                Art art = gson.fromJson(extraInfoJson, Art.class);
                art.setTitle(title);
                art.setDescription(description);
                return art;

            } else if ("VEHICLE".equalsIgnoreCase(type)) {
                // Tự động đọc chuỗi JSON (ví dụ: {"engineType":"V8", "year":2024})
                Vehicle vehicle = gson.fromJson(extraInfoJson, Vehicle.class);
                vehicle.setTitle(title);
                vehicle.setDescription(description);
                return vehicle;
            }
        } catch (Exception e) {
            System.err.println("[ItemFactory] Lỗi parse dữ liệu extra_info của loại: " + type + ". Chi tiết: " + e.getMessage());
        }

        return null; // Trả về null nếu loại sản phẩm không hợp lệ
    }
}