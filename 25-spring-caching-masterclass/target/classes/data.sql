-- Categories
INSERT INTO categories (name, description) VALUES ('Electronics',  'Electronic devices and gadgets');
INSERT INTO categories (name, description) VALUES ('Peripherals',   'Computer peripherals and accessories');
INSERT INTO categories (name, description) VALUES ('Storage',       'Data storage devices');
INSERT INTO categories (name, description) VALUES ('Networking',    'Network equipment and accessories');
INSERT INTO categories (name, description) VALUES ('Audio',         'Audio equipment and accessories');

-- Products (Electronics)
INSERT INTO products (name, price, stock, category_id, created_at, updated_at) VALUES ('MacBook Pro 14',    1999.99, 30,  1, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP);
INSERT INTO products (name, price, stock, category_id, created_at, updated_at) VALUES ('Dell XPS 15',       1499.99, 45,  1, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP);
INSERT INTO products (name, price, stock, category_id, created_at, updated_at) VALUES ('iPad Air',           799.99, 60,  1, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP);

-- Products (Peripherals)
INSERT INTO products (name, price, stock, category_id, created_at, updated_at) VALUES ('Logitech MX Master',  99.99, 150, 2, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP);
INSERT INTO products (name, price, stock, category_id, created_at, updated_at) VALUES ('Mechanical Keyboard',  79.99, 200, 2, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP);
INSERT INTO products (name, price, stock, category_id, created_at, updated_at) VALUES ('USB-C Hub 7-in-1',     49.99, 300, 2, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP);

-- Products (Storage)
INSERT INTO products (name, price, stock, category_id, created_at, updated_at) VALUES ('Samsung SSD 1TB',    129.99, 100, 3, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP);
INSERT INTO products (name, price, stock, category_id, created_at, updated_at) VALUES ('WD External 2TB',     89.99, 75,  3, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP);

-- Products (Networking)
INSERT INTO products (name, price, stock, category_id, created_at, updated_at) VALUES ('ASUS WiFi 6 Router',  199.99, 50,  4, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP);
INSERT INTO products (name, price, stock, category_id, created_at, updated_at) VALUES ('TP-Link Switch 8P',    39.99, 120, 4, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP);

-- Products (Audio)
INSERT INTO products (name, price, stock, category_id, created_at, updated_at) VALUES ('Sony WH-1000XM5',    349.99, 80,  5, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP);
INSERT INTO products (name, price, stock, category_id, created_at, updated_at) VALUES ('AirPods Pro 2',       249.99, 90,  5, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP);
