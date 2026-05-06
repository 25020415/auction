package com.auction.server.service;


import com.auction.common.models.User;
import com.auction.server.repository.UserDAO;

public class UserManager {
    // Singleton
    private final UserDAO userDAO;

    private static class Holder {
        private static final UserManager INSTANCE = new UserManager();
    }

    private UserManager() {
        userDAO = UserDAO.getInstance();
    }
    // private constructor để bên ngoài ko thể gọi

    public static UserManager getInstance() {
        return Holder.INSTANCE;
    }

    //ĐĂNG KÝ
    public void register(User user) throws Exception {
        userDAO.register(user);
        // chỉ lo ghi danh vào DB
    }

    public User getUserDetails(String username) {
        // Gọi DAO để lấy thông tin
        return null;
    }
}
