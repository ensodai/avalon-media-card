CREATE TABLE media_v2
(
    id             VARCHAR(36) PRIMARY KEY,
    catalog_id     VARCHAR(50)                         NOT NULL,
    external_id    VARCHAR(100)                        NOT NULL,
    media_type     VARCHAR(20)                         NOT NULL,
    imdb_id        VARCHAR(30)                         DEFAULT NULL,
    release_year   INTEGER,
    tmdb_rating    DOUBLE PRECISION,
    status         VARCHAR(50),
    anime_sub_type VARCHAR(30)                         NOT NULL DEFAULT 'NOT_ANIME',
    created_at     TIMESTAMP DEFAULT CURRENT_TIMESTAMP NOT NULL,
    updated_at     TIMESTAMP DEFAULT CURRENT_TIMESTAMP NOT NULL
);

INSERT INTO media_v2 (
    id, catalog_id, external_id, media_type, imdb_id, release_year,
    tmdb_rating, status, anime_sub_type, created_at, updated_at
)
SELECT
    id, catalog_id, external_id, media_type, imdb_id, release_year,
    tmdb_rating, status, anime_sub_type, created_at, updated_at
FROM media;

DROP TABLE media;
ALTER TABLE media_v2 RENAME TO media;

CREATE UNIQUE INDEX IF NOT EXISTS media_catalog_id_external_id_media_type ON media (catalog_id, external_id, media_type);
CREATE INDEX IF NOT EXISTS idx_media_imdb_id ON media (imdb_id);
