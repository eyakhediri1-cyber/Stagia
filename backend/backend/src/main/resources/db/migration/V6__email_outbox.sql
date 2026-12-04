-- V6: Add email outbox table for transactional email sending
DO $$
BEGIN
    IF to_regclass('public.email_outbox') IS NULL THEN
        CREATE TABLE email_outbox (
            id BIGSERIAL PRIMARY KEY,
            to_email VARCHAR(255) NOT NULL,
            subject VARCHAR(500) NOT NULL,
            body_html TEXT NOT NULL,
            status VARCHAR(20) NOT NULL DEFAULT 'PENDING',
            created_at TIMESTAMP NOT NULL,
            sent_at TIMESTAMP,
            error_message TEXT,
            retry_count INTEGER NOT NULL DEFAULT 0
        );

        CREATE INDEX IF NOT EXISTS idx_email_outbox_status_created ON email_outbox(status, created_at);
    END IF;
END $$;