package com.auction.common.models;

public class Bidder extends User{
    private Double balance=0.0;
    // số dư tài khoản
    private static final long serialVersionUID = 1L;

    public Bidder(long id, String username, String password) {
        super(id, username, password, Role.BIDDER);
    }
    public Bidder(){};

    public Double getBalance(){
        return  balance;
    }
    public void setBalance(Double b){
        balance=b;
    }
}
