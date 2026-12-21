-- movie_db 스키마 (9주차 엔티티 기준: Member, Rating, Favorite)
-- 운영(RDS)에서는 ddl-auto: validate 로 시작하므로, 이 파일로 테이블을 먼저 만들어 둡니다.
-- 실행 예시 (EC2 안에서, 비밀번호는 프롬프트에 입력):
--   mysql -h {RDS_ENDPOINT} -P 3306 -u {DB_USER} -p movie_db < 01_schema.sql
-- 기존 데이터를 지우지 않도록 DROP 문은 넣지 않았어요. 이미 테이블이 있으면 에러로 멈춥니다.

CREATE TABLE member (
    member_id  BIGINT       NOT NULL AUTO_INCREMENT,
    email      VARCHAR(254) NOT NULL,
    password   VARCHAR(60)  NOT NULL, -- BCrypt 해시 길이(60자)
    nickname   VARCHAR(50)  NOT NULL,
    created_at DATETIME(6)  NOT NULL,
    updated_at DATETIME(6)  NOT NULL,
    PRIMARY KEY (member_id),
    CONSTRAINT uk_member_email    UNIQUE (email),
    CONSTRAINT uk_member_nickname UNIQUE (nickname)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;

CREATE TABLE rating (
    rating_id  BIGINT      NOT NULL AUTO_INCREMENT,
    member_id  BIGINT      NOT NULL,
    movie_id   BIGINT      NOT NULL, -- TMDB 영화 ID (외래 키 아님)
    score      TINYINT     NOT NULL,
    comment    TEXT        NULL,
    created_at DATETIME(6) NOT NULL,
    updated_at DATETIME(6) NOT NULL,
    PRIMARY KEY (rating_id),
    -- 한 회원은 한 영화에 평점을 하나만 남깁니다. (member_id, movie_id) 조회에도 쓰여요.
    CONSTRAINT uk_rating_member_movie UNIQUE (member_id, movie_id),
    CONSTRAINT ck_rating_score CHECK (score BETWEEN 1 AND 5),
    CONSTRAINT fk_rating_member FOREIGN KEY (member_id) REFERENCES member (member_id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;

-- 내 평점 목록: WHERE member_id = ? ORDER BY rating_id DESC
CREATE INDEX idx_rating_member_rating ON rating (member_id, rating_id);

CREATE TABLE favorite (
    favorite_id BIGINT      NOT NULL AUTO_INCREMENT,
    member_id   BIGINT      NOT NULL,
    movie_id    BIGINT      NOT NULL, -- TMDB 영화 ID (외래 키 아님)
    created_at  DATETIME(6) NOT NULL,
    updated_at  DATETIME(6) NOT NULL,
    PRIMARY KEY (favorite_id),
    -- 같은 영화를 두 번 즐겨찾기하지 않도록 막고, (member_id, movie_id) 조회에도 쓰여요.
    CONSTRAINT uk_favorite_member_movie UNIQUE (member_id, movie_id),
    CONSTRAINT fk_favorite_member FOREIGN KEY (member_id) REFERENCES member (member_id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;

-- 내 즐겨찾기 목록: WHERE member_id = ? ORDER BY favorite_id DESC
CREATE INDEX idx_favorite_member_favorite ON favorite (member_id, favorite_id);
