package com.auction.test;

import com.auction.server.database.DBConnection;

public class TestDB {
    public static void main(String[] args) {
        try {
            var conn = DBConnection.getConnection();
            System.out.println("Connected OK!");
        } catch (Exception e) {
            e.printStackTrace();
        }
    }
}