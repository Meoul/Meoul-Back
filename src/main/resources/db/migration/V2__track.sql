CREATE TABLE track (
                       id          bigint       GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
                       title       varchar(300) NOT NULL,
                       artist      varchar(300) NOT NULL,
                       album       varchar(300),
                       artwork_url varchar(500),
                       duration_ms integer,
                       isrc        varchar(12) UNIQUE,
                       preview_url varchar(500),
                       created_at  timestamptz  NOT NULL
);

CREATE INDEX track_title_artist_idx ON track (lower(title), lower(artist));

CREATE TABLE provider_mapping (
                                  id                bigint       GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
                                  track_id          bigint       NOT NULL REFERENCES track (id),
                                  provider          varchar(20)  NOT NULL CHECK (provider IN ('APPLE_MUSIC')),
                                  provider_track_id varchar(100) NOT NULL,
                                  preview_url       varchar(500),
                                  deep_link         varchar(500),
                                  UNIQUE (provider, provider_track_id)
);
