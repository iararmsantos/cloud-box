CREATE INDEX idx_vm_customer_created ON virtual_machine (customer_id, created_at);
CREATE INDEX idx_vm_status_created   ON virtual_machine (status, created_at);
CREATE INDEX idx_vm_created          ON virtual_machine (created_at);

ALTER TABLE virtual_machine ADD COLUMN version BIGINT NOT NULL DEFAULT 0;