package com.auction.common.models;

public class Admin extends User{
    private static final long serialVersionUID = 1L;
    public Admin(long id, String username, String password) {
        super(id, username, password,Role.ADMIN);
    }
    public Admin(){};
}
