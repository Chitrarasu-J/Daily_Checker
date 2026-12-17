package com.dailychecker.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import java.util.List;

public class TrackerRequest {
    @NotBlank
    private String name;

    private String description;

    @NotEmpty
    private List<@NotBlank String> columns;

    private String emptyMessage;
    private String fallbackKeywords;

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
