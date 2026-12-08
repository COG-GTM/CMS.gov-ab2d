-- Serves GetCoveragePeriodsByContract (run once per coverage page) as a loose index scan
CREATE INDEX IF NOT EXISTS coverage_v3_contract_period_idx ON v3.coverage_v3 (contract, year, month);
CREATE INDEX IF NOT EXISTS coverage_v3_hist_contract_period_idx ON v3.coverage_v3_historical (contract, year, month);
