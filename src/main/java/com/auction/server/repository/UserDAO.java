package com.auction.server.repository;

import com.auction.common.models.User;

import java.io.*;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public class UserDAO{
    private static final Map<String, User> userTable = new ConcurrentHashMap<>();
    private static final String FILE_PATH = "users.dat";

    private static class Holder {
        private static final UserDAO INSTANCE = new UserDAO();
    }

    private UserDAO() {
        loadDataFromFile();
    }

    public static UserDAO getInstance() {
        return Holder.INSTANCE;
    }

    public User login (String name,String pass) throws Exception{
        User user=userTable.get(name);
        if (user==null){
            throw new Exception("Tài khoản không tồn tại!");
        }
        if(!user.getPassWord().equals(pass)){
            throw new Exception("Mật khẩu không chính xác!");
        }
        return user;
    }

    public synchronized void register ( User user) throws Exception {
        if (user == null) {
            throw new Exception("Dữ liệu người dùng không hợp lệ!");
        }

        if (userTable.containsKey(user.getUserName())){
            throw new Exception ("Tên người dùng đã tồn tại!");
        }
        if (user.getId() <= 0) {
            user.setId((long)userTable.size() + 1);
        }
        userTable.put(user.getUserName(), user);
        saveDataToFile(); // Lưu lại vào file sau khi đăng ký thành công
    }

    private void loadDataFromFile() {
        File file = new File(FILE_PATH);
        if (!file.exists()) return;

        try (ObjectInputStream ois = new ObjectInputStream(new FileInputStream(file))) {
            Map<String, User> loadedData = (Map<String, User>) ois.readObject();
            userTable.clear();
            userTable.putAll(loadedData);
            System.out.println("[UserDAO] Đã nạp " + userTable.size() + " người dùng từ file.");
        } catch (Exception e) {
            System.err.println("[UserDAO] Lỗi nạp dữ liệu: " + e.getMessage());
        }
    }

    private synchronized void saveDataToFile() {
        try (ObjectOutputStream oos = new ObjectOutputStream(new FileOutputStream(FILE_PATH))) {
            oos.writeObject(new ConcurrentHashMap<>(userTable));
        } catch (IOException e) {
            System.err.println("[UserDAO] Lỗi lưu dữ liệu: " + e.getMessage());
        }
    }

}