package com.libraryseat.service;

import com.libraryseat.model.Reservation;
import com.libraryseat.model.Seat;
import com.libraryseat.model.User;
import com.libraryseat.model.WaitRequest;

import java.util.*;
import java.util.concurrent.atomic.AtomicInteger;

public class WaitListService {
    private final DataContext ctx;
    private final ScheduleService scheduleService;
    private final AtomicInteger seq = new AtomicInteger(1);

    public WaitListService(DataContext ctx, ScheduleService scheduleService) {
        this.ctx = ctx;
        this.scheduleService = scheduleService;
    }

    public WaitRequest enqueue(String userId, String zone, boolean needPower, boolean needWindow, int start, int end) {
        if (!ctx.users.containsKey(userId)) return null;
        if (zone == null || zone.isBlank()) zone = "QUIET";
        zone = zone.toUpperCase();
        String wid = String.format("W%04d", seq.getAndIncrement());
        WaitRequest w = new WaitRequest(wid, userId, zone, needPower, needWindow, start, end, System.currentTimeMillis());
        ctx.waitMap.put(w.id, w);
        ctx.waitQueue.add(w);
        return w;
    }

    public boolean cancelWait(String waitId) {
        WaitRequest w = ctx.waitMap.get(waitId);
        if (w == null) return false;
        w.active = false;      // 惰性删除
        ctx.waitMap.remove(waitId);
        return true;
    }

    public List<WaitRequest> listAll() {
        List<WaitRequest> list = new ArrayList<>(ctx.waitMap.values());
        list.sort(Comparator.comparingLong(a -> a.requestTime));
        return list;
    }

    // seat 释放后：尝试从候补里选一个最合适的补位
    public Reservation tryFillSeat(String seatId, ReservationService reservationService) {
        Seat seat = ctx.seats.get(seatId);
        if (seat == null) return null;

        List<WaitRequest> polled = new ArrayList<>();
        WaitRequest best = null;

        int tries = 0;
        while (!ctx.waitQueue.isEmpty() && tries < 40) {
            WaitRequest w = ctx.waitQueue.poll();
            polled.add(w);
            tries++;

            if (w == null || !w.active) continue;

            // zone 必须匹配
            if (!seat.zone.equalsIgnoreCase(w.zone)) continue;

            // 必须条件
            if (w.needPower && !seat.hasPower) continue;
            if (w.needWindow && !seat.nearWindow) continue;

            // 时间冲突
            if (!scheduleService.canReserve(seatId, w.startMin, w.endMin)) continue;

            User u = ctx.users.get(w.userId);
            if (u == null) continue;

            // 选择策略：等待时间优先（已经由 PQ 粗排），信誉作为二级
            if (best == null) best = w;
            else {
                User bu = ctx.users.get(best.userId);
                int bc = bu == null ? 0 : bu.credit;
                if (u.credit > bc) best = w;
            }
        }

        // 重新放回除了 best 的
        for (WaitRequest w : polled) {
            if (w != null && w.active && (best == null || !w.id.equals(best.id))) {
                ctx.waitQueue.add(w);
            }
        }

        if (best == null) return null;

        best.active = false;
        ctx.waitMap.remove(best.id);

        return reservationService.createReservationOnSeat(best.userId, seatId, best.startMin, best.endMin);
    }
}
