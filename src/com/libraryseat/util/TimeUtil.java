package com.libraryseat.util;

public class TimeUtil {
    public static String fmt(int min) {
        int h = Math.max(0, min) / 60;
        int m = Math.max(0, min) % 60;
        return String.format("%02d:%02d", h, m);
    }
}
