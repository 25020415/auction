package com.auction.server.repository;

import com.auction.common.models.*;

import java.sql.*;
import java.io.*;

import com.auction.server.database.DBConnection;
import java.util.ArrayList;
import java.util.List;

import com.auction.common.models.UserFactory;

public class UserDAO{
    private static class Holder {
        private static final UserDAO INSTANCE = new UserDAO();
    }

    private UserDAO() {}

    public static UserDAO getInstance() {
        return Holder.INSTANCE;
    }

    public User login (String name,String pass) throws Exception {
        User user=getUserByUsername(name);
        if (user==null){
            throw new Exception("Tài khoản không tồn tại!");
        }
        if (user.getStatus() == UserStatus.BANNED) {
            throw new Exception("Tài khoản của bạn đang bị khóa!");
        }
        if (!user.getPassword().equals(pass)) {
            throw new Exception("Mật khẩu không chính xác!");
        }

        return user;
    }

    public void register(User user) throws Exception {
        if (getUserByUsername(user.getUsername()) != null) {
            throw new Exception("Tên đăng nhập đã tồn tại!");
        }
        String sql="INSERT INTO users(username,password,role) VALUES(?,?,?)";
        try(Connection conn = DBConnection.getConnection();
            PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, user.getUsername());
            ps.setString(2, user.getPassword());
            ps.setString(3, user.getRole().name());
            int query=ps.executeUpdate();
            if (query==0){
                throw new Exception("Đăng ký thất bại, vui lòng thử lại sau!");
            }
            try(ResultSet rs=ps.getGeneratedKeys()){
                if (rs.next()){
                    user.setId(rs.getLong(1));
                }
            }
            System.out.println("[UserDAO] Đăng ký thành công: " + user.getUsername());
        }
        catch(SQLException e){
            throw new Exception ("Lỗi kết nối!");
        }
    }

    // lấy chính xác 1 user theo username (dùng cho login, register để check trùng username)
    public User getUserByUsername(String username) throws Exception {
        String sql = "SELECT * FROM users WHERE username = ?";
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {

            stmt.setString(1, username);
            ResultSet rs = stmt.executeQuery();

            if (rs.next()) {
                return mapResultSetToUser(rs);
            }
        } catch (SQLException e) {
            e.printStackTrace();
            throw new Exception("Lỗi hệ thống cơ sở dữ liệu: " + e.getMessage());
        }
        return null;
    }

    // dùng cho admin để xóa tài khoản, hoặc tìm kiếm tài khoản để hiển thị ( hiện danh sách có tên na ná )
    public List<User> findUserByUsername(String username) throws Exception {
        List<User> userList = new ArrayList<>();
        String sql = "SELECT * FROM users WHERE username LIKE ?";
        // LIKE để kết hợp với % username % để tìm kiếm gần đúng, ví dụ admin sẽ nhập "an" để tìm tất cả user có tên chứa "an" như "thanh", "an", "quang"

        try (Connection conn = DBConnection.getConnection(); // Hàm lấy conn của em
             PreparedStatement stmt = conn.prepareStatement(sql)) {

            stmt.setString(1, "%" + username + "%"); // Thêm dấu % để tìm kiếm gần đúng
            ResultSet rs = stmt.executeQuery();

            while (rs.next()) {
                User user= mapResultSetToUser(rs);
                userList.add(user);
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
        return userList;
    }

    public void updateUserStatus(Long id, UserStatus status) throws Exception {
        String sql = "UPDATE users SET status = ? WHERE id = ?";

        try (Connection conn = DBConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {

            stmt.setString(1, status.name());
            stmt.setLong(2, id);

            int rowsAffected = stmt.executeUpdate();
            if (rowsAffected == 0) {
                throw new Exception("Lỗi hệ thống không thể cập nhật trạng thái người dùng!");
            }
        } catch (SQLException e) {
            e.printStackTrace();
            throw new Exception("Lỗi hệ thống không thể cập nhật trạng thái người dùng!");
        }
    }

    public User mapResultSetToUser(ResultSet rs) throws SQLException, Exception{
        long id=rs.getLong("id");
        String name=rs.getString("username");
        String pass=rs.getString("password");
        UserStatus status=UserStatus.valueOf(rs.getString("status"));
        Role role=Role.valueOf(rs.getString("role"));
<<<<<<< HEAD
        User user = UserFactory.createUser(id,name,pass,role);
        user.setStatus(rs.getString("status"));
        return user;
    }
    public User getUserById(long id) throws Exception {
        String sql = "SELECT * FROM users WHERE id = ?";
        try (java.sql.Connection conn = com.auction.server.database.DBConnection.getConnection();
             java.sql.PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, id);
            try (java.sql.ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return mapResultSetToUser(rs);
                }
            }
        }
        return null;
=======
        User user = UserFactory.createUser(id,name,pass,status,role);
        return user;
    }

    public List<User> getAllUsers() throws Exception {
        List<User> userList = new ArrayList<>();
        String sql = "SELECT * FROM users";

        try (Connection conn = DBConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {

            ResultSet rs = stmt.executeQuery();

            while (rs.next()) {
                User user= mapResultSetToUser(rs);
                userList.add(user);
            }
        } catch (SQLException e) {
            e.printStackTrace();
            throw new Exception("Lỗi hệ thống không thể lấy danh sách người dùng!");
        }
        return userList;
>>>>>>> c67791db3fe576080f93faa0838f0e30ae8d8808
    }
}