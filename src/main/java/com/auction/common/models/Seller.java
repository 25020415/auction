package com.auction.common.models;

public class Seller extends User {
    private static final long serialVersionUID = 1L;
    public Seller(String id, String username, String password) {
        super(id, username, password);
    }

    public String getRole() {
        return "SELLER";
    }
}
