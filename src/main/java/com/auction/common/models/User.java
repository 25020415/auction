package com.auction.common.models;

import java.io.Serializable;
// class này chỉ chứa dữ liệu, ko chứa logic
public abstract class User implements Serializable {
    // Serializable cho phép object User gửi qua network, lưu file, truyền giữa client-server
    // client -> gửi user -> server
    private long id;
    private String username;
    private String password;
    private static final long serialVersionUID = 1L;
    private Role role;
    private UserStatus status;

    public User(){};

    public User(long id, String username, String password, Role role, UserStatus status) {
        this.id = id;
        this.username = username;
        this.password = password;
        this.role = role;
        this.status = status;
    }

    public String getUsername() { return username; }
    public String getPassword() { return password; }
    public long getId() { return id; }
    public Role getRole() { return role; }
    public UserStatus getStatus() { return status; }

    public void setUserName(String u) { userName = u; }
    public void setPassWord(String p) { passWord = p; }
    public void setId(long i) { id=i;}
    public void setRole(Role r) { role=r; }
    // Thêm vào dưới cùng của class User (trước dấu đóng ngoặc nhọn cuối cùng)
    private String status = "ACTIVE";
    
    public String getStatus() { return status; }
    public void setStatus(String s) { status = s; }
}