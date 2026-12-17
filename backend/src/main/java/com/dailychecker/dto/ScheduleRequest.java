package com.dailychecker.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

public class ScheduleRequest {
    @NotBlank
    @Pattern(regexp = "^([01]\\d|2[0-3]):[0-5]\\d$", message = "syncTime must be HH:mm")
    private String syncTime;

    @NotBlank
    @Pattern(regexp = "^([01]\\d|2[0-3]):[0-5]\\d$", message = "clearTime must be HH:mm")
    private String clearTime;

    @NotBlank
    private String timezone;

    public String getSyncTime() { return syncTime; }
    public void setSyncTime(String syncTime) { this.syncTime = syncTime; }
    public String getClearTime() { return clearTime; }
    public void setClearTime(String clearTime) { this.clearTime = clearTime; }
    public String getTimezone() { return timezone; }
    public void setTimezone(String timezone) { this.timezone = timezone; }
}
