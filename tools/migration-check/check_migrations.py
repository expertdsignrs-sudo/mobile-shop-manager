"""
Runs the real migration SQL (exported from the app's Kotlin source) on a real SQLite database that starts as a
version-1 shop with data, and checks nothing is lost and the money still adds up.
Usage: python3 check_migrations.py migrations.json
"""
import json, sqlite3, sys

steps = json.load(open(sys.argv[1]))
db = sqlite3.connect(":memory:")
db.execute("PRAGMA foreign_keys=ON")

# version 1 schema exactly as Room created it for the first release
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
""")

# a small real-looking shop
db.executescript("""
INSERT INTO products VALUES (1,'Samsung','A15',8,128,'Black','490154203237518',NULL,30000,36000,0,1,1);
INSERT INTO products VALUES (2,'Vivo','Y20',4,64,'Blue','356938035643809',NULL,20000,25000,1,1,1);
INSERT INTO products VALUES (3,'Itel','Cover',0,0,'',NULL,NULL,500,800,20,1,1);
INSERT INTO purchases VALUES (1,1,'Samsung A15',  '490154203237518',NULL,'Haji Traders','0300',1,30000,1000,'',1000);
INSERT INTO purchases VALUES (2,2,'Vivo Y20',     '356938035643809',NULL,'Haji Traders','0300',1,20000,1100,'',1100);
INSERT INTO purchases VALUES (3,3,'Itel Cover',   NULL,NULL,'',                '',    20,500,1200,'',1200);
INSERT INTO sales VALUES (1,1,'Samsung A15','490154203237518',NULL,'Ali Raza','0311',1,30000,36000,20000,2000,'',0,NULL,2000);
INSERT INTO sales VALUES (2,3,'Itel Cover',NULL,NULL,'Walk-in customer','',5,500,800,4000,2100,'',0,NULL,2100);
INSERT INTO sales VALUES (3,3,'Itel Cover',NULL,NULL,'Bilal','',2,500,800,1600,2200,'',1,2300,2200);
""")
before = {t: db.execute(f"select count(*) from {t}").fetchone()[0] for t in ("products", "sales", "purchases")}
sales_paid = db.execute("select sum(amountPaid) from sales where voided=0").fetchone()[0]
purch_total = db.execute("select sum(quantity*unitCost) from purchases").fetchone()[0]

for k in ("1_2", "2_3", "3_4", "4_5", "5_6", "6_7", "7_8"):
    for sql in steps[k]:
        db.execute(sql)
    db.commit()

def one(q): return db.execute(q).fetchone()[0]
fails = []
def check(name, cond):
    print(("PASS " if cond else "FAIL ") + name)
    if not cond: fails.append(name)

for t, n in before.items():
    check(f"{t}: no rows lost ({n})", one(f"select count(*) from {t}") == n)
check("sales paid total unchanged as RECEIPT payments", one("select sum(amount) from payments where kind='RECEIPT'") == sales_paid)
check("purchase total became PAYOUT payments", one("select sum(amount) from payments where kind='PAYOUT'") == purch_total)
check("exactly one Cash account", one("select count(*) from accounts") == 1 and one("select name from accounts") == "Cash")
cash = one("select openingBalance from accounts") + one("select sum(amount) from payments where kind='RECEIPT'") - one("select sum(amount) from payments where kind='PAYOUT'")
check(f"cash = receipts - payouts ({cash})", cash == sales_paid - purch_total)
check("walk-in sale that was paid in full has no customer ledger", one("select partyId is null from sales where id=2") == 1)
check("named customer 'Ali Raza' got a ledger", one("select count(*) from parties where kind='CUSTOMER' and name='Ali Raza'") == 1)
check("Ali owes 16000", one("select unitPrice*quantity-amountPaid from sales where id=1") == 16000)
check("supplier Haji created once", one("select count(*) from parties where kind='SUPPLIER' and name='Haji Traders'") == 1)
check("voided sale kept with 0 paid", one("select amountPaid from sales where id=3") == 0 and one("select voided from sales where id=3") == 1)
check("purchases.voided defaults to 0", one("select count(*) from purchases where voided=0") == 3)
check("sales.returnedQty defaults to 0 / invoiceId null", one("select count(*) from sales where returnedQty=0 and invoiceId is null") == 3)
check("new tables exist and are empty", all(one(f"select count(*) from {t}") == 0 for t in ("shop_profile", "investors", "capital_entries", "investor_payouts", "expenses", "distributions", "sale_returns")))
check("foreign keys valid", db.execute("PRAGMA foreign_key_check").fetchall() == [])
check("IMEI unique indexes survived", one("select count(*) from sqlite_master where name in ('index_products_imei1','index_products_imei2')") == 2)
# investors can be used right after migration
db.execute("insert into investors (name,phone,createdAt) values ('Fareed','',1)")
db.execute("insert into capital_entries (investorId,kind,amount,accountId,effectiveAt,description,createdAt,voided) values (1,'INVEST',400000,1,1,'x',1,0)")
check("capital entry accepted after migration", one("select count(*) from capital_entries") == 1)
try:
    db.execute("insert into capital_entries (investorId,kind,amount,accountId,effectiveAt,description,createdAt,voided) values (99,'INVEST',1,1,1,'x',1,0)")
    check("capital entry for a missing partner is refused by the database", False)
except sqlite3.IntegrityError:
    check("capital entry for a missing partner is refused by the database", True)
check("installment_plans table exists and is empty", one("select count(*) from installment_plans") == 0)
check("installment_plans has its two indexes", one("select count(*) from sqlite_master where name in ('index_installment_plans_saleId','index_installment_plans_partyId')") == 2)
db.execute("insert into installment_plans (saleId,partyId,downPayment,financed,months,firstDueAt,guarantorName,guarantorPhone,cnic,note,createdAt) values (1," + str(one("select partyId from sales where id=1")) + ",20000,16000,4,1,'','','','',1)")
check("a plan can be added for an existing sale and customer", one("select count(*) from installment_plans") == 1)
try:
    db.execute("insert into installment_plans (saleId,partyId,downPayment,financed,months,firstDueAt,guarantorName,guarantorPhone,cnic,note,createdAt) values (1," + str(one("select partyId from sales where id=1")) + ",1,1,1,1,'','','','',1)")
    check("a second plan for the same sale is refused", False)
except sqlite3.IntegrityError:
    check("a second plan for the same sale is refused", True)
try:
    db.execute("insert into installment_plans (saleId,partyId,downPayment,financed,months,firstDueAt,guarantorName,guarantorPhone,cnic,note,createdAt) values (999,1,1,1,1,1,'','','','',1)")
    check("a plan for a missing sale is refused", False)
except sqlite3.IntegrityError:
    check("a plan for a missing sale is refused", True)
check("existing counts unchanged after 7_8", all(one(f"select count(*) from {t}") == n for t, n in before.items()))
print("RESULT:", "ALL PASSED" if not fails else f"{len(fails)} FAILED")
sys.exit(1 if fails else 0)
