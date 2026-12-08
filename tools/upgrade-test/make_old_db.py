"""Builds a database exactly as the FIRST app release (Room schema version 1) would have left it, with a small real-looking shop.
Usage: python3 make_old_db.py out.db"""
import sqlite3, sys, os

out = sys.argv[1]
if os.path.exists(out):
    os.remove(out)
db = sqlite3.connect(out)
db.executescript("""
CREATE TABLE products (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, brand TEXT NOT NULL, model TEXT NOT NULL, ramGb INTEGER NOT NULL, storageGb INTEGER NOT NULL, colour TEXT NOT NULL, imei1 TEXT, imei2 TEXT, purchasePrice INTEGER NOT NULL, sellingPrice INTEGER NOT NULL, quantity INTEGER NOT NULL, createdAt INTEGER NOT NULL, updatedAt INTEGER NOT NULL);
CREATE UNIQUE INDEX index_products_imei1 ON products (imei1);
CREATE UNIQUE INDEX index_products_imei2 ON products (imei2);
CREATE TABLE sales (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, productId INTEGER, itemLabel TEXT NOT NULL, imei1 TEXT, imei2 TEXT, customerName TEXT NOT NULL, customerPhone TEXT NOT NULL, quantity INTEGER NOT NULL, unitCost INTEGER NOT NULL, unitPrice INTEGER NOT NULL, amountPaid INTEGER NOT NULL, soldAt INTEGER NOT NULL, note TEXT NOT NULL, voided INTEGER NOT NULL, voidedAt INTEGER, createdAt INTEGER NOT NULL, FOREIGN KEY(productId) REFERENCES products(id) ON UPDATE NO ACTION ON DELETE SET NULL);
CREATE INDEX index_sales_productId ON sales (productId);
CREATE INDEX index_sales_soldAt ON sales (soldAt);
CREATE TABLE purchases (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, productId INTEGER, itemLabel TEXT NOT NULL, imei1 TEXT, imei2 TEXT, supplierName TEXT NOT NULL, supplierPhone TEXT NOT NULL, quantity INTEGER NOT NULL, unitCost INTEGER NOT NULL, purchasedAt INTEGER NOT NULL, note TEXT NOT NULL, createdAt INTEGER NOT NULL, FOREIGN KEY(productId) REFERENCES products(id) ON UPDATE NO ACTION ON DELETE SET NULL);
CREATE INDEX index_purchases_productId ON purchases (productId);
CREATE INDEX index_purchases_purchasedAt ON purchases (purchasedAt);
INSERT INTO products VALUES (1,'Samsung','A15',8,128,'Black','490154203237518',NULL,30000,36000,0,1,1);
INSERT INTO products VALUES (2,'Vivo','Y20',4,64,'Blue','356938035643809',NULL,20000,25000,1,1,1);
INSERT INTO products VALUES (3,'Itel','Cover',0,0,'',NULL,NULL,500,800,20,1,1);
INSERT INTO purchases VALUES (1,1,'Samsung A15','490154203237518',NULL,'Haji Traders','0300',1,30000,1000,'',1000);
INSERT INTO purchases VALUES (2,2,'Vivo Y20','356938035643809',NULL,'Haji Traders','0300',1,20000,1100,'',1100);
INSERT INTO purchases VALUES (3,3,'Itel Cover',NULL,NULL,'','',20,500,1200,'',1200);
INSERT INTO sales VALUES (1,1,'Samsung A15','490154203237518',NULL,'Ali Raza','0311',1,30000,36000,20000,2000,'',0,NULL,2000);
INSERT INTO sales VALUES (2,3,'Itel Cover',NULL,NULL,'Walk-in customer','',5,500,800,4000,2100,'',0,NULL,2100);
INSERT INTO sales VALUES (3,3,'Itel Cover',NULL,NULL,'Bilal','',2,500,800,1600,2200,'',1,2300,2200);
PRAGMA user_version=1;
""")
db.commit()
db.execute("PRAGMA journal_mode=DELETE")
db.close()
print("wrote", out)
