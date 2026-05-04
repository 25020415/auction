package com.auction.server.service;

import com.auction.common.models.User;
import com.auction.common.exceptions.AuthenticationException;
import com.auction.server.repository.UserDAO;

public class UserManager {
    // Singleton

    private static UserManager instance;
    private final UserDAO userDAO;

    private UserManager() {
        userDAO = UserDAO.getInstance();
    }
    // private constructor để bên ngoài ko thể gọi

    public static UserManager getInstance() {
        if (instance == null) {
            instance = new UserManager();
        }
        return instance;
    }
    //ĐĂNG KÝ
    public boolean register(User user){
        if (user == null ||
                user.getUsername() == null || user.getUsername().trim().isEmpty() ||
                user.getPassword() == null || user.getPassword().trim().isEmpty()){
            throw new IllegalArgumentException("Thông tin không được để trống!");
        }
        boolean isSuccess= userDAO.register(user);
        return  isSuccess;
    }

    public User login ( String username, String password){
        if (username == null || username.trim().isEmpty() || password == null || password.trim().isEmpty()){
            throw new IllegalArgumentException("Dữ liệu đầu vào không hợp lệ");
        }
        User user = userDAO.login(username, password);
        if (user != null){
            return user;
        }
        else{
            throw new AuthenticationException("Không tìm được tài khoản");
        }
    }
}
