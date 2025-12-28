package com.libraryseat.model;

public class User {
    public String id;
    public String name;
    public int credit = 100;
    public int violations = 0;

    public User(String id, String name) {
        this.id = id;
        this.name = name;
    }

    @Override
    public String toString() {
        return "User{id='" + id + "', name='" + name + "', credit=" + credit + ", violations=" + violations + "}";
    }
}
