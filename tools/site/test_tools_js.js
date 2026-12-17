// Run: node tools/site/test_tools_js.js
const assert = require("assert"); const I = require("../../knowlixa-site/tools/imei.js"); const M = require("../../knowlixa-site/tools/margin.js");
// 490154203237518 is the standard Luhn IMEI example (check digit 8)
assert.strictEqual(I.analyse("490154203237518").ok, true);
assert.strictEqual(I.analyse("49-015420 3237518").ok, true);
assert.strictEqual(I.analyse("490154203237519").ok, false);
assert.strictEqual(I.analyse("490154203237519").expected, 8);
assert.strictEqual(I.analyse("49015420323751").checkDigit, 8);
assert.strictEqual(I.analyse("1234").ok, false);
assert.ok(/digits only/.test(I.analyse("49015420323751a").error));
assert.strictEqual(I.analyse("490154203237518").tac, "49015420");
assert.strictEqual(I.analyse("").ok, false);
let p = M.profit("100000", "2,000", "115000", 50);
assert.strictEqual(p.totalCost, 102000); assert.strictEqual(p.profit, 13000);
assert.strictEqual(Math.round(p.marginPct * 100) / 100, 11.3); assert.strictEqual(Math.round(p.markupPct * 100) / 100, 12.75);
assert.strictEqual(p.partnerShare, 6500); assert.strictEqual(p.yourShare, 6500);
assert.strictEqual(M.profit("100", "", "90").profit, -10); assert.strictEqual(M.profit("100", "", "90").yourShare, -10);
assert.strictEqual(M.profit("x", "", "90").ok, false); assert.strictEqual(M.profit(1, 0, 2, 150).ok, false);
assert.strictEqual(M.priceFor(80, 0, 20).price, 100); assert.strictEqual(M.priceFor(80, 0, 100).ok, false);
console.log("js tests passed: 20 assertions");
