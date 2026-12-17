package com.dailychecker.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import java.time.Instant;

@Entity
@Table(name = "email_entries", uniqueConstraints = {
        @UniqueConstraint(name = "uk_email_entry_tracker_message", columnNames = {"tracker_table_id", "email_message_id"})
})
public class EmailEntry extends BaseAuditEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "tracker_table_id", nullable = false)
    private TrackerTable trackerTable;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @Column(name = "email_message_id", nullable = false)
    private String emailMessageId;

    @Column(name = "thread_id")
    private String threadId;

    @Column(name = "from_address", length = 1000)
    private String fromAddress;

    @Column(length = 1000)
    private String subject;

    @Column(length = 4000)
    private String snippet;

    @Column(name = "mail_link", length = 1000)
    private String mailLink;

    @Column(name = "received_at")
    private Instant receivedAt;

    @Column(name = "extracted_data_json", columnDefinition = "TEXT")
    private String extractedDataJson;

    public TrackerTable getTrackerTable() {
        return trackerTable;
    }

    public void setTrackerTable(TrackerTable trackerTable) {
        this.trackerTable = trackerTable;
    }

    public User getUser() {
        return user;
    }

    public void setUser(User user) {
        this.user = user;
    }

    public String getEmailMessageId() {
        return emailMessageId;
    }

    public void setEmailMessageId(String emailMessageId) {
        this.emailMessageId = emailMessageId;
    }

    public String getThreadId() {
        return threadId;
    }

    public void setThreadId(String threadId) {
        this.threadId = threadId;
    }

    public String getFromAddress() {
        return fromAddress;
    }

    public void setFromAddress(String fromAddress) {
        this.fromAddress = fromAddress;
    }

    public String getSubject() {
        return subject;
    }

    public void setSubject(String subject) {
        this.subject = subject;
    }

    public String getSnippet() {
        return snippet;
    }

    public void setSnippet(String snippet) {
        this.snippet = snippet;
    }

    public String getMailLink() {
        return mailLink;
    }

    public void setMailLink(String mailLink) {
        this.mailLink = mailLink;
    }

    public Instant getReceivedAt() {
        return receivedAt;
    }

    public void setReceivedAt(Instant receivedAt) {
        this.receivedAt = receivedAt;
    }

    public String getExtractedDataJson() {
        return extractedDataJson;
    }

    public void setExtractedDataJson(String extractedDataJson) {
        this.extractedDataJson = extractedDataJson;
    }
}
