CREATE TABLE IF NOT EXISTS `virtual_machine` (
    `id` bigint NOT NULL AUTO_INCREMENT, `cpu_cores` int DEFAULT NULL,
     `created_at` datetime(6) NOT NULL,
    `customer_id` bigint NOT NULL,
    `memory_gb` int DEFAULT NULL,
    `name` varchar(255) DEFAULT NULL,
    `status` enum('PROVISIONING','RUNNING','STOPPED') DEFAULT NULL,
    `last_status_changed_at` datetime(6) DEFAULT NULL,
    PRIMARY KEY (`id`)
) ENGINE=InnoDB AUTO_INCREMENT=5 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;