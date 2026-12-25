"""Checks the database the NEW app left behind after upgrading over an old install.
Usage: python3 verify_db.py after.db   (exit code 1 if anything is wrong)"""
import sqlite3, sys

db = sqlite3.connect(sys.argv[1])
one = lambda q: db.execute(q).fetchone()[0]
fails = []
def check(name, cond, detail=""):
    print(("PASS " if cond else "FAIL ") + name + (f"  [{detail}]" if detail else ""))
    if not cond: fails.append(name)

check("schema is the current version (8)", one("PRAGMA user_version") == 8, str(one("PRAGMA user_version")))
check("3 products kept", one("select count(*) from products") == 3)
check("3 purchases kept", one("select count(*) from purchases") == 3)
check("3 sales kept (one cancelled)", one("select count(*) from sales") == 3 and one("select count(*) from sales where voided=1") == 1)
check("IMEI of the sold Samsung kept", one("select count(*) from products where imei1='490154203237518'") == 1)
check("Itel stock quantity kept (20)", one("select quantity from products where id=3") == 20)
check("Vivo in stock kept (1)", one("select quantity from products where id=2") == 1)
check("net receipts equal what customers had paid (20000+4000; the cancelled sale nets to zero)",
      one("select coalesce(sum(amount),0) from payments where kind='RECEIPT'") == 24000,
      str(one("select coalesce(sum(amount),0) from payments where kind='RECEIPT'")))
check("instalment plans table exists and is empty", one("select count(*) from sqlite_master where name='installment_plans'") == 1 and one("select count(*) from installment_plans") == 0)
check("new tables exist", one("select count(*) from sqlite_master where name in ('accounts','parties','payments','sale_returns','expenses','investors','shop_profile')") >= 6)
check("foreign keys are valid", db.execute("PRAGMA foreign_key_check").fetchall() == [])
check("integrity ok", one("PRAGMA integrity_check") == "ok")
check("IMEI unique index still there", one("select count(*) from sqlite_master where name='index_products_imei1'") == 1)
sys.exit(1 if fails else 0)
