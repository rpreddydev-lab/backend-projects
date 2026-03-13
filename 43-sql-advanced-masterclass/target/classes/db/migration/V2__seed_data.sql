-- ============================================================
-- Project 43: SQL Advanced Masterclass — Seed Data
-- ============================================================

-- Departments
INSERT INTO departments (name, budget) VALUES
    ('Engineering',   1500000.00),
    ('Marketing',      500000.00),
    ('Sales',          800000.00),
    ('HR',             300000.00),
    ('Finance',        600000.00);

-- Employees (no manager for first rows, self-referencing hierarchy added after)
INSERT INTO employees (first_name, last_name, email, salary, hire_date, department_id, manager_id) VALUES
    ('Alice',   'Smith',   'alice@corp.com',   120000, '2018-03-15', 1, NULL),
    ('Bob',     'Jones',   'bob@corp.com',      95000, '2019-06-01', 1, 1),
    ('Carol',   'White',   'carol@corp.com',    88000, '2020-01-20', 1, 1),
    ('Dave',    'Brown',   'dave@corp.com',    105000, '2017-11-10', 2, NULL),
    ('Eve',     'Davis',   'eve@corp.com',      72000, '2021-04-05', 2, 4),
    ('Frank',   'Miller',  'frank@corp.com',    98000, '2018-09-23', 3, NULL),
    ('Grace',   'Wilson',  'grace@corp.com',    67000, '2022-02-14', 3, 6),
    ('Henry',   'Moore',   'henry@corp.com',    74000, '2020-07-30', 3, 6),
    ('Iris',    'Taylor',  'iris@corp.com',     60000, '2023-01-10', 4, NULL),
    ('Jack',    'Anderson','jack@corp.com',     115000, '2016-05-20', 5, NULL),
    ('Karen',   'Thomas',  'karen@corp.com',    80000, '2019-08-15', 1, 1),
    ('Leo',     'Jackson', 'leo@corp.com',      92000, '2020-11-05', 5, 10);

-- Products
INSERT INTO products (name, category, price, stock) VALUES
    ('MacBook Pro 16',     'Laptops',     2499.99, 50),
    ('Dell XPS 15',        'Laptops',     1999.99, 75),
    ('iPhone 15 Pro',      'Phones',      1099.99, 200),
    ('Samsung Galaxy S24', 'Phones',       999.99, 150),
    ('iPad Air',           'Tablets',      749.99, 100),
    ('AirPods Pro',        'Audio',        249.99, 300),
    ('Sony WH-1000XM5',    'Audio',        349.99, 120),
    ('LG 4K Monitor',      'Monitors',     599.99, 60),
    ('ASUS ROG Gaming',    'Monitors',     799.99, 40),
    ('Logitech MX Master', 'Accessories',   99.99, 500),
    ('Mechanical Keyboard','Accessories',  149.99, 200),
    ('USB-C Hub',          'Accessories',   59.99, 400),
    ('External SSD 2TB',   'Storage',      179.99, 150),
    ('NAS Drive 8TB',      'Storage',      399.99, 30),
    ('Webcam 4K',          'Accessories',  129.99, 80);

-- Orders
INSERT INTO orders (customer_id, product_id, quantity, total_amount, status, order_date) VALUES
    (101, 1, 1, 2499.99, 'COMPLETED', '2024-01-05'),
    (102, 3, 2, 2199.98, 'COMPLETED', '2024-01-10'),
    (103, 6, 3,  749.97, 'COMPLETED', '2024-01-15'),
    (101, 5, 1,  749.99, 'COMPLETED', '2024-01-20'),
    (104, 2, 1, 1999.99, 'COMPLETED', '2024-02-03'),
    (105, 7, 2,  699.98, 'SHIPPED',   '2024-02-10'),
    (102, 4, 1,  999.99, 'COMPLETED', '2024-02-15'),
    (106, 9, 1,  799.99, 'COMPLETED', '2024-02-20'),
    (107, 10,2,  199.98, 'PENDING',   '2024-03-01'),
    (103, 13,1,  179.99, 'COMPLETED', '2024-03-05'),
    (101, 8, 1,  599.99, 'COMPLETED', '2024-03-10'),
    (108, 1, 2, 4999.98, 'SHIPPED',   '2024-03-15'),
    (104, 11,1,  149.99, 'PENDING',   '2024-03-20'),
    (109, 3, 1, 1099.99, 'COMPLETED', '2024-04-01'),
    (102, 14,1,  399.99, 'COMPLETED', '2024-04-05'),
    (110, 6, 4,  999.96, 'COMPLETED', '2024-04-10'),
    (105, 2, 1, 1999.99, 'COMPLETED', '2024-04-15'),
    (101, 12,2,  119.98, 'PENDING',   '2024-04-20'),
    (106, 4, 2, 1999.98, 'COMPLETED', '2024-05-01'),
    (107, 15,1,  129.99, 'COMPLETED', '2024-05-05');

-- Salary history
INSERT INTO salary_history (employee_id, salary, effective_date, end_date) VALUES
    (1, 95000, '2018-03-15', '2019-03-14'),
    (1, 105000,'2019-03-15', '2020-03-14'),
    (1, 120000,'2020-03-15', NULL),
    (2, 80000, '2019-06-01', '2021-05-31'),
    (2, 95000, '2021-06-01', NULL),
    (4, 90000, '2017-11-10', '2020-11-09'),
    (4, 105000,'2020-11-10', NULL),
    (10,95000, '2016-05-20', '2018-05-19'),
    (10,108000,'2018-05-20', '2021-05-19'),
    (10,115000,'2021-05-20', NULL);
