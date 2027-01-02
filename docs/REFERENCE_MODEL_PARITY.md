# Reference model parity

Последнее обновление: 2027-01-02

## 1. Назначение и зафиксированный источник

Этот документ отделяет параметры и формулы, которые должны оставаться совместимыми с исходной математической моделью, от систем, которые были намеренно переработаны для полноценной игры.

**Pinned reference:** `Jaroslav-89/AutomotiveTycoonMathematicalModel` commit `fbab5fd0707ba4cb573ff11b1a3005f37b82be22` (prototype 0.8.0, commit message: `docs: record expanded management matrix results`).

Основные источники:
- `simulation-core/.../SimulationModels.kt` — `MarketSegment`, `StrategyProfile`, `SimulationConfig`;
- `simulation-core/.../MarketEconomy.kt` — affordability, income preference, model age and specialization;
- `simulation-core/.../BrandEconomy.kt` — initial and evolving brand signals;
- `simulation-core/.../SimulationEngine.kt` — initialization, quarterly market and settlement order.

Parity tests in the game repository pin the shared initial-state contract to these values. They do **not** claim that both complete quarter engines or their 10-year outcomes are equivalent.

## 2. Initial strategy calibration

Values below are transcribed from the pinned prototype's `StrategyProfile`. Player capacity is based on 6,500 units/quarter.

| Profile | Focus | Price multiplier | Quality | Production cost ratio | Capacity multiplier |
|---|---|---:|---:|---:|---:|
| MASS_MARKET | ECONOMY | 0.88 | 0.62 | 0.89 | 1.35 |
| FAMILY | FAMILY | 0.98 | 0.76 | 0.92 | 1.00 |
| SUV | SUV | 1.02 | 0.72 | 0.94 | 0.95 |
| SPORT | SPORT | 1.22 | 0.88 | 0.98 | 0.55 |
| PREMIUM | PREMIUM | 1.28 | 0.92 | 1.00 | 0.58 |
| NICHE | SPORT | 1.38 | 0.95 | 0.91 | 0.30 |

The required formulas are:

`listPrice = referencePrice × priceMultiplier`

`unitProductionCost = listPrice × productionCostRatio`

The game previously used `referencePrice × productionCostRatio` for the unit cost. This was inconsistent with the prototype, which calculates production cash cost as:

`actualProduction × company.price × effectiveCostRatio × inputCostIndex`

The player and all four starting AI products now derive unit cost from their actual initial offer price. Money is rounded once to the currency's minor unit using half-up rounding.

### Why this mattered

The MASS_MARKET example makes the direction clear:

| Value | Prototype-compatible | Previous game value |
|---|---:|---:|
| Reference price | $20,000 | $20,000 |
| List price (0.88) | $17,600 | $17,600 |
| Production cost (0.89 × list price) | $15,664 | $17,800 |
| Unit gross contribution before overhead | +$1,936 | −$200 |

The previous formula could make the cheapest strategy structurally loss-making before overhead and distort cross-profile comparisons. The same issue was inverted for PREMIUM and NICHE, where cost was understated relative to the prototype's formula.

## 3. Initial market calibration

The prototype stores the following initial segment parameters. The game uses whole buyer budgets and normalized price sensitivity.

| Segment | Reference price | Initial buyers / quarter | Budget multiplier | Buyer budget | Raw prototype price elasticity | Game normalized sensitivity |
|---|---:|---:|---:|---:|---:|---:|
| ECONOMY | $20,000 | 30,000 | 1.00 | $20,000 | 1.75 | 0.875 |
| FAMILY | $31,000 | 25,000 | 1.06 | $32,860 | 1.45 | 0.725 |
| SUV | $38,000 | 20,000 | 1.10 | $41,800 | 1.20 | 0.600 |
| SPORT | $56,000 | 10,000 | 1.22 | $68,320 | 1.00 | 0.500 |
| PREMIUM | $72,000 | 15,000 | 1.30 | $93,600 | 0.70 | 0.350 |

Initial preference weights are 0.30 / 0.25 / 0.20 / 0.10 / 0.15. Starting potential buyer counts are therefore 30k / 25k / 20k / 10k / 15k, with a total quarterly pool of 100k.

The prototype formula is:

`affordability = 1 / (1 + exp(4 × rawElasticity × (offerPrice / buyerBudget − 1)))`

The game stores `priceSensitivity = rawElasticity / 2` so it fits the normalized 0..1 domain. The game formula must therefore multiply the stored value by **8**, not 4:

`affordability = 1 / (1 + exp(8 × priceSensitivity × (offerPrice / buyerBudget − 1)))`

The previous game formula used `4 × priceSensitivity`, making all segments half as elastic as the prototype. `ReferenceMarketMathParityTest` verifies the reconstructed curve over five segment elasticities and eight offer-price/budget ratios, including the clamp at 0.08..1.0.

## 4. Other shared initial formulas

The following starting values are also checked by `ReferenceModelCalibrationTest`:

- player starting cash: USD 250m by default;
- player capacity: 6,500 × strategy capacity multiplier, subject to the 900-unit minimum;
- player brand awareness: 0.52;
- initial reputation: `0.48 + quality × 0.22`;
- initial satisfaction: `0.50 + quality × 0.20`;
- loyalty in the selected segment: `0.15 + awareness × 0.10`;
- loyalty in other segments: `0.03 + awareness × 0.04`.

The base fixed-overhead formula also retains the prototype's `5.8m + capacity × 165` structure and segment fixed-overhead multipliers for a single owned line in manual mode.

## 5. Known structural differences — do not hide them in a parity score

| Area | Pinned prototype | Current game | Treatment |
|---|---|---|---|
| Initial world size | Default 10 companies; 9 seeded/randomized AI firms | 1 player + 4 deterministic AI firms | Intentional product-scope difference; matched results must align or disclose the competitor count and roster. |
| AI management | Directors with randomized traits; forecast, inventory, price, refresh and pivot policies | Deterministic price/output policy through the shared game order validator | Not formula-parity; future AI vertical. |
| Capacity | Abstract fixed company capacity | Factories, lines, construction and contract manufacturing | Game extension; compare only when active capacity and fixed costs are matched. |
| Demand pool | Separate buyer-pool sine cycle, segment budgets and event multipliers | Persisted segment buyer counts, evolving preferences and bounded quarter surprise | Different market-state evolution. |
| Economic cycles | Seeded continuous phase cycles for market size, purchasing power, input costs and preferences | Discrete EXPANSION/PEAK/CONTRACTION/TROUGH transition with mean-reverting targets | Different stochastic processes; same seed does not imply paired outcomes. |
| Price and inventory | Automatic adaptive price, target inventory, forecast-driven production | Player-approved price/output orders, inventory and cash/capacity constraints | Different decision contracts. |
| Production cost learning | Segment specialization improves quality and reduces effective cost | Fixed unit production cost; learning curve not yet modeled | Intentional missing mechanic / future AI and operations work. |
| Model lifecycle | Automatic facelift/full-generation refresh, with reserve checks | Explicit player development project, R&D budget/tranches and launch | Game design evolution, not a bug to copy back. |
| Accounting | Prototype subtracts full quarter production cash cost and inventory/storage/obsolescence charges directly in operating profit and updates cash from that simplified profit | Game uses weighted-average inventory book value, COGS on units sold, non-cash obsolescence write-down and separately reconciled cash flow | Deliberate accounting correction. Compare normalized cash/inventory ledgers, not operating profit alone. |
| Financing and ownership | Prototype has no durable loan contracts, production assets or group ownership | Game adds factories, contractors, loans, R&D projects and Room saves | Game-only systems; isolate or disable them in common-core scenarios. |
| Entry and black-swan events | Entrants, temporary events and supply disruption | No equivalent event/entry framework in the current game resolver | Not matched yet. |

The reference uses a different random generator and consumes random values in a different order from the game's persisted SplitMix64 stream. The same integer seed is **not** a paired random scenario. A statistical comparison must compare distributions over a seed set and align exogenous inputs, not expect quarter-by-quarter equality.

## 6. Matched comparison protocol

Before claiming a full engine comparison:

1. Pin both repository commits in the report. The game baseline commit and prototype commit must not float with branch heads.
2. Match the player profile, initial cash, initial price, quality, cost ratio, capacity, initial buyer pool, segment budgets and initial brand metrics.
3. Disable or neutralize systems that exist in only one engine: entrants/events/automatic refresh/AI director choices in the prototype; factory construction/contracts/R&D/loans in the game.
4. Align competitor count, target segments, capacity, initial cash and offer values. If an engine cannot express the same setup, mark that scenario as *not matched* instead of silently comparing totals.
5. Compare unit-level economics first (price, unit cost, fixed overhead, affordability curve, sales allocation). Then compare quarter ledgers (production cash cost, COGS, inventory movement, storage/write-down, operating profit and cash flow).
6. Run multiple seeds. Report medians/ranges and causes of variation; do not treat a prototype bankruptcy rate as a game balance target.
7. Only tune coefficients after a discrepancy is traced to a specific formula or an intentional design change.

## 7. Implemented parity corrections

- [x] Initial player and AI product production cost now uses actual list price × production-cost ratio, rounded once to minor currency units.
- [x] Game affordability calculation reconstructs raw prototype elasticity from normalized sensitivity with the factor of 8.
- [x] Tests lock all six starting strategy profiles, the five segment calibration rows, initial buyer budgets/counts/preferences, initial player brand signals and the reference affordability curve.
- [x] PR #24 extracts offer attractiveness into a shared pure helper and checks the pinned reference formula across six profiles, eight price/reference ratios (including both price-fit clamp boundaries) and five model ages using reference-aligned brand signals.
- [x] A two-offer ECONOMY allocation fixture checks that the game's largest-remainder shares agree with normalized reference attractiveness proportions within one buyer per offer.
- [ ] Run matched multi-year outcomes after a complete common initial-company/competitor fixture is available.
- [ ] Add scenario controls for comparable macro shocks and competitor decisions, or a separately versioned adapter around both runners.


## 8. Post-correction 10-year game baseline

[Android CI #164 SUCCESS](https://github.com/Jaroslav-89/AutomotiveTycoon/actions/runs/53222792570) passed 158 unit tests, compiled the androidTest source and assembled the debug APK.

**Условия:** USD, стартовый капитал $5 млрд, manual management, без маркетинга и Market Research, заказ выпуска 40% доступной мощности, 40 кварталов. Revenue и operating profit — накопленные показатели игрока; closing cash включает стартовый капитал; market share — доля в последнем квартале.

| Profile / segment | Seed | Revenue (USD bn) | Cumulative operating profit (USD m) | Closing cash (USD bn) | Final share |
|---|---:|---:|---:|---:|---:|
| MASS_MARKET / ECONOMY | 9001 | 2.471 | -69.518 | 4.930 | 39.19% |
| MASS_MARKET / ECONOMY | 9002 | 2.471 | -43.815 | 4.956 | 29.09% |
| FAMILY / FAMILY | 9003 | 3.160 | -117.778 | 4.882 | 28.05% |
| FAMILY / FAMILY | 9004 | 3.160 | -105.977 | 4.894 | 27.02% |
| SUV / SUV | 9005 | 3.829 | -211.568 | 4.788 | 33.59% |
| SUV / SUV | 9006 | 3.829 | -181.691 | 4.818 | 26.13% |
| SPORT / SPORT | 9007 | 3.908 | -358.093 | 4.642 | 15.60% |
| SPORT / SPORT | 9008 | 3.908 | -393.729 | 4.606 | 19.30% |
| PREMIUM / PREMIUM | 9009 | 5.559 | -571.277 | 4.429 | 17.57% |
| PREMIUM / PREMIUM | 9010 | 5.559 | -600.379 | 4.400 | 21.00% |
| NICHE / SPORT | 9011 | 2.411 | -166.045 | 4.834 | 9.90% |
| NICHE / SPORT | 9012 | 2.411 | -192.199 | 4.808 | 14.78% |

В этой контролируемой конфигурации cumulative operating profit отрицательна у всех шести профилей. Это не доказывает убыточность стратегий при иных решениях: 40% загрузки не было sweep по загрузке/цене/маркетингу, а factory expansion, multi-product portfolio, R&D и loans не активировались.

**Default-capital stress:** MASS_MARKET / ECONOMY, seed 8401, стартовый капитал $250 млн, manual/no marketing/no research/40% capacity. Компания остаётся ACTIVE все 40 кварталов; closing cash — $179,393,087.50 (примерно $179.4 млн).

The same integer seeds are used as the earlier game regression matrix, but they are not paired against the prototype because the two engines use different PRNG streams and consume random values in different orders. These figures are the corrected game baseline, not prototype outcomes.

All six profiles have negative cumulative operating profit at 40% utilization. The stress case using the default $250m capital remains active through 40 quarters. This is a reason to run capacity utilization (40/60/80/100%) and break-even sweeps, not to change strategy cost ratios again. Do not treat 40% output as an optimum or as evidence that the profiles are universally unprofitable.

## 9. Capacity utilization follow-up (Draft PR #22)

The corrected 40%-capacity ten-year matrix showed negative cumulative operating profit across all six profiles, but one utilization point is not enough to judge strategic viability. Draft PR #22 adds a 24-scenario sweep across six strategy profiles and requested utilization targets of 40%, 60%, 80% and 100% over 40 quarters.

This is a game-engine diagnostic, not a direct prototype comparison. It retains four deterministic AI competitors, the game's market-cycle and PRNG behavior, physical capacity and inventory/COGS accounting. Each row emits actual production utilization, sales, inventory, production cash spend, COGS, fixed costs, storage, obsolescence, operating profit, closing cash and a static-volume break-even average realized price. The price threshold holds realized sales volume constant and therefore must not be interpreted as a prediction for a changed list price.

Validation: [Android CI #165 SUCCESS](https://github.com/Jaroslav-89/AutomotiveTycoon/actions/runs/53224325062), code commit `c8d9416e050726975e31c310d4056489d7238445`.


### 9.1. Observed result

The 24 ten-year runs showed these cumulative operating-profit trends (USD millions):

| Profile | 40% | 60% | 80% | 100% |
|---|---:|---:|---:|---:|
| MASS_MARKET | -69.518 | +26.184 | +121.887 | +217.589 |
| FAMILY | -117.778 | -39.217 | +39.344 | +117.905 |
| SUV | -211.568 | -167.337 | -123.106 | -79.165 |
| SPORT | -358.093 | -371.003 | -383.912 | -396.822 |
| PREMIUM | -571.277 | -657.832 | -744.387 | -830.942 |
| NICHE | -166.045 | -89.902 | -13.758 | +62.385 |

This supports a first separation between fixed-cost absorption and unit contribution: Mass Market, Family, SUV and Niche improve with volume; Sport and Premium become more loss-making as volume rises. At the same time, a higher list price may reduce affordability and sold volume, so use the next price sweep to assess price/volume trade-offs rather than directly applying the static break-even threshold.


## 10. Price sensitivity follow-up (Draft PR #23)

The capacity sweep separated positive and negative unit contribution but could not show the full price/volume response. The first price pass (90–110% price at 80% output, CI #166 SUCCESS) showed that all produced output sold at every price, leaving sales volume and share unchanged; allocated demand did fall. The revised 30-run / 40-quarter matrix uses all six profiles, five price levels (100%, 120%, 140%, 160%, 200%) and 100% requested production capacity to test where high prices begin to reduce realized sales.

The first pass quantified the demand-allocation response at 80% output:

| Profile | Demand allocation change (100% → 110% price) | Demand at 110% | Output / sales | Profit at 100% price (USD m) | Profit at 110% price (USD m) |
|---|---:|---:|---:|---:|---:|
| MASS_MARKET | -13.9% | 364,866 | 280,800 | +121.887 | +616.095 |
| FAMILY | -13.1% | 305,185 | 208,000 | +39.344 | +671.248 |
| SUV | -12.3% | 256,236 | 197,600 | -123.106 | +642.792 |
| SPORT | -16.5% | 216,840 | 114,400 | -383.912 | +397.668 |
| PREMIUM | -10.5% | 267,088 | 120,640 | -744.387 | +367.431 |
| NICHE | -21.9% | 170,450 | 62,400 | -13.758 | +468.469 |

These are 40-quarter totals at 80% requested production from the first-pass CI #166. At 110% price the allocated demand still exceeded player production for every profile, and every produced unit sold. The profit improvement therefore comes from higher realized price on the same sold volume; it is not evidence that a 10% price increase maximizes long-run demand-adjusted profit.

The simulation recalculates the adjusted list price from the original initial price in every quarter, retains four AI competitors and the game's own market cycle/PRNG, and records player-allocated demand, unserved allocated demand, sales fill rate, output/sales, peak inventory and inventory unit-quarters, production cash spend, COGS, operating costs, operating profit, final share and cash. It does not change unit-cost ratios or other initial calibration values.

This is not prototype parity; it is a game-only price/volume experiment to distinguish a pricing issue from the unit-cost/input-cost issue.

The revised 30-scenario sweep passed [Android CI #168 SUCCESS](https://github.com/Jaroslav-89/AutomotiveTycoon/actions/runs/53226069299) on code commit `57c34a5e2df0db4ce00e5c0d77f205640b31a6bd`. At 140% list price, five strategy profiles (MASS_MARKET, FAMILY, SUV, SPORT and NICHE) produce more vehicles than they sell and end the 40-quarter horizon with stock; PREMIUM still sells all 150,800 produced units because allocated demand is 178,799. At 160% and 200%, all six profiles finish with stock. At 200%, player-allocated demand and realized unit sales are lower than at the original price for all six profiles. Assertion commit `73d82af7eaedff0791717ed1c1b0b4c7b25536b2` failed CI #169 because the original shared inventory threshold was incorrectly set at 140%; the corrected threshold is 160% in code commit `cff0ce8a7aa3242532a1facac1743bcc29e81eb9`, which passed [CI #170 SUCCESS](https://github.com/Jaroslav-89/AutomotiveTycoon/actions/runs/53227470739).

Interpret operating profit together with inventory book value and closing cash. Production cash is paid before vehicles are sold; unsold inventory is not all recognized as COGS in the same period, though storage and obsolescence costs are expensed. A five-level fixed-price diagnostic cannot identify a dynamic optimal price. Next step: matched prototype/game scenarios with explicit alignment of competitor roster, AI, cycles, inventory accounting and COGS.

## 11. Offer-attractiveness formula parity (Draft PR #24)

The offer score in the prototype `SimulationEngine.calculateSegmentShares` is:

`priceFit × qualityFit × brandFit × modelAgeFit × specialistFit`.

The game previously computed the same factors inline inside `QuarterResolutionEngine`. PR #24 extracts this calculation as `QuarterEconomyMath.offerAttractiveness` and makes the runtime resolver call that helper, so the exact production formula is covered by a reference-oriented unit test.

The test covers:
- all six starting profiles (NICHE targets SPORT);
- eight offer/reference-price ratios: 0.40, 0.70, 0.85, 1.00, 1.15, 1.30, 1.60 and 2.50. The 0.40 and 2.50 cases explicitly exercise both `priceFit` clamp boundaries;
- five model ages: 0, 12, 36, 72 and 100 quarters;
- all fixture brands use the pinned prototype's initial-brand equations with awareness 0.52, rather than the game's intentionally different default AI brand seeds.

**Scope limits:** the prototype's specialization factor is `1 + 0.12 × maturity`; at zero specialization experience, maturity is zero and the factor is exactly 1.0. The game has not ported the learning-by-doing experience state, so this test establishes parity only at zero experience. It does not assert long-run quality/cost learning parity.

A separate two-offer ECONOMY fixture compares within-segment allocations with normalized attractiveness. The prototype independently truncates each company's share, while the game uses deterministic largest-remainder allocation and allocates every buyer. The game allocation is therefore checked within one buyer per offer, not for exact integer equality.

This is formula-level validation only. It does not align the complete AI roster, market state evolution, macro cycles, random streams, accounting or multi-year outcomes. Those remain the matched comparison task in the roadmap. CI #175 failed at Kotlin compilation because the extracted helper could not access the resolver's former private `Money.toMajorUnits()` extension. The conversion is now a shared helper in `QuarterEconomyMath` (commits `0ba3af3` and `077230f`). The corrected code commit `077230fea1e752366a70d3ee5f00a65171bff847` passed [CI #177 SUCCESS](https://github.com/Jaroslav-89/AutomotiveTycoon/actions/runs/53230838500): both parity tests, `testDebugUnitTest`, `compileDebugAndroidTestKotlin` and `assembleDebug`.


## 17. Matched-engine comparison matrix and first Q1 fixture

| Dimension | Pinned prototype | Game at PR #24 head | Classification / treatment |
|---|---|---|---|
| Initial roster | Default 10 firms: player + 9 randomized AI firms; rotating profiles supply multiple companies per segment. | Player + 4 fixed AI templates: ECONOMY, FAMILY, SUV and PREMIUM; no SPORT AI. | Initialization/design difference; Q1 fixture filters to player + one MASS_MARKET AI. |
| Segment taxonomy | ECONOMY, FAMILY, SUV, SPORT, PREMIUM. | Same five identities. | Matched. |
| Profile calibration | Six profiles: MASS 0.88 / q0.62 / cost0.89; FAMILY 0.98 / q0.76 / cost0.92; SUV 1.02 / q0.72 / cost0.94; SPORT 1.22 / q0.88 / cost0.98; PREMIUM 1.28 / q0.92 / cost1.00; NICHE 1.38 / q0.95 / cost0.91. | Same profile price/quality/cost ratios; only four profiles appear in initial AI templates. | Shared initial player formulas; AI roster differs. |
| Reference prices | USD 20k / 31k / 38k / 56k / 72k. | Same. | Matched. |
| Player brand | Awareness 0.52; reputation 0.48 + quality×0.22; satisfaction 0.50 + quality×0.20; focus/non-focus loyalty 0.15 + awareness×0.10 / 0.03 + awareness×0.04. | Same. | Matched. |
| AI brands | Random awareness 0.34–0.70 then reference BrandEconomy.initial formula. | Awareness 0.31/0.345/0.38/0.415; reputation 0.43 + quality×0.18; satisfaction 0.45 + quality×0.16; fixed loyalty seeds. | Initialization difference; fixture normalizes both selected brands. |
| Capacity | 6,500 × profile capacity × player scale 1.0 / randomized AI scale 0.86–1.14; minimum 900. | Player 6,500 × profile capacity; AI additionally uses template factors 0.68/0.72/0.76/0.62; represented as factory lines. | Initialization/asset difference. |
| Starting cash | Player USD 250m; AI USD 145m + random USD 0–95m. | Player USD 250m; AI fixed USD 115m/135m/155m/175m. | Initialization difference. |
| Buyer pool/budgets | 100k split 30k/25k/20k/10k/15k; budgets USD 20k/32.86k/41.8k/68.32k/93.6k; elasticities 1.75/1.45/1.20/1.00/0.70. | Same initial buyers, budgets, preference and sensitivity = raw elasticity / 2. | Matched initial conditions. Fixture uses 3k ECONOMY buyers intentionally to create stock; not default. |
| Macro cycles | Four seeded continuous phase cycles for buyer pool, purchasing power, input costs and preference; plus market events. | Discrete EXPANSION/PEAK/CONTRACTION/TROUGH, bounded purchasing power/input costs and normalized preference; no equivalent event system. | Macro formula/design difference; fixture supplies fixed market. |
| Demand allocation | Affordability logistic then attractiveness-weighted floating shares; per-company integer truncation. | Same affordability/offer score at zero learning, plus bounded demand surprise and largest-remainder allocation. | Shared formulas, different rounding/random shock; fixture sets multiplier 1.0 and accepts one-buyer rounding. |
| AI policy | Forecast-based production, inventory/price adaptation, research, randomized directors/traits, refresh/pivot, entrants and bankruptcy. | Deterministic current-state policy, roughly 75% capacity target and limited price response; no AI marketing/research/R&D/loans. | AI difference; explicit competitor plan bypasses policy for the fixture. |
| Brands/offer scores | Price × quality × brand × age × specialization learning. | Same formula with specialization factor 1.0 (learning state not ported). | Formula parity only at zero specialization. |
| Production cost | Actual price × profile ratio × learning modifier × director operations modifier × input-cost index. | Actual price × profile ratio, input-cost index and production-source multiplier. | Common base plus missing learning/director factors and game-only contractors. |
| Production/inventory | Forecast planned production; disruptions may constrain actual output; inventory is a unit count. | Explicit approved orders; capacity/cash constraints; weighted-average inventory book value. | Shared production-before-sales order, different decision contract and accounting. |
| Revenue/COGS | Revenue = units sold × actual price; full current-quarter production cash cost enters operating profit; no weighted-average COGS. | Revenue = sold × price; full production cash paid; COGS only on sold units; unsold cost capitalized in inventory. | Accounting difference. |
| Fixed/other costs | Base 5.8m + capacity×165, segment overhead and director finance multiplier; marketing/research; storage 0.8%, obsolescence 0.4%, events/refresh costs. | Base 5.8m + active line fixed cost and segment overhead; optional marketing/research/R&D/loan costs; storage 0.8%, write-down 0.4%. | Shared cost skeleton; director, AI, event and financing differences. |
| Operating profit/cash | Revenue minus full production cash cost, fixed, marketing/research, storage, obsolescence, event disruption and refresh; cash += this simplified profit. | Operating profit uses COGS; net cash flow uses full production cash spend and excludes non-cash write-down. | Accounting mismatch; never compare operating profit to net cash flow. |
| Random source/order | Kotlin Random(seed) local to run; used during macro init, AI init and quarter price/forecast/macro/event/entry/pivot. | Persisted SplitMix64 randomState; used by market transition, segment demand surprises and project risks. | Random/exogenous difference. Same integer seed is not paired randomness. |

### 17.1. Controlled Q1 setup

PR #25 adds internal MatchedQuarterResolutionInputs and QuarterResolutionEngine.resolveWithMatchedInputs. Normal resolve() delegates to the same settlement path with no overrides; it therefore preserves market evolution, random draws and AI policy.

Fixture: player + one MASS_MARKET AI, two ECONOMY offers, both brands normalized to pinned initial equations; 3,000 potential buyers; USD 20,000 average budget; elasticity 1.75 / game sensitivity 0.875; input cost index 1.0; demand multiplier 1.0; price USD 17,600, quality 0.62 and cost ratio 0.89; capacity 8,775 per company; opening cash USD 250m / USD 180m; fixed list prices and 1,800 output per company; no marketing, research, R&D, contracts or loans. The reference-side test adapter sets neutral operational/financial director traits (0.5) so cost and overhead multipliers are 1.0. The lower buyer pool creates unsold stock so COGS and production cash spend diverge.

The test checks offer scores, reference affordability, share allocation within one buyer, sales, revenue, inventory book value/write-down, COGS, operating profit, net cash flow and unchanged randomState. It emits MATCHED_Q1, MATCHED_Q1_PLAYER and MATCHED_Q1_COMPETITOR lines.

**Boundary:** this is not yet direct execution of the pinned prototype. SimulationEngine.run(config) creates all state internally, accepts no external market/orders/company snapshot, and years=1 loops four turns. A direct Q1 numeric comparison requires a reference-side adapter or extraction at a new explicit reference commit. Until then, the current stage proves formula compatibility and game-side ledger reconciliation only.

### 17.2. Difference classification

| Difference | Class | Treatment |
|---|---|---|
| AI roster, capacity scaling, AI brand seeds and AI cash | Initialization | Normalize/record; do not tune costs. |
| Adaptive reference AI vs fixed-order game AI | AI policy | Bypass with explicit Q1 plans; test policies separately. |
| Continuous reference cycles vs discrete game cycle | Formula / intentional design | Hold post-planning market constant. |
| PRNG algorithm and consumption order | Random/exogenous | Fix explicit market/shocks; never pair by seed. |
| Per-company truncation vs largest remainder | Allocation | Allow at most one buyer difference. |
| Full production expense vs weighted-average COGS | Accounting | Keep prototype-style contribution, game operating profit and game net cash flow separate. |
| Missing specialization learning / director production-cost effect | Intentional incomplete port | Q1 sets learning to zero; defer long-run parity until modeled or excluded. |

Only when identical canonical inputs actually enter both pipelines should the experiment expand to Q4/Q40 and multiple scenarios.


### 17.3. Verified game-side Q1 ledger (CI #179)

The following diagnostics came from the game resolver test; all amounts are USD.

| Metric | Player | Competitor |
|---|---:|---:|
| Offer attractiveness | 1.1591179069781818 | 1.1591179069781818 |
| Allocated demand | 1,047 | 1,048 |
| Produced / sold | 1,800 / 1,047 | 1,800 / 1,048 |
| Closing inventory | 753 | 752 |
| Revenue | 18,427,200 | 18,444,800 |
| Production cash cost | 28,195,200 | 28,195,200 |
| COGS | 16,400,208 | 16,415,872 |
| Closing inventory book value | 11,747,812.03 | 11,732,210.69 |
| Fixed operating cost | 6,523,087.50 | 6,523,087.50 |
| Operating profit | -4,637,635.41 | -4,635,511.43 |
| Net cash flow | -16,385,447.44 | -16,367,722.12 |

Affordability is 0.6984652160 and market demand is 2,095. Reference per-company truncation gives 1,047 to each supplier and leaves one buyer unallocated; game largest-remainder gives the final buyer to the competitor. Both systems therefore produce the same offer score and differ by one buyer in sales/revenue.

### 17.4. Capacity and liquidity normalization

The first Q1 test run retained a smaller fixed AI-template capacity and its default opening cash. The refined fixture explicitly resets both companies to 8,775 capacity, player cash to USD 250m and competitor cash to USD 180m (inside the prototype AI initial range USD 145m–240m). Both production lines use fixed cost capacity × 165. A reference adapter can use these exact values and neutral director traits (operational/financial discipline 0.5) to make cost and overhead multipliers 1.0. No economic coefficient was changed.

A separate branch is being built in the mathematical-model repository from the pinned commit. It extracts the pinned offer-score equation to a pure MarketEconomy helper and provides a test-only adapter around pinned MarketEconomy, BrandEconomy and DirectorEconomy functions. This keeps the original pinned snapshot untouched. It is not the full production quarter loop; label it as a pure-stage fixture adapter and preserve that limitation.


### 17.5. Verified reference-stage Q1 ledger (CI #146)

The companion reference adapter was built on the pinned model SHA. The score helper is the exact extracted formula used by the production SimulationEngine path; the test adapter composes pinned `MarketEconomy`, `BrandEconomy` and `DirectorEconomy` functions with explicit state and exogenous inputs.

| Per-company reference result | Value |
|---|---:|
| Offer attractiveness | 1.1591179069781818 |
| Affordability | 0.6984652160025387 |
| Market demand | 2,095 |
| Independently truncated allocation | 1,047 |
| Unallocated remainder | 1 buyer |
| Production / sales / closing inventory | 1,800 / 1,047 / 753 |
| Revenue | USD 18,427,200 |
| Production cash cost | USD 28,195,200 |
| Unit production cost | USD 15,664 |
| Fixed overhead | USD 6,523,087.50 |
| Storage | USD 94,359.936 |
| Obsolescence | USD 47,179.968 |
| Prototype-style operating result | -USD 16,432,627.404 |
| Simplified cash change | -USD 16,432,627.404 |

Both suppliers have identical inputs, so both reference rows are identical. Reference Q1 diagnostics are visible in [CI #144](https://github.com/Jaroslav-89/AutomotiveTycoonMathematicalModel/actions/runs/53236893458); exact accounting assertions and full workflow passed in [CI #146](https://github.com/Jaroslav-89/AutomotiveTycoonMathematicalModel/actions/runs/53237394951) on code SHA `fff9a602f2168e93fd7304e4a73238a755e4dd13`.

### 17.6. Accounting bridge and remaining explicit differences

- Game independent formulas agree with the reference stage for offer attractiveness, affordability and fixed/variable production cost in this zero-learning/neutral-director case.
- Reference truncation gives 1,047/1,047 and leaves one buyer unallocated; game largest-remainder gives 1,047/1,048. This is an allocation rounding difference, not a demand or attractiveness formula mismatch.
- On the player: full production cost less COGS is USD 11,794,992, i.e. cost of the 753 unsold vehicles. Therefore game COGS operating profit (-USD 4.63763541m) is USD 11.794992m above the prototype-style full-production-expense result (-USD 16.43262741m).
- Game write-down is non-cash: game net cash flow (-USD 16.38544744m) is USD 47,179.97 above the prototype simplified cash movement (-USD 16.432627404m), equal to the inventory obsolescence write-down after rounding.
- Fixture-level marketing/research inputs are zero to isolate the shared product/demand/settlement core. The full reference runner has recurring marketing and AI research costs; do not hide that management/default-accounting difference.
- The reference-stage adapter is not full SimulationEngine.run(). Macro cycles/events, random stream, forecast/AI decisions, price response, refresh/pivot, entry/exit and the complete production-runner orchestration remain outside scope.

The next horizon stage should add Q4/Q40 with explicit inventory/brand/age progression and separate demand/supply scenarios. Keep learning, refresh and default marketing/research as isolated differences. Do not tune coefficients to reconcile unlike accounting semantics.


## 18. Player-first game-only mechanics: parity boundary

The next player-first workstreams intentionally add systems the pinned reference runner does not model: licensing/partnerships, facility assignment and lifecycle, suppliers/components, staged engineering/platforms, motorsport, equity/ownership, corporate groups and M&A.

These systems are not parity defects. They must be modeled as explicit game-domain systems with cash/time/ownership/obligation/report contracts. Do not add arbitrary multipliers to shared market formulas to represent them. Where a system genuinely affects a shared reference formula (for example, brand awareness or product quality), isolate the causal bridge and test it separately.

Keep the reference commit pinned; compare only the shared common core under matched inputs; report game-only cash flows, inventories, assets, debt/equity and delayed effects separately; keep prototype accounting, game COGS operating profit and cash flow distinct; do not treat equal integer seeds as paired random streams. Player-first branch and integration boundaries: docs/PARALLEL_DEVELOPMENT_PLAN.md.
