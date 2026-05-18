package com.ankit.kb.spike;

import java.util.List;
import java.util.Map;

/**
 * DTOs for the Phase 0 spike. Records only — these are throwaway shapes
 * that prove the end-to-end pipe works. Real DTOs land in the proper
 * api packages once we delete the spike.
 */
final class SpikeDto {

    private SpikeDto() {}

    record Question(String text) {}

    record IngestResult(String filename, int chunksCreated) {}

    record Citation(int index, String snippet, Map<String, Object> metadata) {}

    record Answer(String text, List<Citation> citations) {}
}
