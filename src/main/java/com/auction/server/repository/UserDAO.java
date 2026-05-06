package com.auction.server.repository;

import com.auction.common.models.*;
import com.auction.server.database.DBConnection;

import java.sql.*;

public class UserDAO {
    private static UserDAO instance;

    private UserDAO() {
    }

    public static UserDAO getInstance() {
        if (instance == null) {
            instance = new UserDAO();
        }
        return instance;
    }

    public User login(String inputName, String pass) {
        // 1. Tạo khung câu lệnh với dấu ?
        String sql = "SELECT * FROM users WHERE username = ? AND password = ? ";

        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            // 2. Điền dữ liệu vào dấu ?
            ps.setString(1, inputName);
            ps.setString(2, pass);

            // 3. Thực thi
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    long id = rs.getLong("id");
                    String username = rs.getString("username");
                    String password = rs.getString("password");
                    String r = rs.getString("role");
                    Role role = Role.valueOf(r);
                    User user;
                    return switch (role) {
                        case ADMIN -> new Admin(id, username, password);
                        case BIDDER -> new Bidder(id, username, password);
                        case SELLER -> new Seller(id, username, password);
                    };
                }
            }
        } catch (Exception e) {
            e.printStackTrace();
            return null;
        }
        return null;
    }

    public boolean register(User user) {
        // 1. Câu lệnh SQL để thêm mới
        // Lưu ý: Cột 'id' thường là AUTO_INCREMENT nên không cần truyền vào
        String sql = "INSERT INTO users (username, password, role) VALUES (?, ?, ?)";

        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {

            // 2. Điền dữ liệu từ đối tượng User vào dấu ?
            ps.setString(1, user.getUsername());
            ps.setString(2, user.getPassword());

            // Lấy tên của Enum Role (ví dụ: "ADMIN", "BIDDER") để lưu vào DB
            ps.setString(3, user.getRole().name());

            // 3. Thực thi lệnh INSERT
            int rowsAffected = ps.executeUpdate();

            // Nếu số dòng bị ảnh hưởng > 0 tức là đã thêm thành công
            if (rowsAffected > 0) {
                try (ResultSet rs = ps.getGeneratedKeys()) {
                    if (rs.next()) {
                        user.setId(rs.getLong(1));
                    }
                }
                return true;
            }

        } catch (SQLException e) {
            // Nếu lỗi do trùng Username (vì cột username nên để UNIQUE trong DB)
            System.err.println("Lỗi đăng ký: Có thể Username đã tồn tại!");
            e.printStackTrace();
            return false;
        } catch (Exception e) {
            e.printStackTrace();
            return false;
        }
        return false;
    }
}
