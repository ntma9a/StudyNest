package com.example.studynest.model;

/**
 * Model đại diện cho một buổi học trong Thời khóa biểu (bảng schedules).
 */
public class ScheduleItem {
    private long id;
    private String userId;
    private String subjectName;
    private int dayOfWeek; // Giá trị theo Calendar.DAY_OF_WEEK (1 = CN, 2 = T2, ..., 7 = T7)
    private String startTime; // HH:mm
    private String endTime;   // HH:mm
    private int periods;
    private String room;

    public ScheduleItem(long id, String userId, String subjectName, int dayOfWeek,
                        String startTime, String endTime, int periods, String room) {
        this.id = id;
        this.userId = userId;
        this.subjectName = subjectName;
        this.dayOfWeek = dayOfWeek;
        this.startTime = startTime;
        this.endTime = endTime;
        this.periods = periods;
        this.room = room;
    }

    public long getId() {
        return id;
    }

    public String getUserId() {
        return userId;
    }

    public String getSubjectName() {
        return subjectName;
    }

    public int getDayOfWeek() {
        return dayOfWeek;
    }

    public String getStartTime() {
        return startTime;
    }

    public String getEndTime() {
        return endTime;
    }

    public int getPeriods() {
        return periods;
    }

    public String getRoom() {
        return room;
    }
}
