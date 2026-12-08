CREATE TABLE IF NOT EXISTS media_countries
(
    media_id     VARCHAR(36) NOT NULL REFERENCES media (id) ON DELETE CASCADE,
    country_code VARCHAR(8)  NOT NULL,
    CONSTRAINT pk_media_countries PRIMARY KEY (media_id, country_code)
);
