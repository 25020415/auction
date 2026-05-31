package com.auction.server.service;


import com.auction.common.models.Role;
import com.auction.common.models.User;
import com.auction.common.models.UserStatus;
import com.auction.server.repository.UserDAO;

import java.util.List;
import java.util.logging.Logger;

public class UserManager {
    private static final Logger logger = Logger.getLogger(UserManager.class.getName());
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
        if (user==null || user.getUsername() == null || user.getUsername().isEmpty()
        || user.getPassword()==null || user.getPassword().isEmpty()){
            throw new Exception (" Thông tin không được để trống!");
        }
        userDAO.register(user);
        logger.info("[UserManager] Đã đăng ký thành công người dùng: " + user.getUsername());
    }

    public User login (String name, String pass) throws Exception{
        if (name == null || name.isEmpty() || pass == null || pass.isEmpty()) {
            throw new Exception (" Thông tin không được để trống!");
        }
        User user=userDAO.login(name,pass);
        logger.info("[UserManager] Người dùng " + name + " đã đăng nhập thành công.");
        return user;
    }

    public void banUser(User requester, long userId) throws Exception {
        if (requester.getRole() != Role.ADMIN) {
            throw new Exception("Bạn không có quyền khóa người dùng!");
        }
        if (requester.getId() == userId) {
            throw new Exception("Bạn không thể tự khóa tài khoản của chính mình!");
        }

        userDAO.updateUserStatus(userId, UserStatus.BANNED);

        // GỌI AUCTION SERVICE ĐỂ QUÉT VÀ DỌN DẸP DÂY CHUYỀN
        AuctionService.getInstance().processUserBan(userId);

        logger.info("[UserManager] Đã khóa thành công tài khoản có ID: " + userId);
    }

    public void unbanUser(User requester, long userId) throws Exception {
        if (requester.getRole() != Role.ADMIN) {
            throw new Exception("Bạn không có quyền mở khóa người dùng!");
        }
        // Gọi thẳng xuống DAO để update trạng thái thành ACTIVE
        userDAO.updateUserStatus(userId, UserStatus.ACTIVE);
        logger.info("[UserManager] Đã mở khóa thành công tài khoản có ID: " + userId);
    }

    public List<User> getAllUsers(User requester) throws Exception {
        if (requester.getRole() != Role.ADMIN) {
            throw new Exception("Bạn không có quyền xem danh sách người dùng!");
        }

        // 1. Lấy toàn bộ danh sách từ Database
        List<User> allUsers = userDAO.getAllUsers();

        // 2. Lọc danh sách: Chỉ giữ lại những User KHÔNG PHẢI là ADMIN
        List<User> filteredUsers = allUsers.stream()
                .filter(user -> user.getRole() != Role.ADMIN)
                .toList();

        return filteredUsers;
    }
}
