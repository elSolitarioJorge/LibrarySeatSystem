package com.libraryseat.model;

import com.libraryseat.util.TimeUtil;

public class Event {
    public String id;           // E0001
    public int timeMin;         // 触发时间（分钟）
    public String type;         // CHECKIN_DEADLINE / END_RESERVATION / AWAY_DEADLINE
    public String reservationId;
    public boolean active = true;

    public Event(String id, int timeMin, String type, String reservationId) {
        this.id = id;
        this.timeMin = timeMin;
        this.type = type;
        this.reservationId = reservationId;
    }

    @Override
    public String toString() {
        return "Event{id='" + id + "', time=" + TimeUtil.fmt(timeMin) +
                ", type='" + type + "', reservationId='" + reservationId + "', active=" + active + "}";
    }
}
