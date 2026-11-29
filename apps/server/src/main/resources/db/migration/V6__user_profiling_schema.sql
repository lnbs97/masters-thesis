CREATE SCHEMA IF NOT EXISTS user_profiling;

CREATE TABLE user_profiling.swipe
(
    id        UUID PRIMARY KEY,
    user_id   VARCHAR(255) NOT NULL,
    poi_id    VARCHAR(255) NOT NULL,
    type      VARCHAR(255) NOT NULL CHECK (type IN ('LIKE', 'DISLIKE')),
    swiped_at TIMESTAMPTZ  NOT NULL
);

CREATE INDEX idx_swipe_user_id ON user_profiling.swipe (user_id);

CREATE TABLE user_profiling.slider_profile
(
    user_id         VARCHAR(255) PRIMARY KEY,
    category_vector VECTOR(8) NOT NULL
);
