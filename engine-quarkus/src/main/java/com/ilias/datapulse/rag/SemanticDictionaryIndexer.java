package com.ilias.datapulse.rag;

import com.ilias.datapulse.domain.DomainPack;
import com.ilias.datapulse.domain.DomainPackLoader;
import dev.langchain4j.data.embedding.Embedding;
import dev.langchain4j.data.segment.TextSegment;
import dev.langchain4j.model.embedding.EmbeddingModel;
import dev.langchain4j.store.embedding.EmbeddingStore;
import io.quarkus.runtime.StartupEvent;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.event.Observes;
import jakarta.inject.Inject;
import org.eclipse.microprofile.config.inject.ConfigProperty;
import org.jboss.logging.Logger;

import java.util.List;

import static dev.langchain4j.store.embedding.filter.MetadataFilterBuilder.metadataKey;

@ApplicationScoped
public class SemanticDictionaryIndexer {

    private static final Logger LOG = Logger.getLogger(SemanticDictionaryIndexer.class);

    private final DomainPackLoader domainPackLoader;
    private final SemanticDocumentBuilder documentBuilder;
    private final EmbeddingModel embeddingModel;
    private final EmbeddingStore<TextSegment> embeddingStore;
    private final boolean autoIndexOnStartup;

    @Inject
    public SemanticDictionaryIndexer(
            DomainPackLoader domainPackLoader,
            SemanticDocumentBuilder documentBuilder,
            EmbeddingModel embeddingModel,
            EmbeddingStore<TextSegment> embeddingStore,
            @ConfigProperty(name = "datapulse.rag.auto-index-on-startup", defaultValue = "true")
            boolean autoIndexOnStartup) {
        this.domainPackLoader = domainPackLoader;
        this.documentBuilder = documentBuilder;
        this.embeddingModel = embeddingModel;
        this.embeddingStore = embeddingStore;
        this.autoIndexOnStartup = autoIndexOnStartup;
    }

    void onStart(@Observes StartupEvent event) {
        if (!autoIndexOnStartup) {
            LOG.info("[DATAPULSE] Semantic dictionary auto-indexing is disabled for this profile.");
            return;
        }
        indexActiveDomainPack();
    }

    public int indexActiveDomainPack() {
        DomainPack domainPack = domainPackLoader.getActiveDomainPack();
        if (domainPack == null) {
            LOG.warn("[DATAPULSE] Active Domain Pack is null. Skipping semantic indexing.");
            return 0;
        }

        String domainId = domainPack.domainId();
        List<TextSegment> segments = documentBuilder.buildSegments(domainPack);

        if (segments.isEmpty()) {
            LOG.warnf("[DATAPULSE] No semantic segments generated for domain '%s'. Skipping indexing.", domainId);
            return 0;
        }

        long startMs = System.currentTimeMillis();
        LOG.infof("[DATAPULSE] Starting semantic indexing for domain '%s' (%d segments)...", domainId, segments.size());

        // Idempotence : purge les anciens vecteurs de ce domaine avant réinsertion
        embeddingStore.removeAll(metadataKey("domain").isEqualTo(domainId));

        List<Embedding> embeddings = embeddingModel.embedAll(segments).content();
        embeddingStore.addAll(embeddings, segments);

        long elapsedMs = System.currentTimeMillis() - startMs;
        LOG.infof("[DATAPULSE] Successfully indexed %d semantic segments for domain '%s' in %d ms.",
                segments.size(), domainId, elapsedMs);
        return segments.size();
    }
}