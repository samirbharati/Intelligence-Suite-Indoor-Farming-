-- Migration script to fix role column size issue
-- This allows storing SUBSCRIBED_VENDOR (18 characters) and other long role names

-- Alter the users table to increase role column size
ALTER TABLE users MODIFY COLUMN role VARCHAR(30);

-- Verify the change
DESCRIBE users;
