-- Demo seed (run against PostgreSQL after schema/JPA init as needed; passwords are bcrypt for Password123!)
INSERT INTO app_users (username,email,password_hash,full_name,enabled,locked,created_at,updated_at,version) VALUES
('admin','admin@insuretechx.local','$2a$10$7EqJtq98hPqEX7fNZaFWoOHi4a4r1N2M/0wFZf7Nf7G8Bz0h5pT6e','Company Administrator',true,false,now(),now(),0)
ON CONFLICT (username) DO NOTHING;
INSERT INTO user_roles (user_id,role) SELECT id,'COMPANY_ADMIN' FROM app_users WHERE username='admin' ON CONFLICT DO NOTHING;
-- Note: primary demo seeding is handled by Java DataInitializer in dev/docker.
