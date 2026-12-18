package com.example.studynest.model;

/**
 * Model đại diện cho một buổi học trong Thời khóa biểu (bảng schedules).
 */
public class ScheduleItem {
    private long id;
    private String remoteId;
    private String userId;
    private String subjectName;
    private int dayOfWeek; // Giá trị theo Calendar.DAY_OF_WEEK (1 = CN, 2 = T2, ..., 7 = T7)
    private String startTime; // HH:mm
    private String endTime;   // HH:mm
    private int periods;
    private String room;
    private String studyDate; // yyyy-MM-dd (rỗng nếu là lịch mẫu theo thứ)
    private String cardColor; // Mã màu hex thẻ hiển thị

    public ScheduleItem(long id, String userId, String subjectName, int dayOfWeek,
                        String startTime, String endTime, int periods, String room) {
        this(id, "", userId, subjectName, dayOfWeek, startTime, endTime, periods, room, "", "#BBDEFB");
    }

    public ScheduleItem(long id, String userId, String subjectName, int dayOfWeek,
                        String startTime, String endTime, int periods, String room,
                        String studyDate, String cardColor) {
        this(id, "", userId, subjectName, dayOfWeek, startTime, endTime, periods, room, studyDate, cardColor);
    }

    public ScheduleItem(long id, String remoteId, String userId, String subjectName, int dayOfWeek,
                        String startTime, String endTime, int periods, String room,
                        String studyDate, String cardColor) {
        this.id = id;
        this.remoteId = remoteId == null ? "" : remoteId;
        this.userId = userId;
        this.subjectName = subjectName;
        this.dayOfWeek = dayOfWeek;
        this.startTime = startTime;
        this.endTime = endTime;
        this.periods = periods;
        this.room = room;
        this.studyDate = studyDate;
        this.cardColor = cardColor;
    }

    public long getId() {
        return id;
    }

    public String getRemoteId() {
        return remoteId;
    }

    public void setRemoteId(String remoteId) {
        this.remoteId = remoteId == null ? "" : remoteId;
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

    public String getStudyDate() {
        return studyDate;
    }

    public String getCardColor() {
        return cardColor;
    }
}
