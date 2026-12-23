CREATE TABLE jobs (
  id              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  tenant          TEXT NOT NULL,
  queue           TEXT NOT NULL,
  payload         JSONB NOT NULL DEFAULT '{}',
  status          TEXT NOT NULL DEFAULT 'PENDING',
  priority        INT NOT NULL DEFAULT 0,
  run_at          TIMESTAMPTZ NOT NULL DEFAULT now(),
  attempts        INT NOT NULL DEFAULT 0,
  max_attempts    INT NOT NULL DEFAULT 5,
  locked_by       TEXT,
  locked_until    TIMESTAMPTZ,
  idempotency_key TEXT,
  last_error      TEXT,
  created_at      TIMESTAMPTZ NOT NULL DEFAULT now(),
  updated_at      TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE INDEX idx_jobs_claim ON jobs (queue, priority DESC, run_at) WHERE status = 'PENDING';
CREATE INDEX idx_jobs_lease ON jobs (locked_until) WHERE status = 'RUNNING';
CREATE UNIQUE INDEX uq_jobs_idem ON jobs (tenant, idempotency_key) WHERE idempotency_key IS NOT NULL;

CREATE TABLE cron_schedules (
  id          UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  tenant      TEXT NOT NULL,
  queue       TEXT NOT NULL,
  cron_expr   TEXT NOT NULL,
  payload     JSONB NOT NULL DEFAULT '{}',
  next_run_at TIMESTAMPTZ NOT NULL,
  enabled     BOOLEAN NOT NULL DEFAULT true
);
CREATE INDEX idx_cron_due ON cron_schedules (next_run_at) WHERE enabled;
