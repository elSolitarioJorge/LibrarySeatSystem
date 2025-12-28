package com.libraryseat.model;

import com.libraryseat.util.TimeUtil;

public class WaitRequest {
    public String id;          // W0001
    public String userId;
    public String zone;        // QUIET/TALK
    public boolean needPower;  // true=必须插座
    public boolean needWindow; // true=必须靠窗
    public int startMin;
    public int endMin;

    public long requestTime;     // 入队时间戳
    public boolean active = true; // 惰性删除

    public WaitRequest(String id, String userId, String zone, boolean needPower, boolean needWindow,
                       int startMin, int endMin, long requestTime) {
        this.id = id;
        this.userId = userId;
        this.zone = zone;
        this.needPower = needPower;
        this.needWindow = needWindow;
        this.startMin = startMin;
        this.endMin = endMin;
        this.requestTime = requestTime;
    }

    @Override
    public String toString() {
        return "WaitRequest{id='" + id + "', userId='" + userId + "', zone='" + zone +
                "', needPower=" + needPower + ", needWindow=" + needWindow +
                ", start=" + TimeUtil.fmt(startMin) + ", end=" + TimeUtil.fmt(endMin) +
                ", active=" + active + "}";
    }
}
