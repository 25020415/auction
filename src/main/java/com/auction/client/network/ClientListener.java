package com.auction.client.network;

import com.auction.common.models.User;
import javafx.application.Platform;

import java.io.ObjectInputStream;
import java.util.List;
import com.auction.common.models.User;
public class ClientListener implements Runnable {
    private ObjectInputStream in;
    private AuctionEventListener listener;

    public ClientListener(ObjectInputStream in, AuctionEventListener listener) {
        this.in = in;
        this.listener = listener;
    }

    @Override
    public void run() {
        try {
            while (true) {
                Object obj = in.readObject();
                if (obj==null){
                    break;
                }
                if (obj instanceof String) {
                    handleStringMessage((String) obj);
                }
                else if (obj instanceof User) {
                // Nếu nhận được object User -> Đăng nhập thành công
                Platform.runLater(() -> listener.onLoginResponse(true, obj));
                } else if (obj instanceof List) {
                    // Nếu nhận được List -> Cập nhật danh sách đấu giá
                    Platform.runLater(() -> listener.onAuctionListReceived((List) obj));
                }

            }
        } catch (Exception e) {
            System.out.println("Mất kết nối Server.");
        }
    }

    private void handleStringMessage(String msg) {
        String[] parts = msg.split("\\|");
        switch (parts[0]) {
            case "LOGIN_FAILED":
                listener.onLoginResponse(false, parts[1]);
                break;
            case "REGISTER_SUCCESS":
                listener.onRegisterResponse(true, "Đăng ký thành công!");
                break;
            case "REGISTER_FAILED":
                listener.onRegisterResponse(false, parts[1]);
                break;
            case "UPDATE_PRICE": // Server broadcast giá mới
                listener.onPriceUpdated(Long.parseLong(parts[1]), Double.parseDouble(parts[2]));
                break;
            case "BID_SUCCESS":
                // Báo cho UI hiện thông báo thành công
                break;
            case "BID_FAILED":
                System.err.println("Lỗi đặt giá: " + parts[1]);
                break;
        }
    }
}
