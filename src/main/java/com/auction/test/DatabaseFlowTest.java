package com.auction.test;

import com.auction.common.models.*;
import com.auction.server.repository.AuctionDAO;
import com.auction.server.repository.BidDAO;
import com.auction.server.service.AuctionService;

import java.time.LocalDateTime;
import java.util.List;

public class DatabaseFlowTest {

    public static void main(String[] args) {
        try {
            // 1. Lấy instance của Service
            AuctionService auctionService = AuctionService.getInstance();
            AuctionDAO auctionDAO = AuctionDAO.getInstance(); // Dùng để kiểm tra dữ liệu
            BidDAO bidDAO = BidDAO.getInstance();

            System.out.println("--- BẮT ĐẦU TEST LUỒNG ĐẤU GIÁ ---");

            // 2. Tạo thực thể mẫu
            User seller = new Seller(101, "seller_pro", "123");
            User bidder1 = new Bidder(201, "bidder_01", "123");
            User bidder2 = new Bidder(202, "bidder_02", "123");
            Item laptop = new Electronics("Laptop", "Macbook M3", 1000000,101,3);

            // 3. Test Tạo phiên đấu giá (10 giây)
            System.out.println("\n[Bước 1] Tạo phiên đấu giá...");

            // TẠO THỜI GIAN BẮT ĐẦU VÀ KẾT THÚC ĐỂ TRUYỀN VÀO HÀM MỚI
            LocalDateTime startTime = LocalDateTime.now();
            LocalDateTime endTime = startTime.plusSeconds(10);

            // Truyền đủ 5 tham số chuẩn
            auctionService.createNewAuction(seller, laptop, 1000.0, LocalDateTime.now(), LocalDateTime.now().plusSeconds(10));

            // Lấy ID phiên vừa tạo (ID tự tăng trong DAO bắt đầu từ 1)
            long auctionId = 1;
            Auction auction = auctionDAO.getAuctionById(auctionId);

            if (auction != null) {
                // Kích hoạt phiên để chuyển sang trạng thái RUNNING
                auction.startAuction();
                System.out.println("Trạng thái phiên: " + auction.getStatus());
            }

            // 4. Test Đặt giá
            System.out.println("\n[Bước 2] Người dùng đặt giá...");

            // Người 1 đặt 1100
            auctionService.handlePlaceBid(bidder1, auctionId, 1100.0);
            System.out.println("Bidder 1 đặt giá 1100: Thành công");

            // Người 2 đặt 1200
            auctionService.handlePlaceBid(bidder2, auctionId, 1200.0);
            System.out.println("Bidder 2 đặt giá 1200: Thành công");

            // Thử đặt giá thấp hơn giá hiện tại (Mong đợi: Ném ra lỗi)
            try {
                auctionService.handlePlaceBid(bidder1, auctionId, 1150.0);
            } catch (Exception e) {
                System.out.println("Người 1 đặt 1150 (thấp hơn 1200): Lỗi đúng kỳ vọng -> " + e.getMessage());
            }

            // 5. Kiểm tra Database (DAO)
            System.out.println("\n[Bước 3] Kiểm tra dữ liệu trong Database...");

            // Kiểm tra giá cao nhất hiện tại trong AuctionDAO
            Auction updatedAuction = auctionDAO.getAuctionById(auctionId);
            if (updatedAuction != null) {
                System.out.println("Giá cao nhất hiện tại: " + updatedAuction.getCurrentHighestPrice());
            }

            // Kiểm tra lịch sử đấu giá trong BidDAO
            List<BidTransaction> history = bidDAO.getBidsByAuction(auctionId);
            System.out.println("Số lượng lượt đặt giá lưu lại: " + history.size());

            for (BidTransaction bid : history) {
                System.out.println("- Người dùng ID " + bid.getBidderId() + " đặt: " + bid.getBidAmount());
            }

            System.out.println("\n--- TEST HOÀN TẤT THÀNH CÔNG ---");

        } catch (Exception e) {
            System.err.println("Lỗi trong quá trình chạy test: " + e.getMessage());
            e.printStackTrace();
        }
    }
}
