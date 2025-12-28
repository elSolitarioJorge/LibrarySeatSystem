package com.libraryseat.service;

import com.libraryseat.model.Event;
import com.libraryseat.model.Reservation;
import com.libraryseat.model.Seat;
import com.libraryseat.model.User;
import com.libraryseat.model.WaitRequest;

import java.util.*;

public class DataContext {
    public final Map<String, User> users = new HashMap<>();
    public final Map<String, Seat> seats = new HashMap<>();
    public final Map<String, Reservation> reservations = new HashMap<>();

    // seatId -> TreeMap(startMin -> Reservation)
    public final Map<String, TreeMap<Integer, Reservation>> seatSchedules = new HashMap<>();

    // 候补
    public final Map<String, WaitRequest> waitMap = new HashMap<>();
    public final PriorityQueue<WaitRequest> waitQueue = new PriorityQueue<>((a, b) -> {
        int t = Long.compare(a.requestTime, b.requestTime); // 等待更久优先
        if (t != 0) return t;
        return a.id.compareTo(b.id);
    });

    // 事件
    public final Map<String, Event> eventMap = new HashMap<>();
    public final PriorityQueue<Event> eventQueue = new PriorityQueue<>((a, b) -> {
        int t = Integer.compare(a.timeMin, b.timeMin);
        if (t != 0) return t;
        return a.id.compareTo(b.id);
    });

    // (reservationId + "#" + type) -> eventId，用于快速“取消旧事件”
    public final Map<String, String> resTypeToEventId = new HashMap<>();

    // 模拟当前时间（分钟）
    public int nowMin = 0;
}
