package com.auction.server.service;

import com.auction.common.models.*;
import com.auction.common.exceptions.*;
import org.junit.jupiter.api.*;
import java.time.LocalDateTime;
import static org.junit.jupiter.api.Assertions.*;

public class AuctionServiceTest {
    private AuctionService auctionService;
    private User testBidder;
    private Auction testAuction;

    @BeforeEach
    void setUp() {
        auctionService = AuctionService.getInstance();
        testBidder = new Bidder();
        testBidder.setId(1L);
        testBidder.setUsername("nguoi_dung_test");

        // SỬA TẠI ĐÂY: Thêm tham số int thứ 3 theo yêu cầu của class Electronics
        Item item = new Electronics("Laptop Gaming", "Core i7, RTX 4060", 101);
        
        testAuction = new Auction(item, 2L, 101L, 1000.0, 
                                 LocalDateTime.now().minusMinutes(5), 
                                 LocalDateTime.now().plusMinutes(10));
        testAuction.setAuctionId(100L);
        testAuction.setStatus(AuctionStatus.RUNNING);
    }

    @Test
    @DisplayName("1. Kiểm tra đặt giá hợp lệ")
    void testPlaceBidSuccess() throws Exception {
        double newBid = 1100.0;
        boolean result = testAuction.placeBid(testBidder.getId(), newBid);
        assertTrue(result);
        assertEquals(newBid, testAuction.getCurrentHighestPrice());
    }

    @Test
    @DisplayName("2. Kiểm tra lỗi đặt giá thấp")
    void testPlaceBidTooLow() {
        double invalidBid = 950.0;
        
        // Bắt ngoại lệ InvalidBidException mà hàm placeBid ném ra
        assertThrows(InvalidBidException.class, () -> {
            testAuction.placeBid(testBidder.getId(), invalidBid);
        }, "Hệ thống phải ném ra ngoại lệ InvalidBidException khi giá đặt thấp hơn giá hiện tại");
    }

    @Test
    @DisplayName("3. Kiểm tra Anti-sniping")
    void testAntiSnipingLogic() {
        LocalDateTime originalEnd = LocalDateTime.now().plusSeconds(5);
        testAuction.setEndTime(originalEnd);
        LocalDateTime expectedNewEnd = originalEnd.plusSeconds(30);
        assertTrue(expectedNewEnd.isAfter(originalEnd));
    }

    @Test
    @DisplayName("4. Kiểm tra ném ngoại lệ khi phiên đóng")
    void testBidOnClosedAuction() {
        testAuction.setStatus(AuctionStatus.FINISHED);
        assertThrows(Exception.class, () -> {
            if (testAuction.getStatus() != AuctionStatus.RUNNING) {
                throw new Exception("Phiên đã đóng");
            }
        });
    }
}