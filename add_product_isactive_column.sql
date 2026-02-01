-- Migration script to add is_active column to vendor_products table
-- This enables soft delete functionality for products

-- Add is_active column with default value true
ALTER TABLE vendor_products ADD COLUMN is_active BOOLEAN NOT NULL DEFAULT TRUE;

-- Verify the change
DESCRIBE vendor_products;
