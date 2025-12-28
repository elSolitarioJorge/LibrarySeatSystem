package com.libraryseat.service;

import com.libraryseat.model.Seat;

import java.util.ArrayList;
import java.util.List;

public class SeatService {
    private final DataContext ctx;

    public SeatService(DataContext ctx) {
        this.ctx = ctx;
    }

    public boolean addSeat(String id, String room, String zone, boolean hasPower, boolean nearWindow) {
        if (id == null || id.isBlank()) return false;
        if (ctx.seats.containsKey(id)) return false;
        if (room == null || room.isBlank()) room = "UNKNOWN";
        if (zone == null || zone.isBlank()) zone = "QUIET";
        ctx.seats.put(id, new Seat(id, room, zone.toUpperCase(), hasPower, nearWindow));
        return true;
    }

    public Seat getSeat(String id) {
        return ctx.seats.get(id);
    }

    public boolean removeSeat(String id) {
        return ctx.seats.remove(id) != null;
    }

    public List<Seat> listSeats() {
        return new ArrayList<>(ctx.seats.values());
    }
}
