package com.libraryseat.model;

public class Seat {
    public String id;          // S001
    public String room;        // RoomA
    public String zone;        // QUIET / TALK
    public boolean hasPower;   // 插座
    public boolean nearWindow; // 靠窗

    public Seat(String id, String room, String zone, boolean hasPower, boolean nearWindow) {
        this.id = id;
        this.room = room;
        this.zone = zone;
        this.hasPower = hasPower;
        this.nearWindow = nearWindow;
    }

    @Override
    public String toString() {
        return "Seat{id='" + id + "', room='" + room + "', zone='" + zone + "', hasPower=" + hasPower +
                ", nearWindow=" + nearWindow + "}";
    }
}
