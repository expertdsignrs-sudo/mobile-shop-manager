/* Profit and margin maths for a phone sale. Only uses the numbers typed in. */
(function (root) {
  function num(v) { var n = parseFloat(String(v === undefined || v === null ? "" : v).replace(/,/g, "")); return isFinite(n) ? n : NaN; }
  function profit(cost, extra, price, partnerPct) {
    cost = num(cost); extra = isNaN(num(extra)) ? 0 : num(extra); price = num(price);
    partnerPct = isNaN(num(partnerPct)) ? 0 : num(partnerPct);
    if (isNaN(cost) || isNaN(price) || cost < 0 || extra < 0 || price < 0) return { ok: false, error: "Enter the cost and the selling price as numbers." };
    if (partnerPct < 0 || partnerPct > 100) return { ok: false, error: "Partner share must be between 0 and 100." };
    var total = cost + extra, p = price - total;
    return { ok: true, totalCost: total, profit: p, marginPct: price > 0 ? p / price * 100 : 0, markupPct: total > 0 ? p / total * 100 : 0,
      partnerShare: p > 0 ? p * partnerPct / 100 : 0, yourShare: p > 0 ? p * (100 - partnerPct) / 100 : p };
  }
  function priceFor(cost, extra, targetMarginPct) {
    cost = num(cost); extra = isNaN(num(extra)) ? 0 : num(extra); var m = num(targetMarginPct);
    if (isNaN(cost) || isNaN(m) || cost < 0 || extra < 0 || m < 0 || m >= 100) return { ok: false, error: "Enter the cost and a margin between 0 and 99." };
    return { ok: true, price: (cost + extra) / (1 - m / 100) };
  }
  var api = { num: num, profit: profit, priceFor: priceFor };
  if (typeof module !== "undefined" && module.exports) module.exports = api; else root.Margin = api;
})(typeof self !== "undefined" ? self : this);
