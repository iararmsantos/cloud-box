CREATE TABLE IF NOT EXISTS vm_audit_event (
    id              BIGINT       NOT NULL AUTO_INCREMENT,
    vm_id           BIGINT    NOT NULL,
    action          VARCHAR(32)  NOT NULL,
    previous_status VARCHAR(32)  NOT NULL,
    new_status      VARCHAR(32)  NOT NULL,
    occurred_at     DATETIME(6)  NOT NULL,
    actor           VARCHAR(128) NOT NULL,
    correlation_id  VARCHAR(36)  NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT chk_vm_audit_event_action
        CHECK (action IN ('START', 'STOP', 'PROVISIONING_COMPLETED'))
);

CREATE INDEX idx_vm_audit_event_vm_id_occurred_at
    ON vm_audit_event (vm_id, occurred_at);