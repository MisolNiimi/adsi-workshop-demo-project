package com.example.attendance.leave.entity;

public enum LeaveType {
    ANNUAL_PAID,
    CONDOLENCE,
    SICK,
    REFRESH;

    public String displayName() {
        return switch (this) {
            case ANNUAL_PAID -> "年次有給休暇";
            case CONDOLENCE -> "慶弔休暇";
            case SICK -> "病気休暇";
            case REFRESH -> "リフレッシュ休暇";
        };
    }
}
