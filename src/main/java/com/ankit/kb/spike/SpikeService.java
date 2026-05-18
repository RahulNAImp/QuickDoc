package com.ankit.kb.spike;

import java.io.IOException;
import java.util.List;
import java.util.UUID;

import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.document.Document;
import org.springframework.ai.reader.tika.TikaDocumentReader;
import org.springframework.ai.transformer.splitter.TokenTextSplitter;
import org.springframework.ai.vectorstore.SearchRequest;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

/**
 * The whole RAG pipe in one class, deliberately. The spike's job is to prove
 * the wires connect; the real architecture (parser → chunker → embedder →
 * store → retriever → reranker → orchestrator → citation parser) gets pulled
 * out into its own packages in Phase 1.
 *
 * Notes for the rewrite:
 *  - We rely on TokenTextSplitter defaults here. The real chunker will be
 *    recursive-character with overlap and paragraph/heading awareness, behind
 *    a Chunker interface.
 *  - Tika's metadata includes page numbers for PDFs as "page_number". We pass
 *    that straight through to the vector store and surface it in citations.
 *  - There is no idempotency, no auth, no error mapping, no async. On purpose.
 */
@Service
class SpikeService {

    private static final String SYSTEM_PROMPT = """
            You are an internal knowledge assistant. Answer the user's question using ONLY
            the context below. If the context does not contain the answer, reply exactly:
            "I don't know based on the provided documents." Do not invent facts.

            When you use information from a context chunk, cite it inline as [n], where n
            is the chunk's bracketed index. Cite every claim you make.

            Context:
            {context}
            """;

    private final VectorStore vectorStore;
    private final ChatClient chat;
    private final TokenTextSplitter splitter = new TokenTextSplitter();

    SpikeService(VectorStore vectorStore, ChatClient.Builder chatBuilder) {
        this.vectorStore = vectorStore;
        this.chat = chatBuilder.build();
    }

    SpikeDto.IngestResult ingest(MultipartFile file) {
        try {
            // Tika reader takes a Resource; wrap the upload so it sees a filename
            // (the reader uses it to disambiguate parsers).
            var resource = new ByteArrayResource(file.getBytes()) {
                @Override public String getFilename() {
                    return file.getOriginalFilename();
                }
            };

            List<Document> rawDocs = new TikaDocumentReader(resource).get();
            rawDocs.forEach(d -> d.getMetadata().put("source", file.getOriginalFilename()));

            List<Document> chunks = splitter.apply(rawDocs);
            chunks.forEach(c -> c.getMetadata().put("chunkId", UUID.randomUUID().toString()));

            vectorStore.add(chunks);
            return new SpikeDto.IngestResult(file.getOriginalFilename(), chunks.size());
        } catch (IOException e) {
            throw new IllegalStateException("Failed to read uploaded file", e);
        }
    }

    SpikeDto.Answer ask(String question) {
        List<Document> matches = vectorStore.similaritySearch(
                SearchRequest.builder()
                        .query(question)
                        .topK(5)
                        .build());

        String context = renderContext(matches);

        String answer = chat.prompt()
                .system(s -> s.text(SYSTEM_PROMPT).param("context", context))
                .user(question)
                .call()
                .content();

        List<SpikeDto.Citation> citations = matches.stream()
                .map(d -> new SpikeDto.Citation(
                        matches.indexOf(d) + 1,
                        truncate(d.getText(), 240),
                        d.getMetadata()))
                .toList();

        return new SpikeDto.Answer(answer, citations);
    }

    private String renderContext(List<Document> docs) {
        var sb = new StringBuilder();
        for (int i = 0; i < docs.size(); i++) {
            sb.append("[").append(i + 1).append("] ")
              .append(docs.get(i).getText())
              .append("\n\n");
        }
        return sb.toString();
    }

    private static String truncate(String s, int max) {
        if (s == null) return "";
        return s.length() <= max ? s : s.substring(0, max) + "…";
    }
}
