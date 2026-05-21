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
        if (user==null || user.getUserName() == null || user.getUserName().isEmpty()
        || user.getPassWord()==null || user.getPassWord().isEmpty()){
            throw new Exception (" Thông tin không được để trống!");
        }
        userDAO.register(user);
        System.out.println("[UserManager] Đã đăng ký thành công người dùng: " + user.getUserName());
    }

    public User login (String name, String pass) throws Exception{
        if (name == null || name.isEmpty() || pass == null || pass.isEmpty()) {
            throw new Exception (" Thông tin không được để trống!");
        }
        User user=userDAO.login(name,pass);
        System.out.println("[UserManager] Người dùng " + name + " đã đăng nhập thành công.");
        return user;
    }
}
