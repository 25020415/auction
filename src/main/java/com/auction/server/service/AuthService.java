package com.auction.server.service;

import com.auction.common.models.User;
import com.auction.common.exceptions.AuthenticationException;
import com.auction.server.repository.UserDAO;

public class AuthService{
    private static AuthService instance;
    private User currentUser;
    private final UserDAO userDAO; //

    private AuthService() {
        userDAO = UserDAO.getInstance();
    }

    public static AuthService getInstance() {
        if (instance == null) instance = new AuthService();
        return instance;
    }

    //ĐĂNG KÝ
    public synchronized boolean register(User user){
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
            currentUser = user;
            return user;
        }
        else{
            throw new AuthenticationException("Không tìm được tài khoản");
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
