package com.auction.server.service;

import com.auction.common.models.*;
import com.auction.common.exceptions.*;
import com.auction.server.repository.AuctionDAO;
import org.junit.jupiter.api.*;
import java.time.LocalDateTime;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;

public class AuctionServiceTest {
    private AuctionService auctionService;
    private AuctionDAO auctionDAO;
    private User testBidder1;
    private User testBidder2;
    private User testSeller;
    private Auction testAuction;
    private long auctionId;

    @BeforeEach
    void setUp()throws Exception {
        auctionService = AuctionService.getInstance();
        auctionDAO = AuctionDAO.getInstance();
        testBidder1 = new Bidder();
        testBidder1.setId(1L);
        testBidder1.setUsername("bidder");
        testBidder2 = new Bidder();
        testBidder2.setId(3L); // ID khác biệt để phân biệt người dẫn đầu
        testBidder2.setUsername("bidder2");
        testSeller = new Seller();
        testSeller.setId(2L);
        testSeller.setUsername("seller");

        Item item = new Electronics("Laptop Gaming", "Core i7, RTX 4060", 12);
        
        testAuction = new Auction(item, testSeller.getId(), 101L, 1000.0,
                                 LocalDateTime.now().minusMinutes(5), 
                                 LocalDateTime.now().plusMinutes(10));
        testAuction.setStatus(AuctionStatus.RUNNING);
        testAuction.setCurrentHighestPrice(1000.0);
        auctionDAO.createAuction(testAuction, item);
        this.auctionId = testAuction.getAuctionId();
        testAuction.setAuctionId(this.auctionId);
        auctionDAO.updateAuctionStatusOnly(auctionId, "RUNNING");
    }

    @Test
    @DisplayName("1. Kiểm tra đặt giá hợp lệ (Thành công)")
    void testPlaceBidSuccess() throws Exception {
        double newBid = 1100.0;
        boolean result = testAuction.placeBid(testBidder1.getId(), newBid);
        assertTrue(result, "Đặt giá hợp lệ phải trả về true");
        assertEquals(newBid, testAuction.getCurrentHighestPrice(), "Giá cao nhất phải được cập nhật mới");
    }

    @Test
    @DisplayName("2. Kiểm tra lỗi đặt giá thấp (Thất bại)")
    void testPlaceBidTooLow() {
        double invalidBid = 950.0;
        
        // Bắt ngoại lệ InvalidBidException mà hàm placeBid ném ra
        assertThrows(InvalidBidException.class, () -> {
            testAuction.placeBid(testBidder1.getId(), invalidBid);
        }, "Hệ thống phải ném ra ngoại lệ InvalidBidException khi giá đặt thấp hơn giá hiện tại");
    }

    @Test
    @DisplayName("3. Lỗi đặt giá BẰNG ĐÚNG giá hiện tại (Thất bại)")
    void testPlaceBidEqualToCurrent() {
        double invalidBid = 1000.0; // Bằng khít giá khởi điểm/hiện tại
        assertThrows(InvalidBidException.class, () -> {
            testAuction.placeBid(testBidder1.getId(), invalidBid);
        }, "Phải ném InvalidBidException khi giá bằng khít giá hiện tại");
    }

    @Test
    @DisplayName("4. Chặn Người bán tự đặt giá sản phẩm của mình (Bảo mật)")
    void testSellerCannotBidOwnAuction() {
        double bidPrice = 1200.0;
        assertThrows(Exception.class, () -> {
            // Sử dụng ID của người bán (2L) để thực hiện đặt giá
            testAuction.placeBid(testSeller.getId(), bidPrice);
        }, "Hệ thống bắt buộc phải chặn không cho Người bán tự nâng giá sản phẩm của mình");
    }

    @Test
    @DisplayName("5. Kiểm tra tính năng Anti-sniping hoạt động thực tế")
    void testAntiSnipingLogicReal() throws Exception {
        // Thiết lập thời gian sát nút và cập nhật xuống Database để Service đọc được
        LocalDateTime nearEnd = LocalDateTime.now().plusSeconds(5);
        testAuction.setEndTime(nearEnd);
        auctionDAO.updateAuction(testAuction);

        // 🌟 SỬA: Gọi qua handlePlaceBid của Service để kích hoạt applyAntiSniping
        auctionService.handlePlaceBid(testBidder1, auctionId, 1200.0);

        // Lấy dữ liệu mới nhất sau khi Service xử lý từ DB lên để đối chiếu
        Auction updatedAuction = auctionDAO.getAuctionById(auctionId);
        assertTrue(updatedAuction.getEndTime().isAfter(nearEnd),
                "Thời gian kết thúc phải được tự động gia hạn dài hơn thời gian cũ khi có người bid sát giờ!");
    }

    @Test
    @DisplayName("6. Chặn đặt giá khi phiên đấu giá đã kết thúc (FINISHED)")
    void testBidOnFinishedAuction() {
        testAuction.setStatus(AuctionStatus.FINISHED); // Ép trạng thái kết thúc

        assertThrows(AuctionClosedException.class, () -> {
            testAuction.placeBid(testBidder1.getId(), 1500.0);
        }, "Phải ném ngoại lệ chặn đặt giá khi phiên đấu giá đã chuyển sang FINISHED");
    }

    @Test
    @DisplayName("7. Chặn đặt giá khi phiên đấu giá chưa mở cửa (OPEN)")
    void testBidOnPendingAuction() {
        testAuction.setStatus(AuctionStatus.OPEN); // Ép trạng thái chờ mở cửa

        assertThrows(Exception.class, () -> {
            testAuction.placeBid(testBidder1.getId(), 1500.0);
        }, "Phải ném ngoại lệ chặn đặt giá khi phiên đấu giá mới chỉ ở trạng thái OPEN (Chưa RUNNING)");
    }

    @Test
    @DisplayName("1. Kiểm tra gia hạn LẦN 1 và trạng thái thông báo chiến thắng")
    void testFirstExtensionWinnerNotification() throws Exception {
        LocalDateTime originalEnd = LocalDateTime.now().plusSeconds(5);
        testAuction.setEndTime(originalEnd);
        auctionDAO.updateAuction(testAuction);

        // 🌟 SỬA: Gọi qua Service
        double firstBid = 1100.0;
        auctionService.handlePlaceBid(testBidder1, auctionId, firstBid);

        Auction updatedAuction = auctionDAO.getAuctionById(auctionId);
        assertTrue(updatedAuction.getEndTime().isAfter(originalEnd), "Thời gian kết thúc phải được tự động gia hạn.");
        assertNotNull(updatedAuction.getWinningBid(), "LỖI: Thông tin chiến thắng bị trống!");
        assertEquals(testBidder1.getId(), updatedAuction.getWinningBid().getBidderId());
    }

    @Test
    @DisplayName("2. Kiểm tra gia hạn LẦN 2 liên tiếp và cập nhật người dẫn đầu")
    void testSecondExtensionWinnerNotification() throws Exception {
        // --- GIA HẠN LẦN 1 ---
        testAuction.setEndTime(LocalDateTime.now().plusSeconds(5));
        auctionDAO.updateAuction(testAuction);
        auctionService.handlePlaceBid(testBidder1, auctionId, 1100.0);

        // --- GIA HẠN LẦN 2 ---
        LocalDateTime extensionEnd1 = LocalDateTime.now().plusSeconds(5);
        testAuction.setEndTime(extensionEnd1);
        auctionDAO.updateAuction(testAuction); // Cập nhật lại thời gian sát nút lần 2 vào DB

        // 🌟 SỬA: Gọi qua Service cho Bidder 2 giật slot sát nút
        double secondBid = 1200.0;
        auctionService.handlePlaceBid(testBidder2, auctionId, secondBid);

        Auction updatedAuction = auctionDAO.getAuctionById(auctionId);
        assertTrue(updatedAuction.getEndTime().isAfter(extensionEnd1), "Thời gian kết thúc phải được gia hạn tiếp lần 2.");
        assertEquals(testBidder2.getId(), updatedAuction.getWinningBid().getBidderId());
    }

    @Test
    @DisplayName("3. Kiểm tra gia hạn LẦN 3 và bảo toàn thông tin chiến thắng cuối cùng")
    void testThirdExtensionWinnerNotification() throws Exception {
        // --- GIA HẠN LẦN 1 ---
        testAuction.setEndTime(LocalDateTime.now().plusSeconds(5));
        auctionDAO.updateAuction(testAuction);
        auctionService.handlePlaceBid(testBidder1, auctionId, 1100.0);

        // --- GIA HẠN LẦN 2 ---
        LocalDateTime extensionEnd1 = LocalDateTime.now().plusSeconds(5);
        testAuction.setEndTime(extensionEnd1);
        auctionDAO.updateAuction(testAuction); // Cập nhật lại thời gian sát nút lần 2 vào DB

        LocalDateTime extensionEnd2 = LocalDateTime.now().plusSeconds(5);
        testAuction.setEndTime(extensionEnd2);
        auctionDAO.updateAuction(testAuction);

        // 🌟 SỬA: Gọi qua Service cho Bidder 2 giật slot sát nút
        double secondBid = 1200.0;
        auctionService.handlePlaceBid(testBidder2, auctionId, secondBid);

        Auction updatedAuction = auctionDAO.getAuctionById(auctionId);
        assertTrue(updatedAuction.getEndTime().isAfter(extensionEnd1), "Thời gian kết thúc phải được gia hạn tiếp lần 2.");
        assertEquals(testBidder2.getId(), updatedAuction.getWinningBid().getBidderId());
    }

    @Test
    @Order(11)
    @DisplayName("11. [CONCURRENCY] Kiểm tra đặt giá đồng thời đa luồng - Tránh Lost Update")
    void testConcurrentBiddingSafety() throws Exception {
        int numberOfThreads = 6;
        ExecutorService executorService = Executors.newFixedThreadPool(numberOfThreads);
        CountDownLatch latch = new CountDownLatch(1);

        User[] concurrentBidders = new User[numberOfThreads];
        for (int i = 0; i < numberOfThreads; i++) {
            concurrentBidders[i] = new Bidder();
            concurrentBidders[i].setId(100L + i);
            concurrentBidders[i].setUsername("multi_bidder_" + i);
        }

        for (int i = 0; i < numberOfThreads; i++) {
            final int index = i;
            final double bidAmount = 2000.0 + (index * 100.0); // Tạo các mức giá tăng dần: 2000, 2100, 2200...
            executorService.submit(() -> {
                try {
                    latch.await(); // Các luồng xếp hàng chờ súng nổ hiệu lệnh
                    auctionService.handlePlaceBid(concurrentBidders[index], auctionId, bidAmount);
                } catch (Exception e) {
                    System.out.println("[Test Luồng] Luồng đi chậm hơn bị từ chối hợp lệ: " + e.getMessage());
                }
            });
        }

        latch.countDown(); // Phát lệnh! Kích hoạt chạy đồng thời
        executorService.shutdown();
        boolean finished = executorService.awaitTermination(3, TimeUnit.SECONDS);
        assertTrue(finished);

        // ĐỐI CHIẾU KẾT QUẢ CUỐI CÙNG TRONG DATABASE
        Auction finalAuction = auctionDAO.getAuctionById(auctionId);
        assertNotNull(finalAuction);
        assertNotNull(finalAuction.getWinningBid(), "Hệ thống xử lý đồng thời không được làm rơi mất người dẫn đầu!");

        // Mức giá cuối cùng trong DB buộc phải ghi nhận con số cao nhất của các luồng (2500.0)
        assertEquals(2500.0, finalAuction.getCurrentHighestPrice(),
                "LỖI CONCURRENCY: Dữ liệu giá bị ghi đè hỗn loạn do thiếu đồng bộ bộ nhớ khóa!");
    }

    @Test
    @Order(12)
    @DisplayName("12. [AUTO-BID] Kiểm tra cơ chế Bot tự động nâng giá khi có đối thủ")
    void testAutoBiddingLogic() throws Exception {
        // Cấu hình Robot tự động: Sẵn sàng đấu giá lên tới 3000.0, mỗi lần tăng thêm 100.0
        auctionService.enableAutoBid(testBidder2, auctionId, 3000.0, 100.0);

        // Con người (testBidder1) nhảy vào đặt giá thô ở mức 1500.0
        auctionService.handlePlaceBid(testBidder1, auctionId, 1500.0);

        Thread.sleep(2000);

        // KIỂM TRA: Hệ thống phải tự kích hoạt Bot đè giá lên 1600.0 ngay lập tức
        Auction updatedAuction = auctionDAO.getAuctionById(auctionId);
        assertNotNull(updatedAuction.getWinningBid());

        // Người dẫn đầu lúc này bắt buộc phải lật sang tài khoản cài Bot (testBidder2 - ID: 3L)
        assertEquals(testBidder2.getId(), updatedAuction.getWinningBid().getBidderId(),
                "LỖI AUTO-BID: Bot không tự động phản hồi nhảy giá khi đối thủ đặt giá mới!");
        assertEquals(1600.0, updatedAuction.getCurrentHighestPrice(),
                "Mức giá tự động nâng phải bằng Giá đối thủ + Bước giá cấu hình");
    }
}