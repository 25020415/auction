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
        synchronized(userList) {
            for (User u : userList) {
                if (user.getUsername().equals(u.getUsername())) {
                    throw new AuthenticationException("Username đã tồn tại");
                }
            }
            user.setId(String.valueOf(userList.size() + 1));
            userList.add(user);
        }
        repository.save(userList);
        printUserList("Đăng kí");
        // lưu vào ổ cứng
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
                printUserList("Đăng nhập");
                return u;
            }
        }
        throw new AuthenticationException("Không tìm thấy tài khoản!");
    }

    private void printUserList(String action) {
        System.out.println("\n--- [SERVER LOG: " + action + "] ---");
        if (userList.isEmpty()) {
            System.out.println("Danh sách đang trống!");
        } else {
            // In tiêu đề cột cho dễ nhìn
            System.out.printf("%-5s | %-15s | %-10s | %-10s%n", "ID", "Username", "Password", "Role");
            System.out.println("-----------------------------------------------------");
            for (User u : userList) {
                System.out.printf("%-5s | %-15s | %-10s | %-10s%n",
                        u.getId(), u.getUsername(), "******", u.getRole()); // Password nên che bớt cho bảo mật
            }
        }
        System.out.println("--------------------------------------\n");
    }
}
