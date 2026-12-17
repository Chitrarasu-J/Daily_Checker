package com.dailychecker.entity;

import com.dailychecker.security.EncryptedStringConverter;
import jakarta.persistence.Column;
import jakarta.persistence.Convert;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;

@Entity
@Table(name = "users")
public class User extends BaseAuditEntity {

    @Column(name = "google_sub", nullable = false, unique = true)
    private String googleSub;

    @Column(nullable = false, unique = true)
    private String email;

    @Column(nullable = false)
    private String name;

    @Column(name = "picture_url", length = 1024)
    private String pictureUrl;

    @Convert(converter = EncryptedStringConverter.class)
    @Column(name = "google_refresh_token", length = 4096)
    private String googleRefreshToken;

    @Convert(converter = EncryptedStringConverter.class)
    @Column(name = "gemini_api_key", length = 4096)
    private String geminiApiKey;

    @Column(name = "sync_time", nullable = false)
    private String syncTime = "07:00";

    @Column(name = "clear_time", nullable = false)
    private String clearTime = "00:00";

    @Column(nullable = false)
    private String timezone = "Asia/Kolkata";

    @Column(name = "last_sync_date")
    private String lastSyncDate;

    @Column(name = "last_clear_date")
    private String lastClearDate;

    public String getGoogleSub() {
        return googleSub;
    }

    public void setGoogleSub(String googleSub) {
        this.googleSub = googleSub;
    }

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = email;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getPictureUrl() {
        return pictureUrl;
    }

    public void setPictureUrl(String pictureUrl) {
        this.pictureUrl = pictureUrl;
    }

    public String getGoogleRefreshToken() {
        return googleRefreshToken;
    }

    public void setGoogleRefreshToken(String googleRefreshToken) {
        this.googleRefreshToken = googleRefreshToken;
    }

    public String getGeminiApiKey() {
        return geminiApiKey;
    }

    public void setGeminiApiKey(String geminiApiKey) {
        this.geminiApiKey = geminiApiKey;
    }

    public String getSyncTime() {
        return syncTime;
    }

    public void setSyncTime(String syncTime) {
        this.syncTime = syncTime;
    }

    public String getClearTime() {
        return clearTime;
    }

    public void setClearTime(String clearTime) {
        this.clearTime = clearTime;
    }

    public String getTimezone() {
        return timezone;
    }

    public void setTimezone(String timezone) {
        this.timezone = timezone;
    }

    public String getLastSyncDate() {
        return lastSyncDate;
    }

    public void setLastSyncDate(String lastSyncDate) {
        this.lastSyncDate = lastSyncDate;
    }

    public String getLastClearDate() {
        return lastClearDate;
    }

    public void setLastClearDate(String lastClearDate) {
        this.lastClearDate = lastClearDate;
    }
}
