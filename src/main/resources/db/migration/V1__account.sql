CREATE TABLE app_user (
    id              bigint      GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    role            varchar(10) NOT NULL CHECK (role IN ('USER', 'ADMIN')),
    auth_provider   varchar(10) NOT NULL CHECK (auth_provider IN ('KAKAO', 'GOOGLE', 'APPLE')),
    nickname        varchar(12),
    music_app       varchar(20) CHECK (music_app IN ('SPOTIFY', 'YOUTUBE_MUSIC', 'APPLE_MUSIC')),
    pocket_capacity smallint    NOT NULL DEFAULT 3 CHECK (pocket_capacity BETWEEN 3 AND 20),
    warning_count   smallint    NOT NULL DEFAULT 0,
    write_ban_until timestamptz,
    pending_notice  varchar(20) CHECK (pending_notice IN ('WARNED', 'BANNED', 'FALSE_REPORTED')),
    birth_year      smallint,
    gender          varchar(10) CHECK (gender IN ('FEMALE', 'MALE')),
    time_zone       varchar(40) NOT NULL DEFAULT 'Asia/Seoul',
    created_at      timestamptz NOT NULL,
    withdrawn_at    timestamptz
);

CREATE TABLE social_account (
    id         bigint       GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    user_id    bigint       NOT NULL REFERENCES app_user (id),
    provider   varchar(10)  NOT NULL CHECK (provider IN ('KAKAO', 'GOOGLE', 'APPLE')),
    subject    varchar(255) NOT NULL,
    created_at timestamptz  NOT NULL,
    UNIQUE (provider, subject)
);

CREATE INDEX social_account_user_id_idx ON social_account (user_id);

CREATE TABLE suspended_identity (
    subject_hash varchar(64) PRIMARY KEY,
    banned_until timestamptz NOT NULL
);

CREATE TABLE refresh_token (
    id         bigint      GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    user_id    bigint      NOT NULL REFERENCES app_user (id),
    token_hash varchar(64) NOT NULL UNIQUE,
    expires_at timestamptz NOT NULL,
    revoked_at timestamptz,
    created_at timestamptz NOT NULL
);

CREATE INDEX refresh_token_user_id_idx ON refresh_token (user_id);

CREATE TABLE consent (
    id        bigint      GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    user_id   bigint      NOT NULL REFERENCES app_user (id),
    version   smallint    NOT NULL,
    agreed_at timestamptz NOT NULL,
    UNIQUE (user_id, version)
);

CREATE TABLE notification_setting (
    user_id        bigint  PRIMARY KEY REFERENCES app_user (id),
    disabled_kinds text[]  NOT NULL DEFAULT '{protectionEnded}',
    night_muted    boolean NOT NULL DEFAULT true,
    push_token     varchar(255),
    push_platform  varchar(10) CHECK (push_platform IN ('ios', 'android'))
);
