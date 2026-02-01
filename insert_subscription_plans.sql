-- Insert subscription plans into the database
-- Run this after creating a fresh database

INSERT INTO subscription_plan (id, name, price, duration_in_days, features, is_active) 
VALUES 
(1, 'PRO PLAN', 999.00, 30, 'AI Monitoring,Environment Tracking,Crop Marketplace,Priority Support', 1),
(2, 'PREMIUM PLAN', 1999.00, 90, 'All PRO Features,Advanced Analytics,Unlimited Listings,24/7 Support,Custom Reports', 1);

-- Verify the insertion
SELECT * FROM subscription_plan;

