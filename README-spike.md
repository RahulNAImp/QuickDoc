# kb-spike — Phase 0

Single-purpose spike: prove that **Spring AI + pgvector + OpenAI + Tika** can do one end-to-end retrieval-augmented answer with a citation. After this works, the `com.ankit.kb.spike` package gets deleted and we build the real thing.

## What's here

```
pom.xml
docker-compose.yml
sample.txt                                  ← throwaway test doc (Acme handbook)
src/main/java/com/ankit/kb/
  KbApplication.java
  spike/
    SpikeController.java                    POST /spike/ingest, POST /spike/ask
    SpikeService.java                       Tika → split → pgvector → ChatClient
    SpikeDto.java                           Question, Answer, Citation, IngestResult
src/main/resources/
  application.yml
```

## Quickstart (5 commands)

```bash
export OPENAI_API_KEY=sk-...
docker compose up -d
./mvnw spring-boot:run
curl -F "file=@sample.txt" http://localhost:8080/spike/ingest
curl -H "Content-Type: application/json" -d '{"text":"What is the on-call rotation policy?"}' http://localhost:8080/spike/ask
```

(If you don't have a Maven wrapper yet: `mvn -N io.takari:maven:wrapper` once, or just use your local `mvn`. The `/ingest` endpoint accepts PDF/DOCX/MD/TXT — `sample.txt` is just the easiest thing to commit to git. Drop in any PDF you have to verify multi-page citations work.)

## Expected output

The `/ingest` call returns:

```json
{ "filename": "sample.txt", "chunksCreated": 2 }
```

The `/ask` call returns something like:

```json
{
  "text": "Engineers serve one-week on-call shifts running Monday 10:00 to the following Monday 10:00, with handoffs at the Monday standup [1]. ...",
  "citations": [
    { "index": 1, "snippet": "Engineers on platform teams serve one-week on-call shifts...", "metadata": { "source": "sample.txt" } }
  ]
}
```

If you see an answer that quotes the doc and citations whose `metadata.source` points back to `sample.txt`, the spike succeeds. Try the same flow with a multi-page PDF to confirm `page_number` flows through Tika's metadata — that's the citation feature the real system needs.

## What this spike deliberately does NOT have

No auth, no async, no Flyway, no tests, no error mapping, no hybrid search, no rate limiting, no streaming, no idempotency. All of that is Phase 1+.

## Knobs worth playing with before throwing this away

- Swap `gpt-4o-mini` → `gpt-4o` in `application.yml` and notice the answer quality jump.
- Drop `temperature` to `0.0` and re-ask — answers get more deterministic and stick closer to the citations.
- Upload a multi-page PDF and check that `page_number` propagates through the metadata. If it doesn't, that's a Tika config tweak we need to bake into the real parser.
- Ask a question that **isn't** in the PDF. The system prompt instructs the model to say "I don't know based on the provided documents." Verify it does. If it confabulates instead, that's our first prompt-engineering iteration in Phase 1.

## Next

When the spike is green:
1. Delete `src/main/java/com/ankit/kb/spike/`.
2. Add Flyway and move schema ownership out of Spring AI's auto-init.
3. Start Phase 1 against the package tree from the build prompt.
