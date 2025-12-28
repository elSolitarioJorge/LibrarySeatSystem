package com.libraryseat.store;

import com.libraryseat.model.Event;
import com.libraryseat.model.Reservation;
import com.libraryseat.model.Seat;
import com.libraryseat.model.User;
import com.libraryseat.model.WaitRequest;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.Collection;
import java.util.List;
import java.util.Map;

public class CsvStore {
    public static final String USERS_FILE = "data/users.csv";
    public static final String SEATS_FILE = "data/seats.csv";
    public static final String RESERVATIONS_FILE = "data/reservations.csv";
    public static final String WAITLIST_FILE = "data/waitlist.csv";
    public static final String EVENTS_FILE = "data/events.csv";

    // ===== Users =====
    public static void saveUsers(Collection<User> users) {
        writeLines(USERS_FILE, users.stream().map(CsvStore::userToLine).toList());
    }

    public static void loadUsers(Map<String, User> usersMap) {
        usersMap.clear();
        for (String line : readLines(USERS_FILE)) {
            if (line.isBlank()) continue;
            String[] p = line.split(",", -1);
            if (p.length < 2) continue;
            User u = new User(p[0], p[1]);
            if (p.length >= 3) u.credit = parseIntSafe(p[2], 100);
            if (p.length >= 4) u.violations = parseIntSafe(p[3], 0);
            usersMap.put(u.id, u);
        }
    }

    private static String userToLine(User u) {
        return safe(u.id) + "," + safe(u.name) + "," + u.credit + "," + u.violations;
    }

    // ===== Seats =====
    public static void saveSeats(Collection<Seat> seats) {
        writeLines(SEATS_FILE, seats.stream().map(CsvStore::seatToLine).toList());
    }

    public static void loadSeats(Map<String, Seat> seatsMap) {
        seatsMap.clear();
        for (String line : readLines(SEATS_FILE)) {
            if (line.isBlank()) continue;
            String[] p = line.split(",", -1);
            if (p.length < 5) continue;
            Seat s = new Seat(p[0], p[1], p[2], Boolean.parseBoolean(p[3]), Boolean.parseBoolean(p[4]));
            seatsMap.put(s.id, s);
        }
    }

    private static String seatToLine(Seat s) {
        return safe(s.id) + "," + safe(s.room) + "," + safe(s.zone) + "," + s.hasPower + "," + s.nearWindow;
    }

    // ===== Reservations =====
    public static void saveReservations(Collection<Reservation> rs) {
        writeLines(RESERVATIONS_FILE, rs.stream().map(CsvStore::resToLine).toList());
    }

    public static void loadReservations(Map<String, Reservation> resMap) {
        resMap.clear();
        for (String line : readLines(RESERVATIONS_FILE)) {
            if (line.isBlank()) continue;
            String[] p = line.split(",", -1);
            if (p.length < 6) continue;
            Reservation r = new Reservation(
                    p[0], p[1], p[2],
                    Integer.parseInt(p[3]),
                    Integer.parseInt(p[4]),
                    p[5]
            );
            resMap.put(r.id, r);
        }
    }

    private static String resToLine(Reservation r) {
        return safe(r.id) + "," + safe(r.userId) + "," + safe(r.seatId) + "," +
                r.startMin + "," + r.endMin + "," + safe(r.state);
    }

    // ===== WaitList =====
    public static void saveWaitList(Collection<WaitRequest> ws) {
        writeLines(WAITLIST_FILE, ws.stream().map(CsvStore::waitToLine).toList());
    }

    public static void loadWaitList(Map<String, WaitRequest> waitMap) {
        waitMap.clear();
        for (String line : readLines(WAITLIST_FILE)) {
            if (line.isBlank()) continue;
            // id,userId,zone,needPower,needWindow,start,end,requestTime,active
            String[] p = line.split(",", -1);
            if (p.length < 9) continue;
            WaitRequest w = new WaitRequest(
                    p[0], p[1], p[2],
                    Boolean.parseBoolean(p[3]),
                    Boolean.parseBoolean(p[4]),
                    Integer.parseInt(p[5]),
                    Integer.parseInt(p[6]),
                    Long.parseLong(p[7])
            );
            w.active = Boolean.parseBoolean(p[8]);
            waitMap.put(w.id, w);
        }
    }

    private static String waitToLine(WaitRequest w) {
        return safe(w.id) + "," + safe(w.userId) + "," + safe(w.zone) + "," +
                w.needPower + "," + w.needWindow + "," + w.startMin + "," + w.endMin + "," +
                w.requestTime + "," + w.active;
    }

    // ===== Events =====
    public static void saveEvents(Collection<Event> es) {
        writeLines(EVENTS_FILE, es.stream().map(CsvStore::eventToLine).toList());
    }

    public static void loadEvents(Map<String, Event> eventMap) {
        eventMap.clear();
        for (String line : readLines(EVENTS_FILE)) {
            if (line.isBlank()) continue;
            // id,timeMin,type,reservationId,active
            String[] p = line.split(",", -1);
            if (p.length < 5) continue;
            Event e = new Event(p[0], Integer.parseInt(p[1]), p[2], p[3]);
            e.active = Boolean.parseBoolean(p[4]);
            eventMap.put(e.id, e);
        }
    }

    private static String eventToLine(Event e) {
        return safe(e.id) + "," + e.timeMin + "," + safe(e.type) + "," + safe(e.reservationId) + "," + e.active;
    }

    // ===== File helpers =====
    private static List<String> readLines(String path) {
        File f = new File(path);
        if (!f.exists()) return List.of();
        try (BufferedReader br = new BufferedReader(new InputStreamReader(new FileInputStream(f), StandardCharsets.UTF_8))) {
            java.util.List<String> lines = new java.util.ArrayList<>();
            String line;
            while ((line = br.readLine()) != null) lines.add(line.trim());
            return lines;
        } catch (IOException e) {
            System.out.println("[读文件失败] " + path + " : " + e.getMessage());
            return List.of();
        }
    }

    private static void writeLines(String path, List<String> lines) {
        File f = new File(path);
        File parent = f.getParentFile();
        if (parent != null && !parent.exists()) parent.mkdirs();

        try (BufferedWriter bw = new BufferedWriter(new OutputStreamWriter(new FileOutputStream(f), StandardCharsets.UTF_8))) {
            for (String line : lines) {
                bw.write(line);
                bw.newLine();
            }
        } catch (IOException e) {
            System.out.println("[写文件失败] " + path + " : " + e.getMessage());
        }
    }

    private static int parseIntSafe(String s, int def) {
        try { return Integer.parseInt(s.trim()); } catch (Exception e) { return def; }
    }

    private static String safe(String s) {
        if (s == null) return "";
        return s.replace(",", " ");
    }
}
