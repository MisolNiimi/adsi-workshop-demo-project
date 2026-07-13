package com.example.attendance.leave.entity;

public enum LeaveUnit {
    FULL_DAY,
    AM_HALF,
    PM_HALF;

    public double toDays() {
        return this == FULL_DAY ? 1.0 : 0.5;
    }
}
