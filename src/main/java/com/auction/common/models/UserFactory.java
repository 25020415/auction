package com.auction.common.models;

public class UserFactory {
    public static User createUser(long id, String name,String pass,UserStatus status, Role role){
        if (role==Role.BIDDER){
            return new Bidder(id,name,pass,status);
        } else if (role==Role.SELLER){
            return new Seller(id,name,pass,status);
        } else {
            return new Admin(id, name, pass,status);
        }
    }
}
