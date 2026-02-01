-- Migration script to handle foreign key constraints for product deletion
-- This allows deleting products even if they have order history

-- Drop the existing foreign key constraint
ALTER TABLE order_item DROP FOREIGN KEY FKqyox2hjt1nix0cwrs1sg5lqhp;

-- Add new foreign key with CASCADE DELETE
ALTER TABLE order_item 
ADD CONSTRAINT FKqyox2hjt1nix0cwrs1sg5lqhp 
FOREIGN KEY (product_id) 
REFERENCES vendor_products(id) 
ON DELETE CASCADE;

-- Verify the change
SHOW CREATE TABLE order_item;
