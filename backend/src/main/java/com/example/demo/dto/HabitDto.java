package com.example.demo.dto;

import java.math.BigDecimal;

/**
 * 习惯 + 今日状态 + 本周坚持情况。
 */
public record HabitDto(
        Long id,
        String name,
        String type,
        BigDecimal targetValue,
        String unit,
        String frequencyType,
        String frequencyConfig,
        String color,
        String icon,
        Boolean archived,
        String todayStatus,
        BigDecimal todayValue,
        int weekDone,
        int weekExpected,
        double weekAdherence
) {
}
