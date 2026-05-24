package com.auction.common.models;

public class Seller extends User {
    private static final long serialVersionUID = 1L;
    public Seller(long id, String username, String password, UserStatus status) {
        super(id, username, password,Role.SELLER, status);
    }
    public Seller(){};
}
