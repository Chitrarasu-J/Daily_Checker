package com.dailychecker.dto;

import com.dailychecker.entity.TrackerTable;
import java.util.List;

public record TrackerDto(
        Long id,
        String name,
        String description,
        List<String> columns,
        String emptyMessage,
        String fallbackKeywords
) {
    public static TrackerDto from(TrackerTable table) {
        return new TrackerDto(
                table.getId(),
                table.getName(),
                table.getDescription(),
                table.getColumns(),
                table.getEmptyMessage(),
                table.getFallbackKeywords()
        );
    }
}
