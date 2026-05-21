package com.auction.common.models;

public class UserFactory {
    public static User createUser(long id, String name,String pass,Role role){
        if (role==Role.BIDDER){
            return new Bidder(id,name,pass);
        } else if (role==Role.SELLER){
            return new Seller(id,name,pass);
        } else {
            return new Admin(id, name, pass);
        }
    }
}
