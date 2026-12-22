CREATE TABLE processed_event (
    id           BIGINT       NOT NULL AUTO_INCREMENT,
    event_id     VARCHAR(36)  NOT NULL,
    vm_id        BIGINT       NULL,
    processed_at DATETIME(6)  NULL,
    PRIMARY KEY (id),
    CONSTRAINT uk_processed_event_event_id UNIQUE (event_id)
) ENGINE=InnoDB;

CREATE TABLE outbox_event (
    id           BIGINT       NOT NULL AUTO_INCREMENT,
    event_id     VARCHAR(36)  NOT NULL,
    vm_id        BIGINT       NULL,
    retry_count  INT NOT NULL DEFAULT 0,
    created_at DATETIME(6)  NULL,
    published_at DATETIME(6)  NULL,
    PRIMARY KEY (id),
    CONSTRAINT uk_outbox_event_id UNIQUE (event_id)
) ENGINE=InnoDB;