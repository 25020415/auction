package com.auction.server.network;

import com.auction.common.ConfigLoader;

import java.net.ServerSocket;
import java.net.Socket;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

public class ServerMain {
    private static final int PORT = ConfigLoader.getPort();

    public static void main(String[] args) {

        // 🌟 TRÁI TIM CỦA SERVER: Vòng lặp ngầm tự động quét và chốt đơn mỗi 1 giây
        ScheduledExecutorService scheduler = Executors.newScheduledThreadPool(1);
        scheduler.scheduleAtFixedRate(() -> {
            try {
                com.auction.server.service.AuctionManager.getInstance().loadPendingAuctions();
            } catch (Exception e) {
                System.err.println("Lỗi vòng lặp quét phiên đấu giá: " + e.getMessage());
            }
        }, 0, 1, TimeUnit.SECONDS);

        try (ServerSocket serverSocket = new ServerSocket(PORT)){
            System.out.println("[SERVER] Da mo cong " + PORT + " thanh cong. Dang cho ket noi...");
            while (true){
                Socket clientSocket = serverSocket.accept();
                Thread t = new Thread(new ClientHandler(clientSocket));
                t.start();
            }

        } catch (Exception e) {
            e.printStackTrace();
        } finally {
            // Tắt bộ đếm thời gian nếu Server bị đóng
            scheduler.shutdown();
        }
    }
}