package com.auction.server.repository;

import com.auction.common.models.*;

import java.sql.*;
import java.io.*;

import com.auction.server.database.DBConnection;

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
        if (!user.getPassWord().equals(pass)) {
            throw new Exception("Mật khẩu không chính xác!");
        }

        return user;
    }

    public void register(User user) throws Exception {
        if (getUserByUsername(user.getUserName()) != null) {
            throw new Exception("Tên đăng nhập đã tồn tại!");
        }
        String sql="INSERT INTO users(username,password,role) VALUES(?,?,?)";
        try(Connection conn = DBConnection.getConnection();
            PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, user.getUserName());
            ps.setString(2, user.getPassWord());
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
            System.out.println("[UserDAO] Đăng ký thành công: " + user.getUserName());
        }
        catch(SQLException e){
            throw new Exception ("Lỗi kết nối!");
        }
    }

    public User getUserByUsername(String username) throws Exception {
        String sql="SELECT * FROM users WHERE username=?";
        try( Connection conn=DBConnection.getConnection();
        PreparedStatement ps=conn.prepareStatement(sql)){
            ps.setString(1, username);
            try(ResultSet rs=ps.executeQuery()){
                if (rs.next()){
                    return mapResultSetToUser(rs);
                }
            }
        }catch (SQLException e) {
            throw new Exception("Lỗi khi tìm người dùng: " + e.getMessage());
        }
        return null;
    }

    public User mapResultSetToUser(ResultSet rs) throws SQLException, Exception{
        long id=rs.getLong("id");
        String name=rs.getString("username");
        String pass=rs.getString("password");
        Role role=Role.valueOf(rs.getString("role"));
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
    }
}