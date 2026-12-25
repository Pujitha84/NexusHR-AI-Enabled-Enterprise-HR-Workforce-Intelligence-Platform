-- Set when HR creates a login or resets a password. The person has to choose
-- their own password before they can use anything else.
ALTER TABLE app_users ADD COLUMN must_change_password BOOLEAN NOT NULL DEFAULT FALSE;
