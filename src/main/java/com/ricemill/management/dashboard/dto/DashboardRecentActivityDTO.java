package com.ricemill.management.dashboard.dto;

import java.time.LocalDateTime;

/** Recent activity entry for the dashboard. */
public class DashboardRecentActivityDTO {

    /** Activity identifier. */
    private String activityId;

    /** Activity description. */
    private String description;

    /** Activity type (farmer, procurement, milling, inventory, customer, sales, accounting). */
    private String activityType;

    /** Activity date. */
    private LocalDateTime activityDate;

    /** Related entity reference (code or number). */
    private String referenceCode;

    public DashboardRecentActivityDTO() {
    }

    public String getActivityId() {
        return activityId;
    }

    public void setActivityId(String activityId) {
        this.activityId = activityId;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public String getActivityType() {
        return activityType;
    }

    public void setActivityType(String activityType) {
        this.activityType = activityType;
    }

    public LocalDateTime getActivityDate() {
        return activityDate;
    }

    public void setActivityDate(LocalDateTime activityDate) {
        this.activityDate = activityDate;
    }

    public String getReferenceCode() {
        return referenceCode;
    }

    public void setReferenceCode(String referenceCode) {
        this.referenceCode = referenceCode;
    }
}