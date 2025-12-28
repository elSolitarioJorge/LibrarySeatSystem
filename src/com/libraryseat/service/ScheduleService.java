package com.libraryseat.service;

import com.libraryseat.model.Reservation;

import java.util.Map;
import java.util.TreeMap;

public class ScheduleService {
    private final DataContext ctx;

    public ScheduleService(DataContext ctx) {
        this.ctx = ctx;
    }

    // TreeMap 前驱/后继冲突判断
    public boolean canReserve(String seatId, int start, int end) {
        if (start >= end) return false;

        TreeMap<Integer, Reservation> tm = ctx.seatSchedules.get(seatId);
        if (tm == null) return true;

        Map.Entry<Integer, Reservation> prev = tm.floorEntry(start);
        if (prev != null) {
            Reservation r = prev.getValue();
            if (!"CANCELED".equals(r.state) && !"FINISHED".equals(r.state) && r.endMin > start) return false;
        }

        Map.Entry<Integer, Reservation> next = tm.ceilingEntry(start);
        if (next != null) {
            Reservation r = next.getValue();
            if (!"CANCELED".equals(r.state) && !"FINISHED".equals(r.state) && r.startMin < end) return false;
        }
        return true;
    }

    public void addToSchedule(Reservation r) {
        ctx.seatSchedules.computeIfAbsent(r.seatId, k -> new TreeMap<>()).put(r.startMin, r);
    }

    public void removeFromSchedule(Reservation r) {
        TreeMap<Integer, Reservation> tm = ctx.seatSchedules.get(r.seatId);
        if (tm != null) tm.remove(r.startMin);
    }

    public TreeMap<Integer, Reservation> getSeatSchedule(String seatId) {
        return ctx.seatSchedules.getOrDefault(seatId, new TreeMap<>());
    }
}
