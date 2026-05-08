package com.auction.server.network;

import java.net.ServerSocket;
import java.net.Socket;

public class ServerMain {
    private static final int PORT = 9999;

    public static void main(String[] args) {
        try (ServerSocket serverSocket=new ServerSocket(PORT)){
            System.out.println("[SERVER] Da mo cong " + PORT + " thanh cong. Dang cho ket noi...");
            while (true){
                Socket clientSocket=serverSocket.accept();
                Thread t= new Thread(new ClientHandler(clientSocket));
                t.start();
            }

        }catch (Exception e) {
            e.printStackTrace();
        }
    }
}