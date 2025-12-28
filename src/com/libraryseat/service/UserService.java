package com.libraryseat.service;

import com.libraryseat.model.User;

import java.util.ArrayList;
import java.util.List;

public class UserService {
    private final DataContext ctx;

    public UserService(DataContext ctx) {
        this.ctx = ctx;
    }

    public boolean addUser(String id, String name) {
        if (id == null || id.isBlank() || name == null || name.isBlank()) return false;
        if (ctx.users.containsKey(id)) return false;
        ctx.users.put(id, new User(id, name));
        return true;
    }

    public User getUser(String id) {
        return ctx.users.get(id);
    }

    public boolean removeUser(String id) {
        return ctx.users.remove(id) != null;
    }

    public List<User> listUsers() {
        return new ArrayList<>(ctx.users.values());
    }

    public void addViolation(String id, int creditPenalty) {
        User u = ctx.users.get(id);
        if (u == null) return;
        u.violations += 1;
        u.credit = Math.max(0, u.credit - Math.max(0, creditPenalty));
    }
}
