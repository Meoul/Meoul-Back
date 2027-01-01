CREATE TABLE journal_place (
                               id         bigint                 GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
                               user_id    bigint                 NOT NULL REFERENCES app_user (id),
                               kind       varchar(10)            NOT NULL CHECK (kind IN ('PLACED', 'FOUND')),
                               pin_id     bigint                 REFERENCES pin (id),
                               track_id   bigint                 NOT NULL REFERENCES track (id),
                               location   geography(Point, 4326) NOT NULL,
                               spot_name  varchar(40)            NOT NULL,
                               created_at timestamptz            NOT NULL
);

CREATE INDEX journal_place_user_id_kind_idx ON journal_place (user_id, kind);
