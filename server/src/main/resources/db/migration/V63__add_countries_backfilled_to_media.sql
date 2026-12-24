ALTER TABLE media
    ADD COLUMN countries_backfilled BOOLEAN NOT NULL DEFAULT FALSE;

UPDATE media
SET countries_backfilled = TRUE
WHERE id IN (SELECT DISTINCT media_id FROM media_countries);
