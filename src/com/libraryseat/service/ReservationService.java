package com.libraryseat.service;

import com.libraryseat.model.Reservation;
import com.libraryseat.model.Seat;

import java.util.*;
import java.util.concurrent.atomic.AtomicInteger;

public class ReservationService {
    private final DataContext ctx;
    private final SeatIndex index;
    private final ScheduleService schedule;

    private final AtomicInteger seq = new AtomicInteger(1);

    public ReservationService(DataContext ctx, SeatIndex index, ScheduleService schedule) {
        this.ctx = ctx;
        this.index = index;
        this.schedule = schedule;
    }

    public Reservation getReservation(String id) {
        return ctx.reservations.get(id);
    }

    public List<Reservation> listAll() {
        List<Reservation> list = new ArrayList<>(ctx.reservations.values());
        list.sort(Comparator.comparingInt(a -> a.startMin));
        return list;
    }

    // 智能分配：同 zone 内打分挑最优座位
    // needPower/needWindow 为 true 表示“必须”，为 false 表示“可选偏好”（有则更好）
    public Reservation createReservationSmart(String userId, String zone, boolean needPower, boolean needWindow, int start, int end) {
        if (!ctx.users.containsKey(userId)) return null;
        if (zone == null || zone.isBlank()) zone = "QUIET";
        zone = zone.toUpperCase();
        if (ctx.seats.isEmpty()) return null;
        if (start >= end) return null;

        Set<String> candidates = index.getByZone(zone);
        if (candidates.isEmpty()) return null;

        String bestSeatId = null;
        int bestScore = Integer.MIN_VALUE;

        for (String seatId : candidates) {
            Seat s = ctx.seats.get(seatId);
            if (s == null) continue;

            // 必须条件
            if (needPower && !s.hasPower) continue;
            if (needWindow && !s.nearWindow) continue;

            // 时间冲突
            if (!schedule.canReserve(seatId, start, end)) continue;

            int score = 0;
            // zone 必须相同（候选已限定 zone）
            score += 100;

            // 偏好打分：如果不是必须，也尽量满足
            if (s.hasPower) score += (needPower ? 30 : 8);
            if (s.nearWindow) score += (needWindow ? 20 : 6);

            // 稍微稳定一点：seatId 小的优先（方便演示复现）
            score -= seatId.hashCode() & 7;

            if (score > bestScore) {
                bestScore = score;
                bestSeatId = seatId;
            }
        }

        if (bestSeatId == null) return null;
        return createReservationOnSeat(userId, bestSeatId, start, end);
    }

    public Reservation createReservationOnSeat(String userId, String seatId, int start, int end) {
        if (!ctx.users.containsKey(userId)) return null;
        if (!ctx.seats.containsKey(seatId)) return null;
        if (!schedule.canReserve(seatId, start, end)) return null;

        String rid = String.format("R%04d", seq.getAndIncrement());
        Reservation r = new Reservation(rid, userId, seatId, start, end, "BOOKED");

        ctx.reservations.put(r.id, r);
        schedule.addToSchedule(r);
        return r;
    }

    // 取消（释放座位）
    public boolean cancel(String reservationId) {
        Reservation r = ctx.reservations.get(reservationId);
        if (r == null) return false;
        if ("CANCELED".equals(r.state) || "FINISHED".equals(r.state)) return false;

        r.state = "CANCELED";
        schedule.removeFromSchedule(r);
        return true;
    }

    public boolean checkIn(String reservationId, int nowMin) {
        Reservation r = ctx.reservations.get(reservationId);
        if (r == null) return false;
        if (!"BOOKED".equals(r.state) && !"AWAY".equals(r.state)) return false;
        // 允许提前签到也行，这里不限制
        r.state = "CHECKED_IN";
        return true;
    }

    public boolean setAway(String reservationId) {
        Reservation r = ctx.reservations.get(reservationId);
        if (r == null) return false;
        if (!"CHECKED_IN".equals(r.state)) return false;
        r.state = "AWAY";
        return true;
    }

    public boolean back(String reservationId) {
        Reservation r = ctx.reservations.get(reservationId);
        if (r == null) return false;
        if (!"AWAY".equals(r.state)) return false;
        r.state = "CHECKED_IN";
        return true;
    }

    public boolean finish(String reservationId) {
        Reservation r = ctx.reservations.get(reservationId);
        if (r == null) return false;
        if ("FINISHED".equals(r.state) || "CANCELED".equals(r.state)) return false;
        r.state = "FINISHED";
        schedule.removeFromSchedule(r);
        return true;
    }
}
