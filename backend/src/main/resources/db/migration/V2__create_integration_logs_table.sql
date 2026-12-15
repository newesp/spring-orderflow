CREATE TABLE IF NOT EXISTS public.integration_logs (
    id BIGSERIAL PRIMARY KEY,
    event_type VARCHAR(255) NOT NULL,
    reference_type VARCHAR(255) NOT NULL,
    reference_id VARCHAR(255) NOT NULL,
    target VARCHAR(255) NOT NULL DEFAULT 'system',
    status VARCHAR(50) NOT NULL DEFAULT 'success',
    payload JSONB,
    response JSONB,
    error_message TEXT,
    created_at TIMESTAMP WITH TIME ZONE DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_integration_logs_ref
    ON public.integration_logs (reference_type, reference_id);

CREATE INDEX IF NOT EXISTS idx_integration_logs_event_type
    ON public.integration_logs (event_type);
