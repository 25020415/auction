package com.auction.client;

import com.auction.client.network.AuctionEventListener;
import com.auction.client.network.ClientListener;
import com.auction.client.network.SocketClient;
import javafx.application.Application;
import javafx.fxml.FXMLLoader;
import javafx.scene.Scene;
import javafx.stage.Stage;

public class MainApp extends Application {

    @Override
    public void start(Stage stage) throws Exception {
        // 1. Load FXML trước để lấy Controller
        FXMLLoader loader = new FXMLLoader(
                getClass().getResource("/com/auction/Login.fxml")
        );
        Scene scene = new Scene(loader.load());

        // 2. Lấy Controller đã được tạo ra (Giả sử tên là AuctionController)
        // Controller này PHẢI implement AuctionEventListener
        AuctionEventListener controller = loader.getController();

        // 3. Chạy kết nối và Listener trong một Thread riêng
        new Thread(() -> {
            try {
                SocketClient.getInstance().connect();

                // Truyền controller vào đây để nó nhận sự kiện
                ClientListener listenerTask = new ClientListener(
                        SocketClient.getInstance().getIn(),
                        controller
                );

                Thread listenerThread = new Thread(listenerTask);
                listenerThread.setDaemon(true);
                listenerThread.start();

                System.out.println("Bắt đầu kết nối đến server và listener...");
            } catch (Exception e) {
                System.err.println("Kết nối thất bại: " + e.getMessage());
            }
        }).start();

        // 4. Hiển thị Stage
        stage.setTitle("Hệ Thống Đấu Giá");
        stage.setScene(scene);
        stage.show();
    }

    public static void main(String[] args) {
        launch();
    }
}