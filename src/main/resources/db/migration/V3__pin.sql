CREATE EXTENSION IF NOT EXISTS postgis;

CREATE TABLE pin (
    id                  bigint                 GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    author_id           bigint                 REFERENCES app_user (id),
    track_id            bigint                 NOT NULL REFERENCES track (id),
    location            geography(Point, 4326),
    region              geography(Point, 4326),
    geohash             char(6),
    spot_name           varchar(40)            NOT NULL,
    spot_custom         boolean                NOT NULL DEFAULT false,
    skin_key            varchar(30)            NOT NULL DEFAULT 'basic',
    particle_key        varchar(30)            NOT NULL DEFAULT 'firefly',
    state               varchar(10)            NOT NULL CHECK (state IN ('ACTIVE', 'TAKEN', 'RETURNED', 'WITHDRAWN')),
    protected_until     timestamptz            NOT NULL,
    protection_notified boolean                NOT NULL DEFAULT false,
    expires_at          timestamptz            NOT NULL,
    seeded              boolean                NOT NULL DEFAULT false,
    first_in_area       boolean                NOT NULL DEFAULT false,
    first_found_at      timestamptz,
    taken_by            bigint                 REFERENCES app_user (id),
    ended_at            timestamptz,
    created_at          timestamptz            NOT NULL,
    held_by             bigint                 REFERENCES app_user (id),
    held_until          timestamptz,
    version             bigint                 NOT NULL DEFAULT 0
);

CREATE INDEX pin_geohash_active_idx ON pin (geohash) WHERE state = 'ACTIVE';
CREATE INDEX pin_location_active_idx ON pin USING GIST (location) WHERE state = 'ACTIVE';
CREATE INDEX pin_author_id_created_at_idx ON pin (author_id, created_at DESC);
CREATE INDEX pin_expires_at_active_idx ON pin (expires_at) WHERE state = 'ACTIVE';
CREATE INDEX pin_held_by_idx ON pin (held_by) WHERE held_by IS NOT NULL;

CREATE TABLE note (
    id         bigint      GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    pin_id     bigint      NOT NULL UNIQUE REFERENCES pin (id),
    author_id  bigint      REFERENCES app_user (id),
    body       text,
    long_note  boolean     NOT NULL DEFAULT false,
    font_key   varchar(30) NOT NULL DEFAULT 'handwriting',
    hidden     boolean     NOT NULL DEFAULT false,
    warned     boolean     NOT NULL DEFAULT false,
    written_at timestamptz NOT NULL
);

CREATE TABLE pocket_item (
    id             bigint      GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    user_id        bigint      NOT NULL REFERENCES app_user (id),
    track_id       bigint      NOT NULL REFERENCES track (id),
    spot_name      varchar(40),
    source         varchar(10) NOT NULL CHECK (source IN ('EXCHANGE', 'RETURNED', 'SEARCH')),
    waiting_reason varchar(20) CHECK (waiting_reason IN ('RETURNED', 'MEMBERSHIP_ENDED')),
    acquired_at    timestamptz NOT NULL,
    skin_key       text,
    particle_key   text,
    UNIQUE (user_id, track_id)
);

CREATE INDEX pocket_item_user_id_acquired_at_idx ON pocket_item (user_id, acquired_at DESC);

CREATE TABLE daily_action_counter (
    user_id        bigint   NOT NULL REFERENCES app_user (id),
    action_date    date     NOT NULL,
    place_count    smallint NOT NULL DEFAULT 0,
    exchange_count smallint NOT NULL DEFAULT 0,
    PRIMARY KEY (user_id, action_date)
);
