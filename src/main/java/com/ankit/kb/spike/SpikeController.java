package com.ankit.kb.spike;

import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

/**
 * Two endpoints. That's the entire surface of Phase 0:
 *   POST /spike/ingest  multipart/form-data, field "file"   → adds chunks to pgvector
 *   POST /spike/ask     application/json, {"text": "..."}   → returns answer + citations
 *
 * Once we have an answer with a real citation pointing back to the source file,
 * the spike is done. Everything we build next replaces this controller.
 */
@RestController
@RequestMapping("/spike")
class SpikeController {

    private final SpikeService spike;

    SpikeController(SpikeService spike) {
        this.spike = spike;
    }

    @PostMapping(value = "/ingest", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    SpikeDto.IngestResult ingest(@RequestParam("file") MultipartFile file) {
        return spike.ingest(file);
    }

    @PostMapping(value = "/ask", consumes = MediaType.APPLICATION_JSON_VALUE)
    SpikeDto.Answer ask(@RequestBody SpikeDto.Question question) {
        return spike.ask(question.text());
    }
}
