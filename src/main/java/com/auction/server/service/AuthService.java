package com.auction.server.service;

import com.auction.common.models.User;
import com.auction.common.exceptions.AuthenticationException;
import com.auction.server.repository.UserDAO;

public class AuthService{
    private User currentUser; // Session riêng của mỗi Client
    private final UserDAO userDAO = UserDAO.getInstance();

    public User login(String username, String password) throws Exception {
        // Xác thực qua DAO
        User user = userDAO.login(username, password);
        // Nếu thành công, giữ lại làm Session cho riêng kết nối này
        this.currentUser = user;
        return user;
    }

public void logout() {
        // Chỉ thực hiện nếu có người dùng (tránh lỗi NullPointerException)
        if (currentUser != null) {
            this.currentUser = null; // Xóa trạng thái đăng nhập
        }
    }

    public User getCurrentUser() {
        return currentUser;
    }

    // Kiểm tra xem có ai đang online không
    public boolean isLoggedIn() {
        return currentUser != null;
    }

    // Kiểm tra quyền Admin (Quản lý hệ thống)
    public boolean isAdmin() {
        return currentUser != null && "ADMIN".equals(currentUser.getRole());
    }

    // Kiểm tra quyền Seller (Người bán hàng)
    public boolean isSeller() {
        return currentUser != null && "SELLER".equals(currentUser.getRole());
    }

    // Kiểm tra quyền Bidder (Người đi đấu giá)
    public boolean isBidder() {
        return currentUser != null && "BIDDER".equals(currentUser.getRole());
    }
}
