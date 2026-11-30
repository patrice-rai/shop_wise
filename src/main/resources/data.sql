-- Catalogue de demonstration (les quatre premiers produits sont ceux du code d'origine)
INSERT INTO PRODUCTS (name, description, price, created_at, updated_at) VALUES
('iPhone 15', 'Latest Apple smartphone', 999.99, CURRENT_TIMESTAMP(), CURRENT_TIMESTAMP()),
('Samsung Galaxy S24', 'Latest Samsung smartphone', 899.99, CURRENT_TIMESTAMP(), CURRENT_TIMESTAMP()),
('MacBook Pro 16"', 'Apple laptop', 2499.99, CURRENT_TIMESTAMP(), CURRENT_TIMESTAMP()),
('Dell XPS 13', 'Dell ultrabook', 1299.99, CURRENT_TIMESTAMP(), CURRENT_TIMESTAMP()),
('AirPods Pro', 'Apple wireless earbuds with noise cancelling', 279.00, CURRENT_TIMESTAMP(), CURRENT_TIMESTAMP()),
('iPhone 15 Case', 'Protective silicone case for Apple iPhone 15 smartphone', 29.90, CURRENT_TIMESTAMP(), CURRENT_TIMESTAMP()),
('USB-C Charger 30W', 'Fast charger compatible with smartphone and laptop', 24.90, CURRENT_TIMESTAMP(), CURRENT_TIMESTAMP()),
('Galaxy Buds 3', 'Samsung wireless earbuds', 179.00, CURRENT_TIMESTAMP(), CURRENT_TIMESTAMP()),
('Laptop Sleeve 16"', 'Protective sleeve for 16 inch laptop', 39.90, CURRENT_TIMESTAMP(), CURRENT_TIMESTAMP()),
('Wireless Mouse', 'Bluetooth mouse for laptop and ultrabook', 49.90, CURRENT_TIMESTAMP(), CURRENT_TIMESTAMP());

-- Ventes de demonstration : elles donnent de la matiere au module de recommandation
INSERT INTO SALES (sold_at, total_amount, created_by) VALUES
(DATEADD('DAY', -8, CURRENT_TIMESTAMP()), 1308.89, 'marie'),
(DATEADD('DAY', -7, CURRENT_TIMESTAMP()), 1054.79, 'marie'),
(DATEADD('DAY', -6, CURRENT_TIMESTAMP()), 1103.89, 'marie'),
(DATEADD('DAY', -5, CURRENT_TIMESTAMP()), 2589.79, 'marie'),
(DATEADD('DAY', -4, CURRENT_TIMESTAMP()), 1389.79, 'marie'),
(DATEADD('DAY', -3, CURRENT_TIMESTAMP()), 1278.99, 'marie'),
(DATEADD('DAY', -2, CURRENT_TIMESTAMP()), 1078.99, 'marie'),
(DATEADD('DAY', -1, CURRENT_TIMESTAMP()), 2599.69, 'marie');

INSERT INTO SALE_LINES (sale_id, product_id, product_name, quantity, unit_price, line_total) VALUES
(1, 1, 'iPhone 15', 1, 999.99, 999.99),
(1, 6, 'iPhone 15 Case', 1, 29.90, 29.90),
(1, 5, 'AirPods Pro', 1, 279.00, 279.00),
(2, 1, 'iPhone 15', 1, 999.99, 999.99),
(2, 6, 'iPhone 15 Case', 1, 29.90, 29.90),
(2, 7, 'USB-C Charger 30W', 1, 24.90, 24.90),
(3, 2, 'Samsung Galaxy S24', 1, 899.99, 899.99),
(3, 8, 'Galaxy Buds 3', 1, 179.00, 179.00),
(3, 7, 'USB-C Charger 30W', 1, 24.90, 24.90),
(4, 3, 'MacBook Pro 16"', 1, 2499.99, 2499.99),
(4, 9, 'Laptop Sleeve 16"', 1, 39.90, 39.90),
(4, 10, 'Wireless Mouse', 1, 49.90, 49.90),
(5, 4, 'Dell XPS 13', 1, 1299.99, 1299.99),
(5, 10, 'Wireless Mouse', 1, 49.90, 49.90),
(5, 9, 'Laptop Sleeve 16"', 1, 39.90, 39.90),
(6, 1, 'iPhone 15', 1, 999.99, 999.99),
(6, 5, 'AirPods Pro', 1, 279.00, 279.00),
(7, 2, 'Samsung Galaxy S24', 1, 899.99, 899.99),
(7, 8, 'Galaxy Buds 3', 1, 179.00, 179.00),
(8, 3, 'MacBook Pro 16"', 1, 2499.99, 2499.99),
(8, 10, 'Wireless Mouse', 1, 49.90, 49.90),
(8, 7, 'USB-C Charger 30W', 2, 24.90, 49.80);
