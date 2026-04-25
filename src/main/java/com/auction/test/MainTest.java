package com.auction.test;

import com.auction.common.exceptions.AuthenticationException;
import com.auction.common.models.*;
import com.auction.server.service.AuthService;

public class MainTest {
    public static void main(String[] args) {
        AuthService authService = AuthService.getInstance();

        System.out.println("--- BẮT ĐẦU TEST HỆ THỐNG ---");

        // 1. Chuẩn bị đối tượng User trước (vì register nhận User chứ không nhận String)
        // Lưu ý: Constructor của em phải khớp với các tham số này
        User u1 = new Bidder("01", "UPRIZE", "2026", 500.0);
        User u2 = new Seller ("02", "UPRIZE1", "2026");

        // 2. Test Đăng ký
        System.out.println("\n1. Test Đăng ký:");
        // TRUYỀN CẢ ĐỐI TƯỢNG u1 VÀO ĐÂY
        try {
            boolean reg1 = authService.register(u1);
            boolean reg3 = authService.register(u2);
            boolean reg2 = authService.register(u1);
        }
        catch (AuthenticationException e) {
            // Nếu trùng tên, nó sẽ nhảy vào đây thay vì làm sập chương trình
            System.out.println("Thông báo: " + e.getMessage());
        }

        // 3. Test Đăng nhập (Vẫn dùng String username, password như cũ)
        System.out.println("\n2. Test Đăng nhập:");
        try {
            // Đăng ký xong gọi login luôn cho đúng kịch bản "vào luôn"
            authService.login("UPRIZ", "2026");


            if (authService.isLoggedIn()) {
                System.out.println("Đã đăng nhập thành công cho: " + authService.getCurrentUser().getUsername());
                System.out.println("Quyền hiện tại là Bidder: " + authService.isBidder());
            }
        } catch (Exception e) {
            System.out.println("Lỗi login: " + e.getMessage());
        }

        // 4. Test Đăng xuất
        System.out.println("\n3. Test Đăng xuất:");
        authService.logout();
        System.out.println("Sau logout, có ai online không? " + authService.isLoggedIn());

        System.out.println("\n--- KẾT THÚC TEST ---");
    }
}