-- =====================================================================
-- Hibernate Soft Delete Support Migration
-- Run this against existing PostgreSQL databases after enabling
-- Hibernate-managed soft delete.
-- =====================================================================

ALTER TABLE IF EXISTS "user"
    ADD COLUMN IF NOT EXISTS is_delete SMALLINT NOT NULL DEFAULT 0;

ALTER TABLE IF EXISTS tenant
    ADD COLUMN IF NOT EXISTS is_delete SMALLINT NOT NULL DEFAULT 0;

ALTER TABLE IF EXISTS tenant_user
    ADD COLUMN IF NOT EXISTS is_delete SMALLINT NOT NULL DEFAULT 0;

ALTER TABLE IF EXISTS chat_session
    ADD COLUMN IF NOT EXISTS is_deleted SMALLINT NOT NULL DEFAULT 0;

ALTER TABLE IF EXISTS study_friend_document
    ADD COLUMN IF NOT EXISTS is_delete SMALLINT NOT NULL DEFAULT 0;

DO $$
BEGIN
    IF to_regclass('study_friend_document') IS NOT NULL THEN
        EXECUTE 'CREATE INDEX IF NOT EXISTS idx_study_friend_document_active
                 ON study_friend_document(id)
                 WHERE is_delete = 0';
    END IF;
END $$;

ALTER TABLE IF EXISTS ai_model_config
    ADD COLUMN IF NOT EXISTS is_delete SMALLINT NOT NULL DEFAULT 0;

ALTER TABLE IF EXISTS ai_model_config
    DROP CONSTRAINT IF EXISTS ai_model_config_model_id_key;

DO $$
BEGIN
    IF to_regclass('ai_model_config') IS NOT NULL THEN
        EXECUTE 'CREATE UNIQUE INDEX IF NOT EXISTS uq_ai_model_config_model_id_active
                 ON ai_model_config(model_id)
                 WHERE is_delete = 0';
    END IF;
END $$;

ALTER TABLE IF EXISTS quiz_session
    ADD COLUMN IF NOT EXISTS is_delete SMALLINT NOT NULL DEFAULT 0;

ALTER TABLE IF EXISTS quiz_question
    ADD COLUMN IF NOT EXISTS is_delete SMALLINT NOT NULL DEFAULT 0;

ALTER TABLE IF EXISTS question_response
    ADD COLUMN IF NOT EXISTS is_delete SMALLINT NOT NULL DEFAULT 0;

ALTER TABLE IF EXISTS user_knowledge_state
    ADD COLUMN IF NOT EXISTS is_delete SMALLINT NOT NULL DEFAULT 0;

ALTER TABLE IF EXISTS unmastered_knowledge
    ADD COLUMN IF NOT EXISTS is_delete SMALLINT NOT NULL DEFAULT 0;

ALTER TABLE IF EXISTS agent_execution_log
    ADD COLUMN IF NOT EXISTS is_delete SMALLINT NOT NULL DEFAULT 0;
