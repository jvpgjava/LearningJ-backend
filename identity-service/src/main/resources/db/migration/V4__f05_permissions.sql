-- F05: geração assistida por IA (A05/A06) e gestão de desafios (E09).
INSERT INTO permission (code, description) VALUES
    ('ai:generate', 'Gerar rascunhos assistidos por IA e revisar código'),
    ('challenge:manage', 'Criar, revisar e publicar desafios de programação')
ON CONFLICT (code) DO NOTHING;

INSERT INTO role_permission (role_id, permission_code)
SELECT r.id, p.code FROM role r JOIN permission p ON p.code = 'ai:generate'
WHERE r.code IN ('AUTHOR', 'TEACHER', 'RESEARCHER', 'MENTOR', 'CONTENT_MANAGER', 'ADMIN', 'SUPER_ADMIN')
ON CONFLICT DO NOTHING;

INSERT INTO role_permission (role_id, permission_code)
SELECT r.id, p.code FROM role r JOIN permission p ON p.code = 'challenge:manage'
WHERE r.code IN ('TEACHER', 'MENTOR', 'CONTENT_MANAGER', 'ADMIN', 'SUPER_ADMIN')
ON CONFLICT DO NOTHING;
