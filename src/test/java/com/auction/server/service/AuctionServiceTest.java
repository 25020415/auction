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
        // Thiết lập thời gian kết thúc chỉ còn 5 giây nữa là đóng cửa (Nằm trong khoảng < 30 giây cuối)
        LocalDateTime nearEnd = LocalDateTime.now().plusSeconds(5);
        testAuction.setEndTime(nearEnd);

        // Kích hoạt hành vi đặt giá hợp lệ ở giây cuối
        testAuction.placeBid(testBidder1.getId(), 1200.0);

        // Sau khi đặt giá thành công, hệ thống phải tự gia hạn thời gian kết thúc (ví dụ thêm 30 giây)
        assertTrue(testAuction.getEndTime().isAfter(nearEnd),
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
        // Thiết lập thời gian sát nút (5 giây cuối)
        LocalDateTime originalEnd = LocalDateTime.now().plusSeconds(5);
        testAuction.setEndTime(originalEnd);

        // Bidder 1 thực hiện đặt giá thầu hợp lệ
        double firstBid = 1100.0;
        boolean result = testAuction.placeBid(testBidder1.getId(), firstBid);

        // Chốt chặn 1: Đặt giá phải thành công và kích hoạt Anti-sniping kéo dài thời gian
        assertTrue(result, "Đặt giá lần 1 sát giờ phải thành công");
        assertTrue(testAuction.getEndTime().isAfter(originalEnd), "Thời gian kết thúc phải được tự động gia hạn.");

        // 🎯 CHỐT CHẶN KIỂM TRA MẤT THÔNG BÁO CHIẾN THẮNG:
        assertNotNull(testAuction.getWinningBid(), "LỖI: Thông tin chiến thắng (Winning Bid) bị trống sau khi gia hạn lần 1!");
        assertEquals(testBidder1.getId(), testAuction.getWinningBid().getBidderId(), "Thông báo phải hiển thị đúng ID người dẫn đầu là Bidder 1");
        assertEquals(firstBid, testAuction.getWinningBid().getBidAmount(), "Mức giá chiến thắng tạm thời phải hiển thị đúng 1100.0");
    }

    @Test
    @DisplayName("2. Kiểm tra gia hạn LẦN 2 liên tiếp và cập nhật người dẫn đầu")
    void testSecondExtensionWinnerNotification() throws Exception {
        // --- GIA HẠN LẦN 1 ---
        testAuction.setEndTime(LocalDateTime.now().plusSeconds(5));
        testAuction.placeBid(testBidder1.getId(), 1100.0);

        // Giả lập thời gian lại trôi về sát nút (Còn 5 giây tiếp theo của thời gian mới)
        LocalDateTime extensionEnd1 = LocalDateTime.now().plusSeconds(5);
        testAuction.setEndTime(extensionEnd1);

        // --- GIA HẠN LẦN 2 (Bidder 2 nhảy vào giật slot) ---
        double secondBid = 1200.0;
        boolean result2 = testAuction.placeBid(testBidder2.getId(), secondBid);

        // Chốt chặn 2: Đặt giá lần 2 thành công và tiếp tục nới rộng thời gian
        assertTrue(result2, "Đặt giá lần 2 sát giờ phải thành công");
        assertTrue(testAuction.getEndTime().isAfter(extensionEnd1), "Thời gian kết thúc phải được gia hạn tiếp lần 2.");

        // 🎯 CHỐT CHẶN KIỂM TRA MẤT THÔNG BÁO CHIẾN THẮNG LẦN 2:
        assertNotNull(testAuction.getWinningBid(), "LỖI: Thông tin chiến thắng bị biến mất sau khi gia hạn liên tiếp lần 2!");
        assertEquals(testBidder2.getId(), testAuction.getWinningBid().getBidderId(), "Thông báo chiến thắng phải lập tức cập nhật sang cho người mới (Bidder 2)");
        assertEquals(secondBid, testAuction.getWinningBid().getBidAmount(), "Giá hiển thị dẫn đầu mới phải là 1200.0");
    }

    @Test
    @DisplayName("3. Kiểm tra gia hạn LẦN 3 và bảo toàn thông tin chiến thắng cuối cùng")
    void testThirdExtensionWinnerNotification() throws Exception {
        // --- Giả lập chuỗi gia hạn Lần 1 và Lần 2 diễn ra trước ---
        testAuction.setEndTime(LocalDateTime.now().plusSeconds(5));
        testAuction.placeBid(testBidder1.getId(), 1100.0);

        testAuction.setEndTime(LocalDateTime.now().plusSeconds(5));
        testAuction.placeBid(testBidder2.getId(), 1200.0);

        // Đưa thời gian về sát nút lần thứ 3
        LocalDateTime extensionEnd2 = LocalDateTime.now().plusSeconds(5);
        testAuction.setEndTime(extensionEnd2);

        // --- GIA HẠN LẦN 3 (Bidder 1 quay lại nâng giá) ---
        double thirdBid = 1300.0;
        boolean result3 = testAuction.placeBid(testBidder1.getId(), thirdBid);

        assertTrue(result3, "Đặt giá lần 3 sát giờ phải thành công");

        // 🎯 CHỐT CHẶN QUYẾT ĐỊNH XEM DỮ LIỆU CÓ BỊ CLEAR NHẦM KHÔNG:
        assertNotNull(testAuction.getWinningBid(), "LỖI CHÍ MẠNG: Sau khi hệ thống dồn dập gia hạn đến lần thứ 3, đối tượng WinningBid bị hủy hoặc null!");
        assertEquals(testBidder1.getId(), testAuction.getWinningBid().getBidderId(), "Màn hình/Hệ thống phải ghi nhận chính xác Bidder 1 đang giữ cờ chiến thắng");
        assertEquals(thirdBid, testAuction.getWinningBid().getBidAmount(), "Mức giá hiển thị trên bảng thông báo cuối cùng phải khớp khít 1300.0");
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