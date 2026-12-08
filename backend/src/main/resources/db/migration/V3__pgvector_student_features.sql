-- Student similarity (readiness KNN) runs in Postgres via pgvector.
-- The column mirrors InsightsService.features(): 5 skills + practice volume + medium share + contest rating.
-- No ANN index: readiness filters to the few students who applied to one company, so an exact scan is
-- both correct and fast. ponytail: add an HNSW index (vector_cosine_ops) if a "students like you"
-- search over the whole campus ever needs it.
CREATE EXTENSION IF NOT EXISTS vector;
ALTER TABLE students ADD COLUMN IF NOT EXISTS feature_vec vector(8);
