package com.auction.server.repository;

import com.auction.common.models.User;
import java.io.*;
import java.util.*;

public class UserRepository {
    private static final String FILE_PATH = "users.dat";

    public void save(List<User> users) {
        try (ObjectOutputStream oos = new ObjectOutputStream(new FileOutputStream(FILE_PATH))) {
            oos.writeObject(users);
        } catch (IOException e) {
            System.err.println("Lỗi lưu file: " + e.getMessage());
        }
    }

    @SuppressWarnings("unchecked")
    // giúp ko hiện gạch chân vàng
    public List<User> load() {
        File file = new File(FILE_PATH);
        if (!file.exists()) return new ArrayList<>(); // Nếu chưa có file thì trả về list rỗng

        try (ObjectInputStream ois = new ObjectInputStream(new FileInputStream(FILE_PATH))) {
            return (List<User>) ois.readObject();
        } catch (IOException | ClassNotFoundException e) {
            return new ArrayList<>();
        }
    }
}