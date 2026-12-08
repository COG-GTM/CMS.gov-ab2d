-- Serves GetCoveragePeriodsByContract (run once per coverage page) as a loose index scan.
-- One index per changeset so each build locks only its own table.
CREATE INDEX IF NOT EXISTS coverage_v3_hist_contract_period_idx ON v3.coverage_v3_historical (contract, year, month);
