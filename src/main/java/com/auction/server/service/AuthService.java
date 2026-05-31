package com.auction.server.service;

import com.auction.common.models.Role;
import com.auction.common.models.User;
import com.auction.common.exceptions.AuthenticationException;
import com.auction.server.repository.UserDAO;

public class AuthService{
    private User currentUser; // Session riêng của mỗi Client
    private final UserManager userManager = UserManager.getInstance();

    public User login(String username, String password) throws Exception {
        // Xác thực qua DAO
        User user = userManager.login(username, password);
        if ("BANNED".equals(user.getStatus())) {
            throw new Exception("Loi: Tai khoan cua ban da bi khoa!");
        }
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

    public boolean isAdmin() {
        return currentUser != null && Role.ADMIN==currentUser.getRole();
    }

    public boolean isSeller() {
        return currentUser != null && Role.SELLER == currentUser.getRole();
    }

    public boolean isBidder() {
        return currentUser != null && Role.BIDDER==currentUser.getRole();
    }
}
