package com.auction.server.database;

import com.auction.common.ConfigLoader;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;

public class DBConnection {
    // Đường dẫn tới kho btltnc trên MySQL máy cậu
    private static final String HOST = ConfigLoader.getHost();
    private static final String PORT = "3306";
    private static final String DATABASE = "auction_system";

    private static final String USER = "root";
    private static final String PASSWORD = "BTLLTNCIT6";

    public static Connection getConnection() throws SQLException {
        // Tự động gộp thành chuỗi URL hoàn chỉnh
        String url = "jdbc:mysql://" + HOST + ":" + PORT + "/" + DATABASE
                + "?useSSL=false&serverTimezone=Asia/Ho_Chi_Minh&allowPublicKeyRetrieval=true";
        return DriverManager.getConnection(url, USER, PASSWORD);
    }
}