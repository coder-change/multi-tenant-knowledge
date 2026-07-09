USE ai_knowledge_base;

-- 插入默认租户
INSERT IGNORE INTO tenants (tenant_code, name, plan, status, quota_documents, quota_questions_per_month, quota_storage_gb)
VALUES ('default', '默认租户', 'FREE', 'ACTIVE', 100, 500, 1);

INSERT IGNORE INTO tenants (tenant_code, name, plan, status, quota_documents, quota_questions_per_month, quota_storage_gb)
VALUES ('demo', '演示租户', 'PRO', 'ACTIVE', 10000, 50000, 100);

-- 测试用户（BCrypt 加密）
-- admin / admin123   user / user123   platform / admin123
INSERT INTO sys_users (username, email, password, tenant_id, roles, enabled) VALUES
('admin', 'admin@default.com', '$2a$10$EOX/.wGamqjz5HIYcV1vR.HbN5WusGzlEWJhOnDob6uLEcHXDenYi', 'default', 'ADMIN', 1),
('user', 'user@default.com', '$2a$10$NlzAq/aGKZ80Ejd2J.81uuMssA9MiOYzTqksc9KkJy5l4XYuJIA7a', 'default', 'USER', 1),
('platform', 'platform@system.com', '$2a$10$EOX/.wGamqjz5HIYcV1vR.HbN5WusGzlEWJhOnDob6uLEcHXDenYi', 'system', 'PLATFORM_ADMIN', 1)
ON DUPLICATE KEY UPDATE
    email = VALUES(email),
    password = VALUES(password),
    tenant_id = VALUES(tenant_id),
    roles = VALUES(roles),
    enabled = VALUES(enabled);

