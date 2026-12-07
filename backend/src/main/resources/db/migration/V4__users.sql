-- Who may log in. Passwords are BCrypt hashes, never the password itself. The rows are written
-- on startup by UserSeeder, from configuration: the demo password is public, the HR manager's
-- comes from the environment.
CREATE TABLE app_user (
    username      VARCHAR(50)  PRIMARY KEY,
    password_hash VARCHAR(100) NOT NULL,
    role          VARCHAR(20)  NOT NULL CHECK (role IN ('HR_MANAGER', 'VIEWER'))
);
