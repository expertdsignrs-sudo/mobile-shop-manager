"""Drives the real app on an emulator with fictional demo data; saves screenshots, UI trees, taps and video."""
import json, os, re, subprocess, time, traceback
import uiautomator2 as u2

OUT = "capture"; os.makedirs(OUT, exist_ok=True)
PKG = "com.mobileshop.manager.debug"
ACT = PKG + "/com.mobileshop.manager.MainActivity"
def adb(*a): return subprocess.run(["adb", *a], capture_output=True, text=True).stdout
d = None
LOG = []; N = [0]; CH = ["00"]

def shot(name, note=None):
    N[0] += 1
    base = f"{CH[0]}_{N[0]:03d}_{name}"
    time.sleep(1.2)
    adb("shell", "screencap", "-p", "/sdcard/s.png"); adb("pull", "/sdcard/s.png", f"{OUT}/{base}.png")
    open(f"{OUT}/{base}.xml", "w").write(d.dump_hierarchy())
    LOG.append({"shot": base, "note": note}); print("SHOT", base, flush=True)

def kb_shown(): return "mInputShown=true" in adb("shell", "dumpsys", "input_method")
def hidekb():
    if kb_shown(): adb("shell", "input", "keyevent", "4"); time.sleep(0.8)

def find(text, contains=False, scroll=True):
    W, H = d.window_size()
    def q():
        for kw in (("textContains",) if contains else ("text",)) + ("description",):
            s = d(**{kw: text})
            for i in range(s.count):
                b = s[i].info["bounds"]
                if b["top"] > 80 and b["bottom"] < H * 0.88: return s[i]
        return None
    e = q()
    if e or not scroll: return e
    hidekb()
    for direction in (["up"] * 7 + ["down"] * 10):
        if direction == "up": d.swipe(W // 2, int(H * .70), W // 2, int(H * .38), 0.3)
        else: d.swipe(W // 2, int(H * .38), W // 2, int(H * .70), 0.3)
        time.sleep(0.7); e = q()
        if e: return e
    # last resort: anywhere on screen (bottom bar, sticky buttons)
    s = d(textContains=text) if contains else d(text=text)
    if s.exists: return s[s.count - 1]
    raise RuntimeError("not found: " + text)

def center(e):
    b = e.info["bounds"]; return (b["left"] + b["right"]) // 2, (b["top"] + b["bottom"]) // 2

def tap(text, contains=False, name=None, wait=1.2):
    e = find(text, contains); x, y = center(e)
    if name: shot(name, {"tap": [x, y], "bounds": e.info["bounds"], "label": text})
    d.click(x, y); time.sleep(wait)

def tab(label):
    hidekb()
    W, H = d.window_size()
    s = d(text=label)
    for i in range(s.count):
        if s[i].info["bounds"]["top"] > H * 0.85:
            d.click(*center(s[i])); time.sleep(1.5); return
    d.click(*center(s[s.count - 1])); time.sleep(1.5)

def fill(label, value, contains=True):
    e = find(label, contains); d.click(*center(e)); time.sleep(0.9)
    adb("shell", "input", "keyevent", "123")
    for _ in range(14): adb("shell", "input", "keyevent", "67")
    adb("shell", "input", "text", value.replace(" ", "%s")); time.sleep(0.7)
    hidekb()

def back():
    hidekb(); d.press("back"); time.sleep(1.2)

def home():
    for _ in range(5):
        hidekb()
        if d(text="Home").exists and d(text="Stock").exists and d(text="Reports").exists: break
        d.press("back"); time.sleep(1)
    tab("Home")
    W, H = d.window_size()
    for _ in range(4): d.swipe(W // 2, int(H * .35), W // 2, int(H * .85), 0.15)
    time.sleep(1)

def start():
    adb("shell", "am", "start", "-n", ACT); time.sleep(5)

def close_pickers():
    for pkg in ("com.google.android.documentsui", "com.android.documentsui", PKG):
        adb("shell", "am", "force-stop", pkg)
    adb("shell", "input", "keyevent", "3"); time.sleep(1.5)

def relaunch():
    close_pickers(); start()
    if d(text="Unlock").exists:
        fill("PIN", "2468", False); d(text="Unlock").click(); time.sleep(2)

def submit(text, name=None, wait=2.5):
    """Scroll to the bottom of a form and press its button (the screen title can carry the same words)."""
    hidekb()
    W, H = d.window_size()
    for _ in range(4):
        d.swipe(W - 15, int(H * .80), W - 15, int(H * .25), 0.25); time.sleep(0.5)
    time.sleep(0.8)
    s = d(text=text)
    if not s.exists: raise RuntimeError("no button: " + text)
    e = max((s[i] for i in range(s.count)), key=lambda x: x.info["bounds"]["top"])
    x, y = center(e)
    if name: shot(name, {"tap": [x, y], "bounds": e.info["bounds"], "label": text})
    d.click(x, y); time.sleep(wait)

def chapter(cid, fn):
    CH[0] = cid
    rec = subprocess.Popen(["adb", "shell", "screenrecord", "--bit-rate", "8000000", "--time-limit", "180", f"/sdcard/{cid}.mp4"])
    try:
        if cid[3:] not in ("signin", "setup", "collect"): relaunch()
        fn()
    except Exception as ex:
        traceback.print_exc(); LOG.append({"error": f"{cid}: {ex}"}); shot("ERROR", str(ex))
    finally:
        adb("shell", "pkill", "-2", "screenrecord"); time.sleep(3); rec.wait(timeout=30)
        adb("pull", f"/sdcard/{cid}.mp4", f"{OUT}/{cid}.mp4")

def signin():
    adb("install", "-r", "-g", "signin.apk"); start()
    if d(text="Skip for now").exists: d(text="Skip for now").click(); time.sleep(2)
    shot("signin_gate")
    if d(text="Sign in").exists and not d(text="Email").exists: d(text="Sign in").click(); time.sleep(2)
    shot("signin"); fill("Email", "demo@example.com"); fill("Password", "password123"); shot("signin_filled")
    adb("uninstall", PKG)

def setup():
    adb("install", "-r", "-g", "demo.apk"); start()
    for _ in range(6):
        if d(text="New PIN").wait(timeout=20): break
        start()
    shot("pin_setup")
    fill("New PIN", "2468"); fill("Repeat PIN", "2468"); shot("pin_filled")
    tap("Set PIN", name="set_pin"); shot("recovery_code"); tap("I have written it down")
    time.sleep(2); shot("dashboard_empty")

def shopdetails():
    home(); tap("Settings and backup", name="open_settings"); shot("settings_top")
    tap("Edit shop details", name="edit_shop"); shot("shop_dialog")
    for lab, v in (("Shop name", "Demo Mobile Zone"), ("Address", "Main Bazar Demo City"), ("Contact number", "03000000000")):
        try: fill(lab, v)
        except Exception as ex: print(ex)
    shot("shop_filled")
    try: tap("Save")
    except Exception: back()
    home()

def stock():
    home(); tab("Stock"); shot("stock_empty")
    tap("Add phone", name="add_phone_btn"); shot("add_phone_form")
    fill("Model / name", "Galaxy A55"); shot("model_typed")
    fill("IMEI 1", "356938035643809"); shot("imei_typed")
    fill("Purchase price", "100000"); shot("price_typed")
    tap("More details", True, name="more_details")
    fill("Brand", "Samsung"); fill("RAM (GB)", "8"); fill("Storage (GB)", "256"); fill("Colour", "Navy"); shot("details_filled")
    fill("IMEI 2", "352099001761481"); fill("Selling price", "110000"); shot("sellprice_filled")
    submit("Add phone", "submit_phone"); shot("stock_list")
    fill("Search phone or IMEI", "35693803"); shot("stock_search")
    tap("Galaxy A55", True, name="open_phone"); shot("edit_phone")
    fill("Selling price", "110000"); submit("Save changes", "save_changes"); shot("stock_after")

def purchases():
    home(); tab("Purchases"); shot("purchases_empty")
    tap("New purchase", name="new_purchase_btn"); shot("purchase_form")
    fill("Model / name", "Vivo V40"); fill("IMEI 1", "490154203237518"); fill("Purchase price", "105000"); shot("purchase_phone")
    fill("Supplier name", "Demo Traders"); fill("Supplier phone", "03001112233"); shot("purchase_supplier")
    tap("Partial", name="purchase_partial"); fill("Amount paid so far", "60000"); shot("purchase_paid")
    submit("Record purchase", "record_purchase"); shot("purchases_list")
    relaunch(); tab("Purchases"); tap("New purchase"); fill("Model / name", "Charger 25W"); fill("Purchase price", "800"); fill("Quantity", "10"); shot("purchase_accessory")
    submit("Record purchase"); shot("accessory_saved")
    relaunch(); tab("Purchases"); tap("New purchase"); tap("Restock", name="restock_chip"); shot("restock_form"); tap("Tap to choose an item"); shot("restock_picker"); tap("Charger", True); shot("restock_chosen"); back()

def accounts():
    home(); tap("Accounts & ledgers", name="open_accounts"); shot("accounts_cash")
    tap("Add bank or wallet account", name="add_wallet_btn"); shot("wallet_dialog")
    fill("Account name", "JazzCash"); tap("Bank / wallet"); fill("Opening balance", "50000"); shot("wallet_filled")
    tap("Save"); shot("accounts_two")
    try:
        d(text="Cash").click(); time.sleep(1); shot("cash_edit_dialog")
        fill("Opening balance", "300000"); shot("cash_opening"); tap("Save"); shot("accounts_balances")
    except Exception as ex:
        print(ex); back()
    tap("Suppliers", name="tab_suppliers"); shot("suppliers")
    try: tap("Demo Traders"); shot("supplier_statement"); tap("Close")
    except Exception as ex: print(ex)
    home()

def partners():
    home(); tap("Settings and backup"); tap("Partners & investment", name="open_partners"); shot("partners_empty")
    for n, a in (("Ali Demo", "1000000"), ("Usman Demo", "500000")):
        tap("Add partner"); shot("partner_dialog"); fill("Name", n, False); fill("Investment", a); shot("partner_filled"); tap("Save")
    shot("partners_list")
    home()

def sales():
    home(); tab("Sales"); shot("sales_empty")
    tap("New sale", name="new_sale_btn"); shot("sale_form")
    tap("Tap to choose an unsold phone", name="choose_phone"); shot("phone_picker")
    tap("Galaxy A55", True, name="pick_phone")
    fill("Sale price", "110000"); shot("sale_price")
    fill("Customer name", "Ahmed Demo"); fill("Customer phone", "03001234567"); shot("sale_customer")
    tap("Partial", name="sale_partial"); fill("Amount received", "80000"); shot("sale_received")
    submit("Mark as sold", "mark_sold"); shot("sales_list")
    tap("Receive payment", name="receive_payment_btn"); shot("receive_payment_dialog"); back()
    tap("Return", name="return_btn"); shot("return_dialog"); tap("Back")
    tap("Cancel sale", name="cancel_sale_btn"); shot("cancel_sale_dialog"); d.press("back"); time.sleep(1)
    tap("Invoice", name="invoice_btn", wait=5); shot("invoice_share")
    pdfs = adb("shell", "run-as", PKG, "find", ".", "-name", "*.pdf").split()
    print("PDFS", pdfs)
    for i, p in enumerate(pdfs):
        with open(f"{OUT}/invoice{i}.pdf", "wb") as f: subprocess.run(["adb", "exec-out", "run-as", PKG, "cat", p], stdout=f)
    d.press("back"); time.sleep(1.5)

def instalment():
    home(); tap("Instalments", name="open_instalments"); shot("inst_empty")
    tap("New instalment sale", name="new_inst_btn"); shot("inst_form")
    tap("Tap to choose an unsold phone", name="inst_choose"); shot("inst_picker"); tap("Vivo V40", True)
    fill("Instalment price", "130000"); shot("inst_price")
    fill("Down payment", "30000"); shot("inst_down")
    fill("Number of months", "6"); shot("inst_months")
    tap("First instalment due on", name="inst_date"); shot("inst_datepicker"); d.press("back"); time.sleep(1)
    find("Each month", True); shot("inst_preview")
    fill("Customer name", "Bilal Demo"); fill("Customer phone", "03007654321"); shot("inst_customer")
    fill("CNIC", "3510112345671"); fill("Guarantor name", "Hamza Demo"); fill("Guarantor phone", "03009998877"); shot("inst_guarantor")
    submit("Save instalment sale", "inst_save"); shot("inst_saved")
    tap("All active", name="all_active"); shot("inst_active")
    tap("Bilal Demo", name="open_plan"); shot("plan_detail")
    find("Instalment 6"); shot("plan_schedule")
    find("Guarantor", True); shot("plan_details_section")

def collect():
    # move the emulator clock so the first instalment is late
    later = time.gmtime(time.time() + 34 * 86400)
    adb("shell", "date", time.strftime("%m%d%H%M%Y.%S", later)); adb("shell", "am", "broadcast", "-a", "android.intent.action.TIME_SET")
    close_pickers(); start()
    if d(text="Unlock").exists:
        shot("lock_screen"); fill("PIN", "2468", False); shot("lock_filled"); tap("Unlock")
    home(); tap("Instalments"); shot("needs_action")
    tap("Bilal Demo"); shot("plan_late")
    tap("Receive instalment", name="receive_inst_btn"); shot("collect_dialog")
    fill("Amount received", "10000"); shot("collect_filled"); tap("Save"); time.sleep(1.5); shot("receipt_dialog")
    tap("Not now"); shot("plan_after"); find("Part paid", True); shot("part_paid")
    home(); tap("Accounts & ledgers"); tap("Customers"); tap("Bilal Demo"); shot("statement_after")
    home(); shot("dashboard_after")

def customers():
    home(); tap("Accounts & ledgers"); tap("Customers", name="tab_customers"); shot("customers")
    tap("Ahmed Demo", name="open_customer"); shot("customer_statement"); tap("Close")
    tap("Bilal Demo"); shot("customer_statement_inst"); tap("Close")
    tap("Payments", name="tab_payments"); shot("payments")
    home()

def profit():
    home(); tap("Profit & expenses", name="open_profit"); shot("profit_before")
    tap("Add expense", name="add_expense_btn"); shot("expense_dialog")
    fill("Category", "Shop rent", False); fill("Amount", "15000", False); shot("expense_filled"); tap("Save"); shot("profit_after")
    find("Shop rent", True); shot("expense_list")
    home(); W, H = d.window_size(); d.swipe(W // 2, int(H * .7), W // 2, int(H * .5), 0.4); time.sleep(1)
    tap("Day close", name="open_dayclose"); shot("dayclose")
    W, H = d.window_size()
    for _ in range(4): d.swipe(W - 15, int(H * .8), W - 15, int(H * .25), 0.25)
    time.sleep(1); shot("count_drawer")
    home(); shot("dashboard_full")
    W, H = d.window_size(); d.swipe(W // 2, int(H * .8), W // 2, int(H * .3), 0.4); shot("dashboard_mid")
    d.swipe(W // 2, int(H * .8), W // 2, int(H * .3), 0.4); shot("dashboard_bottom")

def purchase_ledger():
    home(); tab("Purchases"); shot("purchases_full")
    tap("Pay supplier", name="pay_supplier_btn"); shot("pay_supplier_dialog"); back()
    tap("Cancel purchase", name="cancel_purchase_btn"); shot("cancel_purchase_dialog"); d.press("back"); time.sleep(1)

def reports():
    home(); tab("Reports"); shot("reports_top")
    W, H = d.window_size()
    for i in range(3):
        d.swipe(W // 2, int(H * .75), W // 2, int(H * .3), 0.4); shot(f"reports_{i}")
    home(); tap("Settings and backup"); tap("Export reports", True, name="open_export"); shot("export")
    find("Create Excel file and share"); shot("export_buttons")

def settings():
    home(); tap("Settings and backup"); shot("settings_appearance")
    switch("Larger text", "right", "larger_text"); shot("larger_text_on"); switch("Larger text", "right", "larger_off")
    find("Back up and share"); shot("backup_section")
    switch("Protect the backup file", "left", "pw_toggle"); shot("pw_on")
    tap("Back up and share", name="backup_btn"); shot("pw_dialog"); d.press("back"); time.sleep(1); hidekb()
    find("Back up every day"); shot("auto_backup")
    switch("Back up every day", "right", "auto_toggle"); shot("auto_on"); relaunch(); home(); tap("Settings and backup")
    find("Restore from a backup file"); shot("restore_section")
    find("Change PIN", True); shot("app_lock")
    find("About"); shot("about")

def switch(label, side, name):
    """Tap the checkbox (left of its text) or the switch (right edge) that belongs to a label."""
    e = find(label, True); x, y = center(e); W, H = d.window_size()
    x = max(40, e.info["bounds"]["left"] - 55) if side == "left" else W - 130
    shot(name, {"tap": [x, y], "bounds": e.info["bounds"], "label": label}); d.click(x, y); time.sleep(1.2)

def dayclose_only():
    relaunch(); home()
    W, H = d.window_size(); d.swipe(W // 2, int(H * .75), W // 2, int(H * .45), 0.5); time.sleep(1.5)
    tap("Day close"); shot("dayclose_screen")
    for i in range(3):
        d.swipe(W - 15, int(H * .80), W - 15, int(H * .35), 0.4); time.sleep(1); shot(f"dayclose_scroll{i}")

def main():
    global d
    d = u2.connect(); d.implicitly_wait(3)
    try:
        for i, fn in enumerate([setup, stock, purchases, accounts, partners, sales, dayclose_only]):
            chapter(f"{i:02d}_{fn.__name__}", fn)
    finally:
        json.dump(LOG, open(f"{OUT}/log.json", "w"), indent=1)
main()
