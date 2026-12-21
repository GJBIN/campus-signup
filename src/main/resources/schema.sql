CREATE TABLE IF NOT EXISTS student (
    id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    student_no VARCHAR(24) NOT NULL,
    name VARCHAR(40) NOT NULL,
    CONSTRAINT uq_student_no UNIQUE (student_no)
);

CREATE TABLE IF NOT EXISTS activity (
    id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    title VARCHAR(80) NOT NULL,
    category VARCHAR(24) NOT NULL,
    location VARCHAR(80) NOT NULL,
    capacity INT NOT NULL,
    remaining INT NOT NULL,
    status VARCHAR(10) NOT NULL,
    CONSTRAINT ck_quota CHECK (capacity > 0 AND remaining >= 0 AND remaining <= capacity),
    CONSTRAINT ck_status CHECK (status IN ('OPEN', 'CLOSED')),
    INDEX ix_activity_filter (status, category, id)
);

CREATE TABLE IF NOT EXISTS registration (
    id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    activity_id BIGINT NOT NULL,
    student_id BIGINT NOT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uq_activity_student UNIQUE (activity_id, student_id),
    CONSTRAINT fk_reg_activity FOREIGN KEY (activity_id) REFERENCES activity(id),
    CONSTRAINT fk_reg_student FOREIGN KEY (student_id) REFERENCES student(id),
    INDEX ix_reg_list (activity_id, created_at, id),
    INDEX ix_student_list (student_id, id)
);
