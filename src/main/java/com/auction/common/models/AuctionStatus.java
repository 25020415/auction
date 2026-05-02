package com.auction.common.models;

public enum AuctionStatus {
    OPEN,       // Mới tạo, chưa bắt đầu
    RUNNING,    // Đang diễn ra, cho phép đặt giá
    FINISHED,   // Đã kết thúc (hết giờ)
    PAID,       // Người thắng đã thanh toán
    CANCELED    // Bị hủy bỏ
}
