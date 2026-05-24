package com.auction.server.repository;

import com.auction.common.models.*;
import com.auction.server.database.DBConnection;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.util.ArrayList;
import java.util.List;

public class ItemRepository {

    public static synchronized void saveItem(Item item) {
        String sql = "INSERT INTO items (title, description, start_price, seller_id, type, extra_info) VALUES (?, ?, ?, ?, ?, ?)";

        try (Connection conn = DBConnection.getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql)) {

            pstmt.setString(1, item.getTitle());
            pstmt.setString(2, item.getDescription());
            pstmt.setDouble(3, item.getStartPrice());
            pstmt.setLong(4, item.getSellerId());

            String type = item.getClass().getSimpleName();
            pstmt.setString(5, type);

            String extraInfo = "";
            if (item instanceof Art) {
                extraInfo = ((Art) item).getArtistName();
            } else if (item instanceof Electronics) {
                extraInfo = String.valueOf(((Electronics) item).getWarrantyMonths());
            } else if (item instanceof Vehicle) {
                extraInfo = ((Vehicle) item).getBrand();
            }
            pstmt.setString(6, extraInfo);

            pstmt.executeUpdate();
            System.out.println("[DATABASE] Đã lưu sản phẩm: " + item.getTitle() + " vào MySQL thành công!");

        } catch (Exception e) {
            System.err.println("[DATABASE] Lỗi khi ghi vào MySQL: " + e.getMessage());
        }
    }

    public static synchronized List<Item> getAllItems() {
        List<Item> itemList = new ArrayList<>();
        String sql = "SELECT * FROM items";

        try (Connection conn = DBConnection.getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql);
             ResultSet rs = pstmt.executeQuery()) {

            while (rs.next()) {
                String title = rs.getString("title");
                String description = rs.getString("description");
                double startPrice = rs.getDouble("start_price");
                long sellerId = rs.getLong("seller_id");
                String type = rs.getString("type");
                String extraInfo = rs.getString("extra_info");

                Item item = ItemFactory.createItem(type, title, description, startPrice, sellerId, extraInfo);
                if (item != null) {
                    itemList.add(item);
                }
            }
        } catch (Exception e) {
            System.err.println("[DATABASE] Lỗi đọc MySQL: " + e.getMessage());
        }
        return itemList;
    }
    // === BỔ SUNG: HÀM CẬP NHẬT SẢN PHẨM ===
    public static synchronized void updateItem(Item item) throws Exception {
        String sql = "UPDATE items SET title=?, description=?, start_price=?, extra_info=? WHERE id=?";
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql)) {

            pstmt.setString(1, item.getTitle());
            pstmt.setString(2, item.getDescription());
            pstmt.setDouble(3, item.getStartPrice());
            
            String extraInfo = "";
            if (item instanceof Art) extraInfo = ((Art) item).getArtistName();
            else if (item instanceof Electronics) extraInfo = String.valueOf(((Electronics) item).getWarrantyMonths());
            else if (item instanceof Vehicle) extraInfo = ((Vehicle) item).getBrand();
            
            pstmt.setString(4, extraInfo);
            pstmt.setLong(5, item.getItemId());

            int rows = pstmt.executeUpdate();
            if (rows == 0) throw new Exception("Không tìm thấy sản phẩm trong kho để cập nhật!");
            System.out.println("[DATABASE] Đã cập nhật sản phẩm ID: " + item.getItemId());
        }
    }

    // === BỔ SUNG: HÀM XÓA SẢN PHẨM ===
    public static synchronized void deleteItem(long itemId) throws Exception {
        String sql = "DELETE FROM items WHERE id=?";
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql)) {
            pstmt.setLong(1, itemId);
            pstmt.executeUpdate();
            System.out.println("[DATABASE] Đã xóa sản phẩm ID: " + itemId);
        }
    }
}