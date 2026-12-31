CREATE TABLE notification (
                              id           bigint       GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
                              user_id      bigint       NOT NULL REFERENCES app_user (id),
                              kind         varchar(20)  NOT NULL CHECK (kind IN (
                                                                                 'taken', 'continued', 'listened', 'protectionEnded', 'milestone',
                                                                                 'replied',
                                                                                 'returned', 'gifted', 'weeklySummary', 'firstFound', 'reportReceived'
                                  )),
                              title        varchar(60)  NOT NULL,
                              body         varchar(120) NOT NULL,
                              badge        varchar(20),
                              track_id     bigint       REFERENCES track (id),
                              note_read_id bigint,
                              pin_id       bigint,
                              read_at      timestamptz,
                              created_at   timestamptz  NOT NULL
);
CREATE INDEX notification_user_id_created_at_idx ON notification (user_id,
                                                                  created_at DESC);
