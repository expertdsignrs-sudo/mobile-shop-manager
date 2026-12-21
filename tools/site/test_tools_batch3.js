// Run: node tools/site/test_tools_batch3.js
const assert = require("assert"); const C = require("../../knowlixa-site/tools/js/calc2.js"); let n = 0; const eq = (a, b, m) => { assert.deepStrictEqual(a, b, m); n++; };
let d = C.discount("1,000", 20, "", ""); eq(d.final, 800); eq(d.saved, 200); eq(d.effectivePct, 20); eq(d.afterDiscount, 800);
d = C.discount(100, 10, 10, 0); eq(d.final, 81); eq(d.effectivePct, 19); d = C.discount(1000, 10, 0, 18); eq(d.tax, 162); eq(d.final, 1062);
eq(C.discount("x", 10).ok, false); eq(C.discount(100, 101).ok, false); eq(C.discount(100, -1).ok, false); eq(C.discount(100, 10, 120).ok, false); eq(C.discount(0, 10).final, 0);
eq(C.originalFromSale(80, 20).original, 100); eq(C.originalFromSale(80, 100).ok, false); eq(C.originalFromSale("", 10).ok, false);
let b = C.bmi("metric", 70, 170); eq(b.bmi, 24.2); eq(b.category, "Normal weight"); eq(b.lowKg, 53.5); eq(b.highKg, 72);
eq(C.bmi("metric", 50, 180).category, "Underweight"); eq(C.bmi("metric", 80, 170).category, "Overweight"); eq(C.bmi("metric", 100, 170).category, "Obesity"); eq(C.bmi("metric", 70, 170).bmi, 24.2);
b = C.bmi("imperial", 154, 5, 7); eq(b.ok, true); eq(Math.round(b.bmi), 24); eq(C.bmi("metric", 5, 170).ok, false); eq(C.bmi("metric", 70, 30).ok, false); eq(C.bmi("metric", "", "").ok, false); eq(C.bmi("metric", 18.5 * 1.7 * 1.7, 170).category, "Normal weight");
let t = C.dateDiff("2024-01-31", "2024-03-01"); eq(t.totalDays, 30); eq(t.years, 0); eq(t.months, 1); eq(t.days, 1);
t = C.dateDiff("2000-02-29", "2026-02-28"); eq(t.years, 26); eq(t.months, 0); eq(t.days, 0); eq(C.dateDiff("2026-01-01", "2026-01-02").totalDays, 1);
t = C.dateDiff("2026-12-20", "2026-12-01"); eq(t.swapped, true); eq(t.totalDays, 19); eq(C.dateDiff("2026-12-14", "2026-12-21").businessDays, 5); eq(C.dateDiff("2026-12-19", "2026-12-21").businessDays, 0); eq(C.dateDiff("2026-12-14", "2026-12-14").totalDays, 0);
eq(C.dateDiff("2026-02-30", "2026-03-01").ok, false); eq(C.dateDiff("", "2026-03-01").ok, false); eq(C.dateDiff("2026-01-01", "2027-01-01").totalDays, 365); eq(C.dateDiff("2024-01-01", "2025-01-01").years, 1);
let l = C.loan(100000, 12, 12, "reducing", 0); eq(l.monthly, 8884.88); eq(l.rows.length, 12); eq(l.rows[11].balance, 0); eq(Math.abs(l.total - 106618.55) < 0.2, true);
l = C.loan(120000, 18, 12, "flat", 20000); eq(l.financed, 100000); eq(l.interest, 18000); eq(l.monthly, 9833.33); eq(l.total, 118000); eq(l.totalWithDown, 138000);
l = C.loan(1200, 0, 12, "reducing", 0); eq(l.monthly, 100); eq(l.interest, 0); eq(C.loan(0, 10, 12, "flat").ok, false); eq(C.loan(1000, 10, 0, "flat").ok, false); eq(C.loan(1000, 10, 361, "flat").ok, false); eq(C.loan(1000, 10, 12, "flat", 1000).ok, false); eq(C.loan(1000, 300, 12, "flat").ok, false);
eq(C.loan("1,000", "", 4, "reducing").monthly, 250); eq(C.fmt(1234.5), "1,234.50"); eq(C.fmt(1234.5, 0), "1,235");
console.log("batch 3 logic tests passed: " + n + " assertions");
