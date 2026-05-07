package com.auction.test;

import com.auction.client.network.SocketClient;
import com.auction.common.models.*;

public class MainTest {
    public static void main(String[] args) {
        SocketClient socketClient = SocketClient.getInstance();

        System.out.println("--- BẮT ĐẦU TEST HỆ THỐNG ---");

        // 1. Test Đăng ký
        System.out.println("\n1. Test Đăng ký:");
        try {
            // Đăng ký Bidder
            String reg1 = socketClient.sendRegisterRequest("UPRIZE", "2026", "BIDDER");
            System.out.println("Đăng ký Bidder: " + reg1);

            // Đăng ký Seller
            String reg2 = socketClient.sendRegisterRequest("UPRIZE1", "2026", "SELLER");
            System.out.println("Đăng ký Seller: " + reg2);

            // Đăng ký trùng (sẽ lỗi)
            String reg3 = socketClient.sendRegisterRequest("UPRIZE", "2026", "BIDDER");
            System.out.println("Đăng ký lại UPRIZE: " + reg3);
        }
        catch (Exception e) {
            System.out.println("Lỗi đăng ký: " + e.getMessage());
        }

        // 2. Test Đăng nhập
        System.out.println("\n2. Test Đăng nhập:");
        try {
            // Đăng nhập
            User loggedInUser = socketClient.sendLoginRequest("UPRIZE", "2026");

            if (loggedInUser != null) {
                System.out.println("Đã đăng nhập thành công cho: " + loggedInUser.getUserName());
                System.out.println("Loại tài khoản: " + loggedInUser.getClass().getSimpleName());
                System.out.println("Role: " + loggedInUser.getRole());
            }
        } catch (Exception e) {
            System.out.println("Lỗi đăng nhập: " + e.getMessage());
        }

        // 3. Test Đăng xuất
        System.out.println("\n3. Test Đăng xuất:");
        try {
            socketClient.sendLogoutRequest();
            System.out.println("Đã đăng xuất thành công!");
        } catch (Exception e) {
            System.out.println("Lỗi đăng xuất: " + e.getMessage());
        }

        System.out.println("\n--- KẾT THÚC TEST ---");
    }
}
