package com.auction.server.service;

import com.auction.common.models.User;
import com.auction.common.exceptions.AuthenticationException;

public class AuthService{
    private static AuthService instance;
    private User currentUser;
    private UserManager userManager;

    private AuthService() {
        this.userManager = UserManager.getInstance();
    }

    public static AuthService getInstance() {
        if (instance == null) instance = new AuthService();
        return instance;
    }

    public User login(String username, String password){
        try {
            User user= userManager.login(username,password);
            this.currentUser = user; // Ghi nhớ người dùng hiện tại
            System.out.println( username + " Đăng nhập thành công!");
            return user;
        } catch (AuthenticationException e) {
            // Có thể ghi log lỗi ở đây trước khi ném tiếp cho Controller
            throw e;
        }
    }

    public boolean register(User u) {
        try {
            // Tạo đối tượng User tương ứng với Role (Sử dụng tính Đa hình)
            // UserManager của em nên có hàm xử lý việc này
            boolean success = userManager.register(u);
            if (success) {
                System.out.println(u.getUsername()+" Đăng ký thành công!");
            }
            return success;
        } catch (AuthenticationException e) {
            throw e;
        }
    }

    public void logout() {
        // Chỉ thực hiện nếu có người dùng (tránh lỗi NullPointerException)
        if (currentUser != null) {
            System.out.println( currentUser.getUsername() + " đã đăng xuất.");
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
