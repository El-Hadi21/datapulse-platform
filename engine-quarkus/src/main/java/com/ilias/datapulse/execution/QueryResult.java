package com.ilias.datapulse.execution;

import java.util.List;
import java.util.Map;

public record QueryResult(
        String executedSql,
        List<String> columns,
        List<Map<String,Object>> rows,
        int rowCount,
        long executionTimeMs
) {
    public QueryResult {
        columns = columns == null ? List.of() : List.copyOf(columns);
        rows = rows == null ? List.of() : List.copyOf(rows);
    }
}