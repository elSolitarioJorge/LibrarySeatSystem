package com.libraryseat.service;

import com.libraryseat.model.Event;
import com.libraryseat.model.Reservation;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

public class EventService {
    public static final String CHECKIN_DEADLINE = "CHECKIN_DEADLINE";
    public static final String END_RESERVATION = "END_RESERVATION";
    public static final String AWAY_DEADLINE = "AWAY_DEADLINE";

    private final DataContext ctx;
    private final ReservationService reservationService;
    private final WaitListService waitListService;
    private final UserService userService;

    private final AtomicInteger seq = new AtomicInteger(1);

    // 规则参数
    public int checkinGraceMin = 15; // 预约开始后 15 分钟内必须签到
    public int awayMaxMin = 20;      // 暂离最多 20 分钟

    public EventService(DataContext ctx,
                        ReservationService reservationService,
                        WaitListService waitListService,
                        UserService userService) {
        this.ctx = ctx;
        this.reservationService = reservationService;
        this.waitListService = waitListService;
        this.userService = userService;
    }

    private String key(String reservationId, String type) {
        return reservationId + "#" + type;
    }

    public void deactivateEvent(String reservationId, String type) {
        String k = key(reservationId, type);
        String eid = ctx.resTypeToEventId.get(k);
        if (eid == null) return;
        Event e = ctx.eventMap.get(eid);
        if (e != null) e.active = false;
        ctx.resTypeToEventId.remove(k);
    }

    public Event scheduleEvent(String reservationId, String type, int timeMin) {
        // 同类事件只保留一个（避免重复）
        deactivateEvent(reservationId, type);

        String id = String.format("E%04d", seq.getAndIncrement());
        Event e = new Event(id, timeMin, type, reservationId);
        ctx.eventMap.put(e.id, e);
        ctx.eventQueue.add(e);
        ctx.resTypeToEventId.put(key(reservationId, type), e.id);
        return e;
    }

    // 创建预约后需要登记事件
    public void onReservationCreated(Reservation r) {
        // 签到截止：start + grace
        scheduleEvent(r.id, CHECKIN_DEADLINE, r.startMin + checkinGraceMin);
        // 到期结束：end
        scheduleEvent(r.id, END_RESERVATION, r.endMin);
    }

    // 暂离后登记暂离超时事件
    public void onSetAway(Reservation r) {
        scheduleEvent(r.id, AWAY_DEADLINE, ctx.nowMin + awayMaxMin);
    }

    // 回来后取消暂离事件
    public void onBack(Reservation r) {
        deactivateEvent(r.id, AWAY_DEADLINE);
    }

    // 取消/结束时清理事件
    public void onClosed(Reservation r) {
        deactivateEvent(r.id, CHECKIN_DEADLINE);
        deactivateEvent(r.id, END_RESERVATION);
        deactivateEvent(r.id, AWAY_DEADLINE);
    }

    // 处理到期事件：返回“发生了哪些变化”的文本，方便你在控制台展示
    public List<String> processDueEvents(int nowMin) {
        ctx.nowMin = nowMin;
        List<String> logs = new ArrayList<>();

        while (!ctx.eventQueue.isEmpty()) {
            Event e = ctx.eventQueue.peek();
            if (e.timeMin > nowMin) break;

            ctx.eventQueue.poll();
            if (e == null || !e.active) continue;

            Reservation r = reservationService.getReservation(e.reservationId);
            if (r == null) {
                e.active = false;
                continue;
            }

            // 根据事件类型处理
            switch (e.type) {
                case CHECKIN_DEADLINE -> {
                    // 超时未签到仍是 BOOKED => 取消 + 扣分 + 释放座位 + 尝试补位
                    if ("BOOKED".equals(r.state)) {
                        boolean ok = reservationService.cancel(r.id);
                        if (ok) {
                            userService.addViolation(r.userId, 20);
                            logs.add("[事件] 未签到超时，取消预约 " + r.id + " 并扣分(20)");
                            onClosed(r);

                            Reservation filled = waitListService.tryFillSeat(r.seatId, reservationService);
                            if (filled != null) {
                                logs.add("[候补] 补位成功：" + filled);
                                onReservationCreated(filled);
                            }
                        }
                    }
                }
                case END_RESERVATION -> {
                    // 到期直接结束（BOOKED/CHECKED_IN/AWAY 都结束）
                    if (!"FINISHED".equals(r.state) && !"CANCELED".equals(r.state)) {
                        boolean ok = reservationService.finish(r.id);
                        if (ok) {
                            logs.add("[事件] 到期结束预约 " + r.id);
                            onClosed(r);

                            Reservation filled = waitListService.tryFillSeat(r.seatId, reservationService);
                            if (filled != null) {
                                logs.add("[候补] 补位成功：" + filled);
                                onReservationCreated(filled);
                            }
                        }
                    }
                }
                case AWAY_DEADLINE -> {
                    // 暂离超时仍是 AWAY => 结束并释放（可改为取消并扣分）
                    if ("AWAY".equals(r.state)) {
                        boolean ok = reservationService.finish(r.id);
                        if (ok) {
                            userService.addViolation(r.userId, 10);
                            logs.add("[事件] 暂离超时，结束预约 " + r.id + " 并扣分(10)");
                            onClosed(r);

                            Reservation filled = waitListService.tryFillSeat(r.seatId, reservationService);
                            if (filled != null) {
                                logs.add("[候补] 补位成功：" + filled);
                                onReservationCreated(filled);
                            }
                        }
                    }
                }
                default -> { /* ignore */ }
            }

            e.active = false;
        }

        return logs;
    }
}
