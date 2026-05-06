package com.auction.client;

import com.auction.server.network.ServerMain;
import javafx.application.Application;

public class Launcher {
    public static void main(String[] args) {
        new Thread(() -> {
            try {
                ServerMain.main(args);
            } catch (Exception e) {
                e.printStackTrace();
            }
        }).start();

        // 2. Nghỉ 1 giây để đảm bảo Server đã bật xong
        try { Thread.sleep(1000); } catch (InterruptedException e) {}

        // 3. Khởi chạy ứng dụng JavaFX (MainApp)
        // Lưu ý: JavaFX chỉ cho phép khởi chạy 1 Application tại 1 thời điểm
        Application.launch(MainApp.class, args);
    }
}
