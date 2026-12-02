package com.example.demo.mapper;

/**
 * 指标聚合查询的单行结果（一条 SQL 算出所有标量指标）。
 * 字段与 {@link com.example.demo.service.MetricsService} 的口径一一对应。
 */
public class TaskMetricsRow {

    private Long todayStudy;
    private Long weekStudy;
    private Long lastWeekStudy;
    private Long deviationEstimated;
    private Long deviationActual;
    private Long dueCount;
    private Long dueDone;
    private Long plannedCount;
    private Long plannedDone;
    private Long plannedEstimated;
    private Long plannedActual;
    private Long active;
    private Long overdue;
    private Long postponed;

    public Long getTodayStudy() {
        return todayStudy;
    }

    public void setTodayStudy(Long todayStudy) {
        this.todayStudy = todayStudy;
    }

    public Long getWeekStudy() {
        return weekStudy;
    }

    public void setWeekStudy(Long weekStudy) {
        this.weekStudy = weekStudy;
    }

    public Long getLastWeekStudy() {
        return lastWeekStudy;
    }

    public void setLastWeekStudy(Long lastWeekStudy) {
        this.lastWeekStudy = lastWeekStudy;
    }

    public Long getDeviationEstimated() {
        return deviationEstimated;
    }

    public void setDeviationEstimated(Long deviationEstimated) {
        this.deviationEstimated = deviationEstimated;
    }

    public Long getDeviationActual() {
        return deviationActual;
    }

    public void setDeviationActual(Long deviationActual) {
        this.deviationActual = deviationActual;
    }

    public Long getDueCount() {
        return dueCount;
    }

    public void setDueCount(Long dueCount) {
        this.dueCount = dueCount;
    }

    public Long getDueDone() {
        return dueDone;
    }

    public void setDueDone(Long dueDone) {
        this.dueDone = dueDone;
    }

    public Long getPlannedCount() {
        return plannedCount;
    }

    public void setPlannedCount(Long plannedCount) {
        this.plannedCount = plannedCount;
    }

    public Long getPlannedDone() {
        return plannedDone;
    }

    public void setPlannedDone(Long plannedDone) {
        this.plannedDone = plannedDone;
    }

    public Long getPlannedEstimated() {
        return plannedEstimated;
    }

    public void setPlannedEstimated(Long plannedEstimated) {
        this.plannedEstimated = plannedEstimated;
    }

    public Long getPlannedActual() {
        return plannedActual;
    }

    public void setPlannedActual(Long plannedActual) {
        this.plannedActual = plannedActual;
    }

    public Long getActive() {
        return active;
    }

    public void setActive(Long active) {
        this.active = active;
    }

    public Long getOverdue() {
        return overdue;
    }

    public void setOverdue(Long overdue) {
        this.overdue = overdue;
    }

    public Long getPostponed() {
        return postponed;
    }

    public void setPostponed(Long postponed) {
        this.postponed = postponed;
    }
}
