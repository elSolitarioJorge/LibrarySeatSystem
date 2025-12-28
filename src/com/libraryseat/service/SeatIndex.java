package com.libraryseat.service;

import com.libraryseat.model.Seat;

import java.util.*;

public class SeatIndex {
    // tag -> seatId集合
    private final Map<Integer, Set<String>> buckets = new HashMap<>();

    // zone: QUIET=0 TALK=1
    // power: 0/1
    // window: 0/1
    // tag = zone*4 + power*2 + window
    public static int tagOf(String zone, boolean hasPower, boolean nearWindow) {
        int z = "TALK".equalsIgnoreCase(zone) ? 1 : 0;
        int p = hasPower ? 1 : 0;
        int w = nearWindow ? 1 : 0;
        return z * 4 + p * 2 + w;
    }

    public void rebuild(Collection<Seat> seats) {
        buckets.clear();
        for (Seat s : seats) {
            int tag = tagOf(s.zone, s.hasPower, s.nearWindow);
            buckets.computeIfAbsent(tag, k -> new HashSet<>()).add(s.id);
        }
    }

    public Set<String> getByTag(int tag) {
        return buckets.getOrDefault(tag, Collections.emptySet());
    }

    // 同一 zone 下所有 seatId（4 个桶合并）
    public Set<String> getByZone(String zone) {
        int z = "TALK".equalsIgnoreCase(zone) ? 1 : 0;
        Set<String> res = new HashSet<>();
        for (int power = 0; power <= 1; power++) {
            for (int win = 0; win <= 1; win++) {
                int tag = z * 4 + power * 2 + win;
                res.addAll(getByTag(tag));
            }
        }
        return res;
    }
}
