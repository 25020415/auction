package com.auction.client;
import com.auction.client.network.SocketClient;
import javafx.application.Application;
import javafx.fxml.FXMLLoader;
import javafx.scene.Scene;
import javafx.stage.Stage;
public class MainApp extends Application {

    @Override
    public void start(Stage stage) throws Exception {
        SocketClient.getInstance();
        new Thread(() -> {
            try {
                SocketClient.getInstance().connect();
                System.out.println("Connected to server");
            } catch (Exception e) {
                System.out.println(e.getMessage());
            }
        }).start();

        // 1. Load giao diện từ file FXML
        FXMLLoader loader = new FXMLLoader(
                getClass().getResource("/com/auction/view.fxml")
        );

        // 2. Tạo scene (vùng hiển thị UI)
        Scene scene = new Scene(loader.load());

        // 3. Gắn vào cửa sổ
        stage.setTitle("Auction System");
        stage.setScene(scene);
        stage.show();
    }

    public static void main(String[] args) {
        launch();
    }
}