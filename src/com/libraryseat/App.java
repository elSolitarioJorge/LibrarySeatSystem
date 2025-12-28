package com.libraryseat;

import com.libraryseat.model.Reservation;
import com.libraryseat.model.Seat;
import com.libraryseat.model.User;
import com.libraryseat.model.WaitRequest;
import com.libraryseat.service.*;
import com.libraryseat.store.CsvStore;
import com.libraryseat.util.TimeUtil;

import java.util.List;
import java.util.Map;
import java.util.Scanner;
import java.util.TreeMap;

public class App {
    public static void main(String[] args) {
        Scanner sc = new Scanner(System.in);

        DataContext ctx = new DataContext();
        UserService userService = new UserService(ctx);
        SeatService seatService = new SeatService(ctx);

        SeatIndex seatIndex = new SeatIndex();
        ScheduleService scheduleService = new ScheduleService(ctx);
        ReservationService reservationService = new ReservationService(ctx, seatIndex, scheduleService);
        WaitListService waitListService = new WaitListService(ctx, scheduleService);
        EventService eventService = new EventService(ctx, reservationService, waitListService, userService);

        // ===== 启动加载 =====
        CsvStore.loadUsers(ctx.users);
        CsvStore.loadSeats(ctx.seats);
        CsvStore.loadReservations(ctx.reservations);
        CsvStore.loadWaitList(ctx.waitMap);
        CsvStore.loadEvents(ctx.eventMap);

        // rebuild seat index
        seatIndex.rebuild(ctx.seats.values());

        // rebuild seat schedules from reservations
        ctx.seatSchedules.clear();
        for (Reservation r : ctx.reservations.values()) {
            if (!"CANCELED".equals(r.state) && !"FINISHED".equals(r.state)) {
                scheduleService.addToSchedule(r);
            }
        }

        // rebuild wait PQ
        ctx.waitQueue.clear();
        for (WaitRequest w : ctx.waitMap.values()) {
            if (w.active) ctx.waitQueue.add(w);
        }

        // rebuild event PQ + resType index（尽力恢复）
        ctx.eventQueue.clear();
        ctx.resTypeToEventId.clear();
        for (var e : ctx.eventMap.values()) {
            if (e.active) ctx.eventQueue.add(e);
            // 仅用于“快速取消旧事件”，重启后可能不完整，但不影响正确性
            ctx.resTypeToEventId.put(e.reservationId + "#" + e.type, e.id);
        }

        // 默认当前时间
        ctx.nowMin = 0;

        while (true) {
            clearScreen();
            // 每轮菜单前先处理已到期事件
            processAndPersist(ctx, eventService);

            System.out.println("\n==== 图书馆座位智能分配系统 ====");
            System.out.println("当前时间：" + TimeUtil.fmt(ctx.nowMin));
            System.out.println("1. 用户管理");
            System.out.println("2. 座位管理");
            System.out.println("3. 预约/使用管理");
            System.out.println("4. 候补队列");
            System.out.println("5. 查看座位日程表(TreeMap)");
            System.out.println("6. 推进时间/处理事件(最小堆)");
            System.out.println("7. 今日看板");
            System.out.println("0. 退出");
            System.out.print("请选择：");

            String choice = sc.nextLine().trim();
            switch (choice) {
                case "1" -> userMenu(sc, userService, ctx);
                case "2" -> seatMenu(sc, seatService, ctx, seatIndex);
                case "3" -> reservationMenu(sc, reservationService, waitListService, eventService, ctx);
                case "4" -> waitMenu(sc, waitListService, ctx);
                case "5" -> scheduleMenu(sc, scheduleService);
                case "6" -> timeMenu(sc, ctx, eventService);
                case "7" -> dashboard(sc, ctx);
                case "0" -> {
                    persistAll(ctx);
                    System.out.println("已保存数据，系统退出");
                    return;
                }
                default -> System.out.println("无效选项");
            }
        }
    }

    // ====== 通用：处理事件并持久化 ======
    private static void processAndPersist(DataContext ctx, EventService eventService) {
        List<String> logs = eventService.processDueEvents(ctx.nowMin);
        if (!logs.isEmpty()) {
            for (String s : logs) System.out.println(s);
            // 事件可能导致预约/候补变化，统一落盘
            persistAll(ctx);
        }
    }

    private static void persistAll(DataContext ctx) {
        CsvStore.saveUsers(ctx.users.values());
        CsvStore.saveSeats(ctx.seats.values());
        CsvStore.saveReservations(ctx.reservations.values());
        CsvStore.saveWaitList(ctx.waitMap.values());
        CsvStore.saveEvents(ctx.eventMap.values());
    }

    // ====== 用户管理 ======
    private static void userMenu(Scanner sc, UserService userService, DataContext ctx) {
        while (true) {
            clearScreen();
            System.out.println("\n-- 用户管理 --");
            System.out.println("1. 新增用户");
            System.out.println("2. 查询用户");
            System.out.println("3. 删除用户");
            System.out.println("4. 列出所有用户");
            System.out.println("0. 返回");
            System.out.print("请选择：");

            String c = sc.nextLine().trim();
            clearScreen();
            switch (c) {
                case "1" -> {
                    System.out.print("输入学号：");
                    String id = sc.nextLine().trim();
                    System.out.print("输入姓名：");
                    String name = sc.nextLine().trim();
                    boolean ok = userService.addUser(id, name);
                    System.out.println(ok ? "新增成功" : "新增失败：学号已存在或输入非法");
                    if (ok) CsvStore.saveUsers(ctx.users.values());
                }
                case "2" -> {
                    System.out.print("输入学号：");
                    String id = sc.nextLine().trim();
                    User u = userService.getUser(id);
                    System.out.println(u == null ? "未找到该用户" : u);
                }
                case "3" -> {
                    System.out.print("输入学号：");
                    String id = sc.nextLine().trim();
                    boolean ok = userService.removeUser(id);
                    System.out.println(ok ? "删除成功" : "删除失败：用户不存在");
                    if (ok) CsvStore.saveUsers(ctx.users.values());
                }
                case "4" -> {
                    List<User> list = userService.listUsers();
                    if (list.isEmpty()) System.out.println("暂无用户");
                    else {
                        System.out.println("用户列表：");
                        for (User u : list) System.out.println("  " + u);
                    }
                }
                case "0" -> { return; }
                default -> System.out.println("无效选项");
            }
            pause(sc);
        }
    }

    // ====== 座位管理 ======
    private static void seatMenu(Scanner sc, SeatService seatService, DataContext ctx, SeatIndex seatIndex) {
        while (true) {
            clearScreen();
            System.out.println("\n-- 座位管理 --");
            System.out.println("1. 新增座位");
            System.out.println("2. 查询座位");
            System.out.println("3. 删除座位");
            System.out.println("4. 列出所有座位");
            System.out.println("0. 返回");
            System.out.print("请选择：");

            String c = sc.nextLine().trim();
            clearScreen();
            switch (c) {
                case "1" -> {
                    System.out.print("座位ID(如S001)：");
                    String id = sc.nextLine().trim();
                    System.out.print("房间(如RoomA)：");
                    String room = sc.nextLine().trim();
                    System.out.print("区域(QUIET/TALK)：");
                    String zone = sc.nextLine().trim();
                    System.out.print("是否插座(true/false)：");
                    boolean hasPower = Boolean.parseBoolean(sc.nextLine().trim());
                    System.out.print("是否靠窗(true/false)：");
                    boolean nearWindow = Boolean.parseBoolean(sc.nextLine().trim());

                    boolean ok = seatService.addSeat(id, room, zone, hasPower, nearWindow);
                    System.out.println(ok ? "新增成功" : "新增失败：座位ID已存在或输入非法");
                    if (ok) {
                        CsvStore.saveSeats(ctx.seats.values());
                        seatIndex.rebuild(ctx.seats.values());
                    }
                }
                case "2" -> {
                    System.out.print("输入座位ID：");
                    String id = sc.nextLine().trim();
                    Seat s = seatService.getSeat(id);
                    System.out.println(s == null ? "未找到该座位" : s);
                }
                case "3" -> {
                    System.out.print("输入座位ID：");
                    String id = sc.nextLine().trim();
                    boolean ok = seatService.removeSeat(id);
                    System.out.println(ok ? "删除成功" : "删除失败：座位不存在");
                    if (ok) {
                        CsvStore.saveSeats(ctx.seats.values());
                        seatIndex.rebuild(ctx.seats.values());
                    }
                }
                case "4" -> {
                    List<Seat> list = seatService.listSeats();
                    if (list.isEmpty()) System.out.println("暂无座位");
                    else {
                        System.out.println("座位列表：");
                        for (Seat s : list) System.out.println("  " + s);
                    }
                }
                case "0" -> { return; }
                default -> System.out.println("无效选项");
            }
            pause(sc);
        }
    }

    // ====== 预约/使用管理 ======
    private static void reservationMenu(Scanner sc,
                                        ReservationService reservationService,
                                        WaitListService waitListService,
                                        EventService eventService,
                                        DataContext ctx) {
        while (true) {
            clearScreen();
            System.out.println("\n-- 预约/使用管理 --");
            System.out.println("1. 创建预约(智能分配)");
            System.out.println("2. 签到(CHECKED_IN)");
            System.out.println("3. 暂离(AWAY)");
            System.out.println("4. 归来(CHECKED_IN)");
            System.out.println("5. 取消预约(释放+补位)");
            System.out.println("6. 手动结束(FINISHED)");
            System.out.println("7. 列出所有预约");
            System.out.println("0. 返回");
            System.out.print("请选择：");

            String c = sc.nextLine().trim();
            clearScreen();
            switch (c) {
                case "1" -> {
                    System.out.print("输入用户学号：");
                    String userId = sc.nextLine().trim();

                    System.out.print("区域(QUIET/TALK)：");
                    String zone = sc.nextLine().trim();

                    System.out.print("是否必须插座(true/false)：");
                    boolean needPower = Boolean.parseBoolean(sc.nextLine().trim());

                    System.out.print("是否必须靠窗(true/false)：");
                    boolean needWindow = Boolean.parseBoolean(sc.nextLine().trim());

                    System.out.print("开始时间(分钟，如540=09:00)：");
                    int start = Integer.parseInt(sc.nextLine().trim());

                    System.out.print("结束时间(分钟，如600=10:00)：");
                    int end = Integer.parseInt(sc.nextLine().trim());
                    if (end <= start) {
                        System.out.println("预约失败：输入非法，预约开始时间不能大于结束时间");
                    } else {
                        Reservation r = reservationService.createReservationSmart(userId, zone, needPower, needWindow, start, end);
                        if (r == null) {
                            System.out.println("预约失败：已加入候补队列。");
                            var w = waitListService.enqueue(userId, zone, needPower, needWindow, start, end);
                            if (w != null) System.out.println("候补成功：" + w);
                            persistAll(ctx);
                        } else {
                            System.out.println("预约成功：" + r);
                            eventService.onReservationCreated(r);
                            persistAll(ctx);
                        }
                    }
                }
                case "2" -> {
                    System.out.print("输入预约ID：");
                    String rid = sc.nextLine().trim();
                    Reservation r = reservationService.getReservation(rid);
                    boolean ok = reservationService.checkIn(rid, ctx.nowMin);
                    System.out.println(ok ? "签到成功" : "签到失败：状态不允许/不存在");
                    if (ok && r != null) {
                        // 签到后不再需要签到截止事件
                        eventService.deactivateEvent(r.id, EventService.CHECKIN_DEADLINE);
                        persistAll(ctx);
                    }
                }
                case "3" -> {
                    System.out.print("输入预约ID：");
                    String rid = sc.nextLine().trim();
                    Reservation r = reservationService.getReservation(rid);
                    boolean ok = reservationService.setAway(rid);
                    System.out.println(ok ? "暂离成功" : "暂离失败：必须先签到");
                    if (ok && r != null) {
                        eventService.onSetAway(r);
                        persistAll(ctx);
                    }
                }
                case "4" -> {
                    System.out.print("输入预约ID：");
                    String rid = sc.nextLine().trim();
                    Reservation r = reservationService.getReservation(rid);
                    boolean ok = reservationService.back(rid);
                    System.out.println(ok ? "归来成功" : "归来失败：当前不是暂离状态");
                    if (ok && r != null) {
                        eventService.onBack(r);
                        persistAll(ctx);
                    }
                }
                case "5" -> {
                    System.out.print("输入预约ID：");
                    String rid = sc.nextLine().trim();
                    Reservation old = reservationService.getReservation(rid);
                    boolean ok = reservationService.cancel(rid);
                    System.out.println(ok ? "取消成功" : "取消失败：不存在或已结束/取消");
                    if (ok && old != null) {
                        eventService.onClosed(old);

                        // 释放后补位
                        Reservation filled = waitListService.tryFillSeat(old.seatId, reservationService);
                        if (filled != null) {
                            System.out.println("候补补位成功：" + filled);
                            eventService.onReservationCreated(filled);
                        } else {
                            System.out.println("暂无可补位的候补请求");
                        }
                        persistAll(ctx);
                    }
                }
                case "6" -> {
                    System.out.print("输入预约ID：");
                    String rid = sc.nextLine().trim();
                    Reservation old = reservationService.getReservation(rid);
                    boolean ok = reservationService.finish(rid);
                    System.out.println(ok ? "结束成功" : "结束失败：不存在或已结束/取消");
                    if (ok && old != null) {
                        eventService.onClosed(old);

                        Reservation filled = waitListService.tryFillSeat(old.seatId, reservationService);
                        if (filled != null) {
                            System.out.println("候补补位成功：" + filled);
                            eventService.onReservationCreated(filled);
                        }
                        persistAll(ctx);
                    }
                }
                case "7" -> {
                    List<Reservation> list = reservationService.listAll();
                    if (list.isEmpty()) System.out.println("暂无预约");
                    else {
                        System.out.println("预约列表：");
                        for (Reservation r : list) System.out.println("  " + r);
                    }
                }
                case "0" -> { return; }
                default -> System.out.println("无效选项");
            }
            pause(sc);
        }
    }

    // ====== 候补队列 ======
    private static void waitMenu(Scanner sc, WaitListService waitListService, DataContext ctx) {
        while (true) {
            clearScreen();
            System.out.println("\n-- 候补队列 --");
            System.out.println("1. 查看候补列表");
            System.out.println("2. 取消候补");
            System.out.println("0. 返回");
            System.out.print("请选择：");

            String c = sc.nextLine().trim();
            clearScreen();
            switch (c) {
                case "1" -> {
                    var list = waitListService.listAll();
                    if (list.isEmpty()) System.out.println("暂无候补");
                    else {
                        System.out.println("候补列表：");
                        for (var w : list) System.out.println("  " + w);
                    }
                }
                case "2" -> {
                    System.out.print("输入候补ID(如W0001)：");
                    String wid = sc.nextLine().trim();
                    boolean ok = waitListService.cancelWait(wid);
                    System.out.println(ok ? "取消候补成功" : "取消失败：候补不存在");
                    if (ok) CsvStore.saveWaitList(ctx.waitMap.values());
                }
                case "0" -> { return; }
                default -> System.out.println("无效选项");
            }
            pause(sc);
        }
    }

    // ====== 查看座位日程（TreeMap） ======
    private static void scheduleMenu(Scanner sc, ScheduleService scheduleService) {
        clearScreen();
        System.out.print("输入座位ID：");
        String seatId = sc.nextLine().trim();
        TreeMap<Integer, Reservation> tm = scheduleService.getSeatSchedule(seatId);
        if (tm.isEmpty()) {
            System.out.println("该座位暂无占用日程");
            return;
        }
        System.out.println("座位 " + seatId + " 日程表(start->reservation)：");
        for (Map.Entry<Integer, Reservation> e : tm.entrySet()) {
            System.out.println("  " + TimeUtil.fmt(e.getKey()) + " -> " + e.getValue());
        }
        pause(sc);
    }

    // ====== 时间推进 & 事件处理 ======
    private static void timeMenu(Scanner sc, DataContext ctx, EventService eventService) {
        clearScreen();
        System.out.print("输入当前时间分钟(如540=09:00)：");
        ctx.nowMin = Integer.parseInt(sc.nextLine().trim());

        List<String> logs = eventService.processDueEvents(ctx.nowMin);
        if (logs.isEmpty()) System.out.println("无到期事件");
        else {
            for (String s : logs) System.out.println(s);
        }
        pause(sc);
    }

    // ====== 今日看板 ======
    private static void dashboard(Scanner sc, DataContext ctx) {
        int totalSeats = ctx.seats.size();
        int activeRes = 0;
        int checkedIn = 0;
        int away = 0;
        int booked = 0;

        for (Reservation r : ctx.reservations.values()) {
            if ("CANCELED".equals(r.state) || "FINISHED".equals(r.state)) continue;
            activeRes++;
            if ("CHECKED_IN".equals(r.state)) checkedIn++;
            else if ("AWAY".equals(r.state)) away++;
            else if ("BOOKED".equals(r.state)) booked++;
        }

        clearScreen();
        System.out.println("\n==== 今日看板 ====");
        System.out.println("座位总数: " + totalSeats);
        System.out.println("进行中预约: " + activeRes + " (BOOKED=" + booked + ", CHECKED_IN=" + checkedIn + ", AWAY=" + away + ")");
        System.out.println("候补人数: " + ctx.waitMap.size());
        System.out.println("待处理事件数(活跃): " + ctx.eventQueue.size());
        pause(sc);
    }

    private static void clearScreen() {
        try {
            // Windows 终端清屏
            new ProcessBuilder("cmd", "/c", "cls")
                    .inheritIO()
                    .start()
                    .waitFor();
        } catch (Exception e) {
            // 兜底：打印很多行让旧内容“滚走”
            for (int i = 0; i < 60; i++) System.out.println();
        }
    }

    private static void pause(Scanner sc) {
        System.out.print("\n按回车继续...");
        sc.nextLine();
    }

}
