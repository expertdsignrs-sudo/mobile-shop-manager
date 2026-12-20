/* Pakistan salaried-individual income tax rules. EDIT THIS FILE to add or update a tax year; the calculator and its tests read only this data.
   Each slab: from (exclusive lower bound), to (inclusive upper bound, null = no limit), fixed (tax on income up to "from"), rate (on the part above "from").
   A new year needs: label, slabs, surcharge (null or {over, rate}), verified (date a person checked the figures), sources[], assumptions[]. */
(function (root) {
  var R = {
    defaultYear: '2027',
    years: {
      '2027': {
        label: 'Tax year 2027 (1 July 2026 to 30 June 2027)',
        short: 'Tax year 2027',
        verified: '2026-12-19',
        slabs: [
          { from: 0, to: 600000, fixed: 0, rate: 0 },
          { from: 600000, to: 1200000, fixed: 0, rate: 0.01 },
          { from: 1200000, to: 2200000, fixed: 6000, rate: 0.11 },
          { from: 2200000, to: 3200000, fixed: 116000, rate: 0.20 },
          { from: 3200000, to: 4100000, fixed: 316000, rate: 0.25 },
          { from: 4100000, to: 5600000, fixed: 541000, rate: 0.29 },
          { from: 5600000, to: 7000000, fixed: 976000, rate: 0.32 },
          { from: 7000000, to: null, fixed: 1424000, rate: 0.35 }
        ],
        surcharge: null,
        sources: [
          { name: 'FBR Circular No. 2 of 2026-27 (8 September 2026), amendments made by the Finance Act 2026', url: 'https://download1.fbr.gov.pk/Docs/202698139527880CircularNo.2of2026-27.pdf' },
          { name: 'Finance Act 2026 (FBR)', url: 'https://download1.fbr.gov.pk/Docs/20266291261044366FinanceAct2026.pdf' }
        ],
        assumptions: [
          'Salary is more than 75% of your total taxable income, so the salaried slabs apply.',
          'The amount you enter is your taxable salary. Exempt allowances are not removed for you.',
          'No tax credits or reductions are applied (for example for teachers and researchers, senior citizens, disability, zakat, donations or pension contributions).',
          'No surcharge. The 9% surcharge on salaried individuals was withdrawn by the Finance Act 2026, as stated in the FBR circular above.',
          'This is an estimate. Your employer\'s payroll deduction and your final return can differ.'
        ]
      }
    }
  };
  root.KXTaxRules = R;
  if (typeof module !== 'undefined' && module.exports) module.exports = R;
})(typeof window !== 'undefined' ? window : globalThis);
