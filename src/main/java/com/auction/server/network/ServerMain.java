package com.auction.server.network;

import java.net.ServerSocket;
import java.net.Socket;

public class ServerMain {
    private static final int PORT = 9999;

    public static void main(String[] args) {
        try (ServerSocket serverSocket=new ServerSocket(PORT)){
            System.out.println("Server đang chạy tại cổng " +PORT);
            while (true){
                Socket clientSocket=serverSocket.accept();
                System.out.println("Có khách kết nối: " + clientSocket.getInetAddress());
                // Giao cho một nhân viên (Thread) xử lý riêng
                new Thread(new ClientHandler(clientSocket)).start();
            }
        }catch (Exception e) {
            e.printStackTrace();
        }
    }
}