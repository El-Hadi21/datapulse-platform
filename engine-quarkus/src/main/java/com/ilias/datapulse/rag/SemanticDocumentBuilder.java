package com.ilias.datapulse.rag;

import com.ilias.datapulse.domain.ColumnMetadata;
import com.ilias.datapulse.domain.DomainPack;
import com.ilias.datapulse.domain.SemanticMetric;
import com.ilias.datapulse.domain.TableMetadata;
import dev.langchain4j.data.document.Metadata;
import dev.langchain4j.data.segment.TextSegment;
import jakarta.enterprise.context.ApplicationScoped;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

@ApplicationScoped
public class SemanticDocumentBuilder {

    public List<TextSegment> buildSegments(DomainPack domainPack) {
        if (domainPack == null) {
            return List.of();
        }

        List<TextSegment> segments = new ArrayList<>();
        String domainId = domainPack.domainId();

        // 1. Un segment par table (description + colonnes + types)
        if (domainPack.tables() != null) {
            for (TableMetadata table : domainPack.tables()) {
                segments.add(buildTableSegment(domainId, table));
            }
        }

        // 2. Un segment par KPI métier (nom, libellé, description, formule SQL et filtre obligatoire)
        if (domainPack.metrics() != null) {
            for (SemanticMetric metric : domainPack.metrics()) {
                segments.add(buildMetricSegment(domainId, metric));
            }
        }

        return List.copyOf(segments);
    }

    private TextSegment buildTableSegment(String domainId, TableMetadata table) {
        StringBuilder content = new StringBuilder();
        content.append("Table: ").append(table.name()).append("\n");
        if (table.description() != null && !table.description().isBlank()) {
            content.append("Description: ").append(table.description()).append("\n");
        }
        if (table.columns() != null && !table.columns().isEmpty()) {
            content.append("Columns:\n");
            for (ColumnMetadata column : table.columns()) {
                content.append("- ")
                        .append(column.name())
                        .append(" (").append(column.dataType()).append(")");
                if (column.description() != null && !column.description().isBlank()) {
                    content.append(": ").append(column.description());
                }
                content.append("\n");
            }
        }

        Metadata metadata = Metadata.from(Map.of(
                "domain", domainId,
                "chunkType", "TABLE",
                "entityName", table.name()
        ));
        return TextSegment.from(content.toString().trim(), metadata);
    }

    private TextSegment buildMetricSegment(String domainId, SemanticMetric metric) {
        StringBuilder content = new StringBuilder();
        content.append("KPI: ").append(metric.name());
        if (metric.displayName() != null && !metric.displayName().isBlank()) {
            content.append(" (").append(metric.displayName()).append(")");
        }
        content.append("\n");
        if (metric.description() != null && !metric.description().isBlank()) {
            content.append("Description: ").append(metric.description()).append("\n");
        }
        content.append("SQL Formula: ").append(metric.sqlFormula()).append("\n");
        if (metric.requiredFilter() != null && !metric.requiredFilter().isBlank()) {
            content.append("Required WHERE Filter: ").append(metric.requiredFilter()).append("\n");
        }

        Metadata metadata = Metadata.from(Map.of(
                "domain", domainId,
                "chunkType", "KPI",
                "entityName", metric.name()
        ));
        return TextSegment.from(content.toString().trim(), metadata);
    }
}