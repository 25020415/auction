package com.auction.client.network;

import com.auction.common.models.User;
import com.auction.client.ui.ItemController;
import com.auction.client.ui.MainDashboardController;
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
                    List<?> list = (List<?>) obj;
                    if (!list.isEmpty()) {
                        Object firstElement = list.get(0);

                        // 1. Nếu phần tử đầu tiên là dòng dữ liệu User
                        if (firstElement instanceof com.auction.common.models.User) {
                            System.out.println("[ClientListener] Đang chuyển tiếp danh sách " + list.size() + " Người dùng tới giao diện.");
                            Platform.runLater(() -> listener.onUserListReceived((List<com.auction.common.models.User>) list));
                        }
                        // 2. Nếu phần tử đầu tiên là dòng dữ liệu Auction
                        else if (firstElement instanceof com.auction.common.models.Auction) {
                            System.out.println("[ClientListener] Đang chuyển tiếp danh sách " + list.size() + " Phiên đấu giá tới giao diện.");
                            Platform.runLater(() -> listener.onAuctionListReceived((List) list));
                        }
                        // 3. (Tùy chọn) Nếu hệ thống có thêm lịch sử đặt giá
                        else if (firstElement instanceof com.auction.common.models.BidTransaction) {
                            Platform.runLater(() -> listener.onBidHistoryReceived((List<com.auction.common.models.BidTransaction>) list));
                        }
                    } else {
                        // Nếu danh sách rỗng hoàn toàn, cứ đẩy tạm về danh sách đấu giá để clear bảng
                        Platform.runLater(() -> listener.onAuctionListReceived((List) list));
                    }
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

            case "CREATE_SUCCESS":
                Platform.runLater(() -> {
                    // 1. Thông báo cho người dùng
                    javafx.scene.control.Alert alert = new javafx.scene.control.Alert(javafx.scene.control.Alert.AlertType.INFORMATION);
                    alert.setTitle("Thành công");
                    alert.setHeaderText(null);
                    alert.setContentText("Đã tạo phiên đấu giá thành công!");
                    alert.showAndWait();

                    // 2. Tìm và đóng cửa sổ "Thêm sản phẩm mới"
                    if (ItemController.currentStage != null) {
                        ItemController.currentStage.close();
                    }

                    // 3. Gọi hàm làm mới danh sách tự động trên Dashboard
                    if (MainDashboardController.instance != null) {
                        MainDashboardController.instance.handleRefresh();
                    }
                });
                break;

            case "CREATE_FAILED":
                String reason = parts.length > 1 ? parts[1] : "Lỗi không xác định từ Server";
                Platform.runLater(() -> {
                    javafx.scene.control.Alert alert = new javafx.scene.control.Alert(javafx.scene.control.Alert.AlertType.ERROR);
                    alert.setTitle("Thất bại");
                    alert.setHeaderText(null);
                    alert.setContentText("Không thể tạo phiên: " + reason);
                    alert.showAndWait();
                });
                break;

            case "UPDATE_PRICE":
                long auctionId = Long.parseLong(parts[1]);
                double newPrice = Double.parseDouble(parts[2]);
                String bidderName = parts.length > 3 ? parts[3] : "System";
                String bidTime = parts.length > 4 ? parts[4] : java.time.LocalTime.now().format(java.time.format.DateTimeFormatter.ofPattern("HH:mm:ss"));

                Platform.runLater(() -> listener.onPriceUpdated(auctionId, newPrice, bidderName, bidTime));
                break;

            case "BID_HISTORY_SUCCESS":
                try {
                    Object historyObj = in.readObject();
                    if (historyObj instanceof List) {
                        Platform.runLater(() -> listener.onBidHistoryReceived((List<com.auction.common.models.BidTransaction>) historyObj));
                    }
                } catch (Exception e) {
                    System.err.println("Lỗi đọc lịch sử: " + e.getMessage());
                }
                break;

            case "BID_SUCCESS":
                try {
                    in.readObject();
                } catch (Exception e) {}
                Platform.runLater(() -> listener.onBidResponse(true, "Đặt giá thành công!"));
                break;

            case "BID_FAILED":
                Platform.runLater(() -> listener.onBidResponse(false, parts.length > 1 ? parts[1] : "Unknown"));
                break;

            case "AUTOBID_SUCCESS":
                Platform.runLater(() -> {
                    javafx.scene.control.Alert alert = new javafx.scene.control.Alert(javafx.scene.control.Alert.AlertType.INFORMATION);
                    alert.setTitle("Thành công");
                    alert.setHeaderText(null);
                    alert.setContentText("Cài đặt Auto-Bid thành công! Hệ thống sẽ tự động trả giá giúp bạn.");
                    alert.showAndWait();
                });
                break;

            case "AUTOBID_FAILED":
                String autoBidErr = parts.length > 1 ? parts[1] : "Lỗi không xác định";
                Platform.runLater(() -> {
                    javafx.scene.control.Alert alert = new javafx.scene.control.Alert(javafx.scene.control.Alert.AlertType.ERROR);
                    alert.setTitle("Thất bại");
                    alert.setHeaderText(null);
                    alert.setContentText("Không thể cài đặt Auto-Bid: " + autoBidErr);
                    alert.showAndWait();
                });
                break;

            case "UPDATE_STATUS_SUCCESS":
                Platform.runLater(() -> {
                    // Load lại bảng
                    if (MainDashboardController.instance != null) {
                        MainDashboardController.instance.handleRefresh();
                    }
                });
                break;
            case "UPDATE_STATUS_FAILED":
                String statusErr = parts.length > 1 ? parts[1] : "Không thể cập nhật trạng thái!";
                Platform.runLater(() -> {
                    javafx.scene.control.Alert alert = new javafx.scene.control.Alert(javafx.scene.control.Alert.AlertType.ERROR);
                    alert.setTitle("Lỗi giao dịch");
                    alert.setHeaderText(null);
                    alert.setContentText(statusErr); // Hiện thông báo lỗi chi tiết
                    alert.showAndWait();
                });
                break;

            case "AUCTION_WINNER":
                if (parts.length >= 5) {
                    long aucId = Long.parseLong(parts[1]);
                    long winId = Long.parseLong(parts[2]);
                    String winName = parts[3];
                    String title = parts[4];
                    if (com.auction.client.ui.MainDashboardController.instance != null) {
                        com.auction.client.ui.MainDashboardController.instance.handleAuctionWinner(aucId, winId, winName, title);
                    }
                }
                break;

            case "BAN_USER_SUCCESS":
                Platform.runLater(() -> {
                    javafx.scene.control.Alert alert = new javafx.scene.control.Alert(javafx.scene.control.Alert.AlertType.INFORMATION);
                    alert.setTitle("Thành công");
                    alert.setHeaderText(null);
                    alert.setContentText("Đã khóa tài khoản thành công!");
                    alert.showAndWait();
                });
                break;

            case "BAN_USER_FAILED":
                String errReason = parts.length > 1 ? parts[1] : "Lỗi không xác định";
                Platform.runLater(() -> {
                    javafx.scene.control.Alert alert = new javafx.scene.control.Alert(javafx.scene.control.Alert.AlertType.ERROR);
                    alert.setTitle("Thất bại");
                    alert.setContentText("Không thể khóa tài khoản: " + errReason);
                    alert.showAndWait();
                });
                break;

            case "UNBAN_USER_SUCCESS":
                Platform.runLater(() -> {
                    javafx.scene.control.Alert alert = new javafx.scene.control.Alert(javafx.scene.control.Alert.AlertType.INFORMATION);
                    alert.setTitle("Thành công");
                    alert.setHeaderText(null);
                    alert.setContentText("Đã mở khóa tài khoản thành công!");
                    alert.showAndWait();
                });
                break;

            case "UNBAN_USER_FAILED":
                String unbanErr = parts.length > 1 ? parts[1] : "Lỗi không xác định";
                Platform.runLater(() -> {
                    javafx.scene.control.Alert alert = new javafx.scene.control.Alert(javafx.scene.control.Alert.AlertType.ERROR);
                    alert.setTitle("Thất bại");
                    alert.setContentText("Không thể mở khóa tài khoản: " + unbanErr);
                    alert.showAndWait();
                });
                break;

            case "REFRESH_AUCTIONS":
                Platform.runLater(() -> {
                    if (listener != null) {
                        listener.onRefreshRequested();
                    }
                });
                break;

            case "TIME_EXTENDED":
                try {
                    long extAuctionId = Long.parseLong(parts[1]);
                    java.time.LocalDateTime newEndTime = java.time.LocalDateTime.parse(parts[2]);
                    int currentExt = Integer.parseInt(parts[3]);
                    int maxExt = Integer.parseInt(parts[4]);
                    Platform.runLater(() -> {
                        if (listener != null) {
                            listener.onTimeExtended(extAuctionId, newEndTime, currentExt, maxExt);
                        }
                    });
                } catch (Exception e) {
                    System.err.println("Lỗi đọc dữ liệu gia hạn: " + e.getMessage());
                }
                break;

            case "FORCE_LOGOUT":
                try {
                    long bannedUserId = Long.parseLong(parts[1]);
                    Platform.runLater(() -> {
                        if (listener != null) listener.onForceLogout(bannedUserId);
                    });
                } catch (Exception e) {}
                break;

            case "ROOM_CLOSED":
                try {
                    long closedAuctionId = Long.parseLong(parts[1]);
                    Platform.runLater(() -> {
                        if (listener != null) listener.onRoomClosed(closedAuctionId);
                    });
                } catch (Exception e) {}
                break;

            case "EDIT_SUCCESS":
                System.out.println("[ClientListener] Server báo sửa thành công! Đang đóng cửa sổ...");

                // Gọi hàm của ItemController để tự đóng màn hình sửa
                ItemController.closeWindow();
                break;

            default:
                System.out.println("[ClientListener] Thông điệp chưa phân loại: " + msg);
                break;
        }
    }
}