package com.libraryseat.model;

import com.libraryseat.util.TimeUtil;

public class Reservation {
    public String id;      // R0001
    public String userId;
    public String seatId;
    public int startMin;
    public int endMin;

    // BOOKED / CHECKED_IN / AWAY / FINISHED / CANCELED
    public String state;

    public Reservation(String id, String userId, String seatId, int startMin, int endMin, String state) {
        this.id = id;
        this.userId = userId;
        this.seatId = seatId;
        this.startMin = startMin;
        this.endMin = endMin;
        this.state = state;
    }

    @Override
    public String toString() {
        return "Reservation{id='" + id + "', userId='" + userId + "', seatId='" + seatId + "', " +
                "start=" + TimeUtil.fmt(startMin) + ", end=" + TimeUtil.fmt(endMin) + ", state='" + state + "'}";
    }
}
