package com.auction.common.models;

public class Bidder extends User{
    private Double balance;
    // số dư tài khoản
    private static final long serialVersionUID = 1L;

    public Bidder(String id, String username, String password, double b) {
        super(id, username, password);
        balance = b;
    }

    public String getRole() {
        return "BIDDER";
    }

    public Double getBalance(){
        return  balance;
    }

    public void setBalance(Double b){
        balance=b;
    }
}
