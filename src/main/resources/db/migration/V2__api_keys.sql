CREATE TABLE api_keys (
  id                 UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  tenant             TEXT NOT NULL,
  key_hash           TEXT NOT NULL UNIQUE,
  rate_limit_per_min INT NOT NULL DEFAULT 60,
  enabled            BOOLEAN NOT NULL DEFAULT true,
  created_at         TIMESTAMPTZ NOT NULL DEFAULT now()
);