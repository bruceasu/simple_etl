
-- ===== progress state machine =====
CREATE TABLE IF NOT EXISTS job_progress (
  job_name varchar(255) NOT NULL,
  biz_date date NOT NULL,
  stage varchar(50) NOT NULL, -- NEW/STAGING/FACT/REPORT/DONE/FAILED
  shard_cursor int NOT NULL,
  updated_at timestamptz not null DEFAULT current_timestamp,
  last_error varchar(500),
  status varchar(50)  NOT NULL, -- INIT / RUNNING / DONE / FAILED
  locked_by varchar(100),
  locked_at timestamptz,

  PRIMARY KEY (job_name, biz_date)
);

CREATE INDEX IF NOT EXISTS idx_job_progress_stage ON job_progress(job_name, biz_date, stage);
CREATE INDEX IF NOT EXISTS idx_job_progress_lookup ON job_progress(job_name, biz_date, status);

-- ===== ETL run log =====
CREATE TABLE IF NOT EXISTS etl_run_log (
  run_id       bigserial PRIMARY KEY,
  runner_id    text NOT NULL,
  job_name   text NOT NULL,
  biz_date     date NOT NULL,
  stage        text NOT NULL,      -- STAGING_SHARD / FACT / REPORT / DAG
  shard        int,                -- shard index if applicable
  started_at   timestamp NOT NULL,
  finished_at  timestamp NOT NULL,
  duration_ms  bigint NOT NULL,
  rows_affected bigint,
  status       text NOT NULL,      -- OK/FAILED/SKIPPED
  error_msg    text
);

CREATE INDEX IF NOT EXISTS idx_etl_run_log_lookup
  ON etl_run_log(table_name, biz_date, stage, shard);