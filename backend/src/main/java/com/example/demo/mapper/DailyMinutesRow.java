package com.example.demo.mapper;

/**
 * 近 7 天每日学习时长分组结果。
 */
public class DailyMinutesRow {

    private String day;
    private Long minutes;

    public String getDay() {
        return day;
    }

    public void setDay(String day) {
        this.day = day;
    }

    public Long getMinutes() {
        return minutes;
    }

    public void setMinutes(Long minutes) {
        this.minutes = minutes;
    }
}
