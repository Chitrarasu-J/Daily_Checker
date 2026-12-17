package com.dailychecker.entity;

import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OrderColumn;
import jakarta.persistence.Table;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "tracker_tables")
public class TrackerTable extends BaseAuditEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @Column(nullable = false)
    private String name;

    @Column(length = 2000)
    private String description;

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "tracker_table_columns", joinColumns = @JoinColumn(name = "tracker_table_id"))
    @Column(name = "column_name", nullable = false)
    @OrderColumn(name = "column_order")
    private List<String> columns = new ArrayList<>();

    @Column(name = "empty_message", length = 500)
    private String emptyMessage;

    @Column(name = "fallback_keywords", length = 1000)
    private String fallbackKeywords;

    public User getUser() {
        return user;
    }

    public void setUser(User user) {
        this.user = user;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public List<String> getColumns() {
        return columns;
    }

    public void setColumns(List<String> columns) {
        this.columns = columns;
    }

    public String getEmptyMessage() {
        return emptyMessage;
    }

    public void setEmptyMessage(String emptyMessage) {
        this.emptyMessage = emptyMessage;
    }

    public String getFallbackKeywords() {
        return fallbackKeywords;
    }

    public void setFallbackKeywords(String fallbackKeywords) {
        this.fallbackKeywords = fallbackKeywords;
    }
}
