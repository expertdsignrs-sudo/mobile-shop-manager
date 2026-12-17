/* IMEI helpers. Runs in the browser and in Node (tests). No network access. */
(function (root) {
  function clean(s) { return String(s || "").replace(/[\s-]/g, ""); }
  function luhnSum(digits) {
    var sum = 0, dbl = true; // digits exclude the check digit; the rightmost of them is doubled
    for (var i = digits.length - 1; i >= 0; i--) {
      var d = digits.charCodeAt(i) - 48;
      if (dbl) { d *= 2; if (d > 9) d -= 9; }
      sum += d; dbl = !dbl;
    }
    return sum;
  }
  function checkDigit(first14) { return (10 - (luhnSum(first14) % 10)) % 10; }
  function analyse(input) {
    var s = clean(input);
    if (!/^\d*$/.test(s)) return { ok: false, error: "Use digits only. Dial *#06# on the phone to see its IMEI." };
    if (s.length === 14) return { ok: false, partial: true, checkDigit: checkDigit(s), error: "That is 14 digits. The 15th digit would be " + checkDigit(s) + "." };
    if (s.length !== 15) return { ok: false, error: "An IMEI has 15 digits. You typed " + s.length + "." };
    var expected = checkDigit(s.slice(0, 14));
    var actual = s.charCodeAt(14) - 48;
    return { ok: expected === actual, imei: s, tac: s.slice(0, 8), serial: s.slice(8, 14), check: actual, expected: expected,
      error: expected === actual ? "" : "The last digit should be " + expected + " for these first 14 digits, so this IMEI has a typing mistake or is not genuine." };
  }
  var api = { clean: clean, checkDigit: checkDigit, analyse: analyse };
  if (typeof module !== "undefined" && module.exports) module.exports = api; else root.Imei = api;
})(typeof self !== "undefined" ? self : this);
