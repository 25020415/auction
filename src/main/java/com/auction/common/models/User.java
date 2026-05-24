package com.auction.common.models;

import java.io.Serializable;
// class này chỉ chứa dữ liệu, ko chứa logic
public abstract class User implements Serializable {
    // Serializable cho phép object User gửi qua network, lưu file, truyền giữa client-server
    // client -> gửi user -> server
    private long id;
    private String userName;
    private String passWord;
    private static final long serialVersionUID = 1L;
    protected Role role;

    public User(){};

    public User(long i,String u, String p, Role r) {
        id=i;
        userName = u;
        passWord = p;
        role=r;
    }

    public String getUserName() { return userName; }
    public String getPassWord() { return passWord; }
    public long getId() { return id; }
    public Role getRole() { return role; }

    public void setUserName(String u) { userName = u; }
    public void setPassWord(String p) { passWord = p; }
    public void setId(long i) { id=i;}
    public void setRole(Role r) { role=r; }
    // Thêm vào dưới cùng của class User (trước dấu đóng ngoặc nhọn cuối cùng)
    private String status = "ACTIVE";
    
    public String getStatus() { return status; }
    public void setStatus(String s) { status = s; }
}