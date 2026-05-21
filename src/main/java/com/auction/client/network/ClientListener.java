package com.auction.client.network;

import com.auction.common.models.User;
import javafx.application.Platform;
import java.io.EOFException;
import java.io.ObjectInputStream;
import java.net.SocketException;
import java.util.List;

public class ClientListener implements Runnable {
    private ObjectInputStream in;
    private volatile AuctionEventListener listener;

    public ClientListener(ObjectInputStream in, AuctionEventListener listener) {
        this.in = in;
        this.listener = listener;
    }

    public void setListener(AuctionEventListener listener) {
        this.listener = listener;
    }
    @Override
    public void run() {
        try {
            while (true) {
                Object obj;
                try {
                    obj = in.readObject(); // blocking
                } catch (EOFException | SocketException eof) {
                    System.out.println("[ClientListener] Stream/socket đóng, thoát listener.");
                    break;
                }

                if (obj == null) {
                    break;
                }

                if (obj instanceof String) {
                    handleStringMessage((String) obj);
                } else if (obj instanceof User) {
                    Platform.runLater(() -> listener.onLoginResponse(true, obj));
                } else if (obj instanceof List) {
                    Platform.runLater(() -> listener.onAuctionListReceived((List) obj));
                } else {
                    System.out.println("[ClientListener] Nhận object không xác định: " + obj.getClass());
                }
            }
        } catch (Exception e) {
            System.out.println("[ClientListener] Listener terminated: " + e.getMessage());
        }
    }

    private void handleStringMessage(String msg) {
        String[] parts = msg.split("\\|");
        String header = parts[0];

        switch (header) {
            case "LOGIN_SUCCESS":
                try {
                    Object userObj = in.readObject();
                    if (userObj instanceof User) {
                        Platform.runLater(() -> listener.onLoginResponse(true, userObj));
                    }
                } catch (Exception e) {
                    System.err.println("Lỗi đọc dữ liệu User sau khi đăng nhập thành công.");
                }
                break;
            case "LOGIN_FAILED":
                Platform.runLater(() -> listener.onLoginResponse(false, parts.length > 1 ? parts[1] : "Unknown"));
                break;

            case "REGISTER_SUCCESS":
                Platform.runLater(() -> listener.onRegisterResponse(true, "Đăng ký tài khoản thành công!"));
                break;

            case "REGISTER_FAILED":
                Platform.runLater(() -> listener.onRegisterResponse(false, parts.length > 1 ? parts[1] : "Unknown"));
                break;

            case "UPDATE_PRICE":
                long auctionId = Long.parseLong(parts[1]);
                double newPrice = Double.parseDouble(parts[2]);
                Platform.runLater(() -> listener.onPriceUpdated(auctionId, newPrice));
                break;

            case "BID_SUCCESS":
                Platform.runLater(() -> listener.onBidResponse(true, "Đặt giá thành công!"));
                break;

            case "BID_FAILED":
                Platform.runLater(() -> listener.onBidResponse(false, parts.length > 1 ? parts[1] : "Unknown"));
                break;

            default:
                System.out.println("[ClientListener] Nhận thông điệp chưa phân loại: " + msg);
                break;
        }
    }
}