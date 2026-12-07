ALTER TABLE intervento RENAME COLUMN data TO data_programmazione;
ALTER TABLE intervento ADD COLUMN data_inizio timestamptz;
ALTER TABLE intervento ADD COLUMN data_fine timestamptz;
ALTER TABLE intervento ADD CONSTRAINT ck_intervento_times CHECK (data_fine IS NULL OR (data_inizio IS NOT NULL AND data_fine >= data_inizio));
