-- F04: administração de políticas de IA (quotas/orçamento) no ai-service.
INSERT INTO permission (code, description) VALUES
    ('ai:manage', 'Gerenciar políticas e quotas de IA')
ON CONFLICT (code) DO NOTHING;

INSERT INTO role_permission (role_id, permission_code)
SELECT r.id, p.code FROM role r JOIN permission p ON p.code = 'ai:manage'
WHERE r.code IN ('ADMIN', 'SUPER_ADMIN')
ON CONFLICT DO NOTHING;
