package network;

import com.auction.common.models.Item;
import java.io.ObjectInputStream;
import java.net.Socket;

public class ClientHandler implements Runnable {
    private Socket clientSocket;

    public ClientHandler(Socket socket) {
        this.clientSocket = socket;
    }

    @Override
    public void run() {
        try (ObjectInputStream in = new ObjectInputStream(clientSocket.getInputStream())) {
            
            Item receivedItem = (Item) in.readObject();
            
            System.out.println("\n[SERVER] Da nhan duoc 1 san pham tu Client!");
            receivedItem.printInfo(); 
            
        } catch (Exception e) {
            System.out.println("[SERVER] Khach hang da ngat ket noi hoac co loi: " + e.getMessage());
        }
    }
}