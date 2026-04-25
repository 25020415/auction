package com.auction.server.service;

import com.auction.common.models.User;
import com.auction.common.exceptions.AuthenticationException;
import com.auction.server.repository.UserRepository;

import java.util.*;

public class UserManager {
    // Singleton

    private static UserManager instance;
    private List<User> userList;
    // lưu trữ danh sách user
    private UserRepository repository; // Thêm repository

    private UserManager() {
        repository = new UserRepository();
        userList = repository.load(); // Load dữ liệu cũ lên ngay khi mở App
    }
    // private constructor để bên ngoài ko thể gọi

    public static UserManager getInstance() {
        if (instance == null) {
            instance = new UserManager();
        }
        return instance;
    }
    //ĐĂNG KÝ
    public boolean register(User user) {
        // Truyền User vì muốn đưa User vô list ( tất cả thông tin )
        // Kiểm tra xem username đã tồn tại chưa trước khi thêm
        if (user == null || user.getUsername() == null || user.getPassword() == null) {
            throw new IllegalArgumentException("User và Pasword không được để trống!");
        }

        for (User u : userList) {
            if (user.getUsername().equals(u.getUsername())){
                throw new AuthenticationException("Username đã tồn tại");
            }
        }
        userList.add(user);
        return true;
    }

    // ĐĂNG NHẬP
    public User login(String username, String password) {
        // Ko dùng User vì chỉ cần kiểm tra username, password, ko cần thông tin khác
        // lúc này chưa tạo đc User -> gọi user thì phải tạo 1 object giả -> cồng kềnh

        if (username == null || password == null) {
            throw new IllegalArgumentException("User và Pasword không được để trống!");
        }

        for (User u : userList) {
            if (username.equals(u.getUsername())&& (password.equals(u.getPassword()))){
                return u;
            }
        }
        throw new AuthenticationException("Không tìm thấy tài khoản!");
    }
}
