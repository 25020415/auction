package network;

import com.auction.common.models.Item;
import com.auction.common.models.ItemFactory;
import java.io.ObjectOutputStream;
import java.net.Socket;

public class Client {
    public static void main(String[] args) {
        try (Socket socket = new Socket("127.0.0.1", 8080);
             ObjectOutputStream out = new ObjectOutputStream(socket.getOutputStream())) {
             
            System.out.println("[CLIENT] Ket noi Server thanh cong. Bat dau tao san pham...");
            Item myItem = ItemFactory.createItem(
                "Art", "Buc tranh Mona Lisa", "Ban goc sieu hiem", 5000000.0, 999L, "Leonardo da Vinci"
            );

            out.writeObject(myItem);
            out.flush(); 
            System.out.println("[CLIENT] Ban san pham len Server hoan tat!");

        } catch (Exception e) {
            System.out.println("[CLIENT] Loi mang: " + e.getMessage());
        }
    }
}