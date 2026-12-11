CREATE TABLE user_ai_settings
(
    id             VARCHAR(36)                         NOT NULL PRIMARY KEY,
    created_at     TIMESTAMP DEFAULT CURRENT_TIMESTAMP NOT NULL,
    updated_at     TIMESTAMP DEFAULT CURRENT_TIMESTAMP NOT NULL,
    user_id        VARCHAR(36)                         NOT NULL UNIQUE REFERENCES users (id) ON DELETE CASCADE,
    provider       VARCHAR(32)                         NOT NULL,
    api_key        VARCHAR(512)                        NULL,
    fast_model     VARCHAR(128)                        NULL,
    balanced_model VARCHAR(128)                        NULL,
    deep_model     VARCHAR(128)                        NULL,
    critic_model   VARCHAR(128)                        NULL
);

CREATE TABLE ai_recommendation_sessions
(
    id                  VARCHAR(36)                         NOT NULL PRIMARY KEY,
    created_at          TIMESTAMP DEFAULT CURRENT_TIMESTAMP NOT NULL,
    updated_at          TIMESTAMP DEFAULT CURRENT_TIMESTAMP NOT NULL,
    user_id             VARCHAR(36)                         NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    title               VARCHAR(255)                        NOT NULL,
    target_media_type   VARCHAR(20)                         NOT NULL,
    user_note           TEXT                                NULL,
    input_items_json    TEXT                                NOT NULL,
    red_thread_summary  TEXT                                NULL,
    latent_profile_json TEXT                                NULL,
    results_json        TEXT                                NULL,
    status              VARCHAR(24)                         NOT NULL,
    error_message       TEXT                                NULL,
    is_collapsed        BOOLEAN   DEFAULT 0                 NOT NULL
);

CREATE INDEX IF NOT EXISTS ai_rec_sessions_user_created ON ai_recommendation_sessions (user_id, created_at);
