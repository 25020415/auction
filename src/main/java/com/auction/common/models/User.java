package com.auction.common.models;

import java.io.Serializable;
// class này chỉ chứa dữ liệu, ko chứa logic
public abstract class User implements Serializable {
    // Serializable cho phép object User gửi qua network, lưu file, truyền giữa client-server
    // client -> gửi user -> server
    private String id;
    private String username;
    private String password;
    private static final long serialVersionUID = 1L;
    protected Role role;

    public User(String i,String u, String p, Role r) {
        id=i;
        username = u;
        password = p;
        role=r;
    }

    public String getUsername() { return username; }
    public String getPassword() { return password; }
    public String getId() { return id; }


    public void setUsername(String u) { username = u; }
    public void setPassword(String p) { password = p; }
    public void setId(String i) { id=i;}

    public Role getRole() { return role; }
}