# Economic Model Migration

## 1. Purpose and reference snapshot

This document describes how the existing economic prototype is used as the reference for the full game.

Reference repository:
- [AutomotiveTycoonMathematicalModel](https://github.com/Jaroslav-89/AutomotiveTycoonMathematicalModel)
- Reference branch: `feature/management-era-diagnostics`
- Reference commit: `fbab5fd0707ba4cb573ff11b1a3005f37b82be22`
- Related open Draft PR: [#6 — management-era diagnostics](https://github.com/Jaroslav-89/AutomotiveTycoonMathematicalModel/pull/6)

The reference commit is an explicit snapshot of the prototype, not a dependency that this app can call at runtime. The two repositories are separate projects, and the mathematical-model PR is still open and stacked on earlier prototype work.

The goal is to preserve tested economic behaviour while adapting the model to a persistent, player-driven, one-quarter-at-a-time game.

## 2. What already exists in the prototype

### 2.1 Domain and simulation data

`simulation-core/.../SimulationModels.kt` contains:
- five buyer segments: ECONOMY, FAMILY, SUV, SPORT and PREMIUM;
- strategy profiles MASS_MARKET, FAMILY, SUV, SPORT, PREMIUM and NICHE;
- market-research levels with forecast-accuracy effects and quarterly costs;
- market events;
- simulation configuration and quarter/company/segment result snapshots.

Several economic parameters are embedded in enum entries, such as initial demand weight, reference price, buyer-budget multiplier, fixed-overhead multiplier, development-cost multiplier, income sensitivity, price elasticity and model obsolescence. In the game, identifiers and tuning definitions should be separated so balance data can evolve without changing identity semantics.

### 2.2 Reusable deterministic formulas

The following source files contain useful formula-level logic:

| Prototype source | Responsibility | Planned game destination |
|---|---|---|
| `MarketEconomy.kt` | Affordability, income sensitivity, model-age appeal and learning-by-doing | `domain/economy/market` and product-economy policies |
| `BrandEconomy.kt` | Awareness, reputation, satisfaction, segment loyalty and brand appeal | `domain/systems/brand` |
| `ManagementEconomy.kt` | Director traits/archetypes, management effects and slow market regimes | `domain/systems/management` and `domain/economy/macro` |
| `SimulationModels.kt` | Segment and strategy parameters plus report value objects | Domain identifiers, tuning definitions and report DTOs |

These formulas should be ported with focused tests and provenance comments. They should not be copied as one large block into UI or ViewModel code.

### 2.3 Current engine limitation

`SimulationEngine.run(config)` creates a seeded `Random`, local market-cycle variables, a private mutable `CompanyState`, active market events and local company collections. It then executes `repeat(config.years * 4)` and returns the completed history.

The existing engine does not expose a serializable world state or a public one-quarter transition. A caller cannot pause after a quarter, save every hidden local variable and resume the same simulation by passing a new state. It is therefore a research runner, not yet the runtime API required by the game.

## 3. Mapping prototype concepts to game concepts

| Existing prototype concept | New game representation | Status |
|---|---|---|
| `MarketSegment` | `MarketSegment` identity plus separate segment tuning definitions | Identity added; tuning table not yet ported |
| `StrategyProfile` | Starting business/positioning configuration and company strategy | Initial profile identifiers added; full configuration not yet ported |
| `CompanyState` | `Company` plus separate product, production, inventory, management and finance aggregates | Partial: Company and VehicleModel exist; production, management and finance aggregates are not yet implemented |
| `BrandState` | `Brand` | Initial brand model added |
| `DirectorTraits` / `DirectorArchetype` | Director aggregate assigned to a company | Not yet implemented |
| Market cycles and active events | Persisted macro state, cycle phases, active events and deterministic random state | Partial macro state added; phases/events not yet modelled in full |
| `MarketResearchLevel` | Player research policy and estimated information quality | Initial levels, forecast accuracy and nominal cost baseline added to QuarterOrders |
| `CompanyQuarterResult` / `QuarterSnapshot` | Player-facing `QuarterReport`, competitor summaries and event journal | Not yet implemented |
| Final simulation result | Save state plus persistent history of quarter reports | Not yet implemented |

The new `Company` and `Brand` are deliberately separate. Customer recognition and loyalty belong to the brand, while cash, debt and legal ownership belong to the company.

The `NICHE` profile deserves special treatment: in the prototype it focuses on SPORT but has a distinct price, quality, capacity and production-cost configuration. It must not be collapsed into the SPORT profile merely because both target the same segment.

## 4. Units, money and precision

The prototype uses floating-point numeric values for prices, cash, revenue, expenses and costs. The new domain uses `Money` backed by integer minor units and an explicit `CurrencyCode`.

Rules for migration:
1. Do not copy prototype `Double` money values directly into UI state or persistent game state.
2. Define the prototype's base monetary unit explicitly at the adapter boundary.
3. Convert to `Money` with a documented rounding rule at the smallest supported currency unit.
4. Keep `Double` for dimensionless indices, probabilities, normalized traits and continuous economic coefficients where appropriate.
5. For financial calculations that combine multiple line items, perform exact money operations and round only at explicitly defined boundaries.
6. Currency conversion must be an explicit FX operation; amounts in different currencies cannot be added or compared directly.

The initial domain currently supports USD, EUR, GBP and JPY as currency identifiers. This is not yet a full multi-currency accounting system.

## 5. Preserve information limits and quarterly causality

The current prototype deliberately separates forecasts from realized market conditions:
- companies form forecasts and production plans using previous observations;
- macroeconomic changes and unexpected events update the real market after the plan is formed;
- buyers are then allocated among actual available offers;
- production, inventory, sales, costs, cash and solvency are resolved;
- brand state and strategic decisions are advanced as part of the quarter.

This sequencing is essential. The AI must not see the current quarter's surprise event before making its plan. Paid market research narrows forecast error; it does not reveal the future or guarantee the actual market outcome.

The game engine will make these stages explicit and test their ordering. The exact final sequence must preserve the causal dependencies of the reference model, even if implementation details are reorganized.

## 6. Target runtime contract

The game needs an immutable, externally visible transition:

```kotlin
fun advanceQuarter(
    state: GameState,
    orders: QuarterOrders
): QuarterResolution
```

The transition must not depend on Android APIs, wall-clock time, network state or hidden mutable singleton data.

`QuarterResolution` will contain the next state, report, events and validation/diagnostic information. Confirmed player orders and deterministic random state must be sufficient to reproduce the same quarter result.

The new engine must preserve all state that the current prototype keeps in local variables, including:
- company-level financial and operating state;
- inventory, model age and refresh history;
- segment specialization experience;
- loss streaks and strategy/focus state;
- brand awareness, reputation, satisfaction and per-segment loyalty;
- macro-cycle phases and periods;
- active market event type, severity and remaining duration;
- deterministic random-generator state or independent reproducible sub-seeds;
- previous-quarter market observations used by forecasts.

This is why the first domain types are only a foundation. The transition API should not be implemented until the required persistent state has been identified and represented.

## 7. Randomness and reproducibility

The prototype creates a seeded Kotlin `Random` inside the full simulation run. The game must persist enough random state to continue after app closure.

Preferred direction:
- define a small domain-level deterministic random source with an explicit state;
- derive independent sub-streams or sub-seeds for macro events, AI decisions and demand noise;
- persist the current random state in `GameState`;
- add tests proving that the same state and orders produce identical next state and report;
- avoid allowing a new random call in one subsystem to silently change unrelated results in another subsystem.

Do not use the device's current time or non-seeded platform randomness inside economic calculations.

## 8. Transfer sequence

1. **Freeze reference scenarios.** Select a compact set of seeds and strategy/research/director combinations from the prototype. Save expected quarter and long-run metrics as test fixtures.
2. **Port pure formulas.** Transfer market, brand and director formula functions with direct unit tests and documented unit conventions.
3. **Expand persistent domain state.** Add product, production, inventory, director, active-event and market-history aggregates as their requirements become concrete.
4. **Build the quarterly transition.** Extract the current order of operations into explicit, testable stages; persist all inputs required to resume.
5. **Compare outcomes.** For equivalent initial conditions and orders, compare the new engine with the reference implementation. Differences must be explained by intentional feature changes, not hidden drift.
6. **Connect the UI.** Expose only validated commands and player-facing report values through the application layer.
7. **Retire prototype-only structures.** Batch runners, CSV aggregation and experimental diagnostics remain development tools unless the game has a concrete runtime reason to reuse them.

## 9. New game systems not supplied by the prototype

The existing prototype is not a complete tycoon game. The following systems need new models and causal rules:
- multiple independently managed vehicle models and product platforms;
- variable-duration engineering projects and R&D portfolios;
- owned factories, production lines, contract manufacturing and supply agreements;
- supplier relationships, component shortages and purchase commitments;
- term loans, repayment schedules, collateral and covenants;
- equity issuance, voting and dividend rights;
- subsidiaries, groups, acquisitions, distressed-asset auctions and IP ownership/licensing;
- motorsport teams, facilities, staff, sponsorship and delayed brand/technology effects.

These systems must be designed as part of the game domain, then integrated with the preserved market and brand logic. They should not be simulated through arbitrary cash bonuses or disconnected counters.


## 10. Product and player-order contract

The commercial `VehicleModel` remains a compact product-offer aggregate: brand, segment, list price, unit cost, quality, inventory and lifecycle status/age. It is deliberately separate from factory assets and engineering projects.

The game now supplies several systems that the original prototype did not model directly:
- Draft PR #16 adds owned factories, production lines, construction/expansion and temporary contract-manufacturing capacity. The quarter resolver spends cash against real capacity sources and reports owned vs contracted production.
- Draft PR #17 adds `VehicleDevelopmentProject`, variable FAST/STANDARD/ECONOMICAL durations, risk profiles, quarterly R&D installments and an explicit launch action that adds the finished model to the commercial portfolio.
- Draft PR #18 adds dynamic bank offers, fixed-rate loan contracts, quarterly principal amortization, interest expense and full early repayment.

Engineering stages, prototype testing, shared platforms, modular components, supplier commitments, logistics, payroll, warranty/reliability and detailed product-generation lifecycle are still absent. These should be added as causal domain systems rather than arbitrary counters or direct cash bonuses.

`QuarterOrders` is a partial player plan. Product-level price and desired output are attached to a `ProductId`; marketing budgets are attached to a `BrandId`; market research is selected through the current forecast-accuracy tiers. Validation ensures that the player cannot submit orders for another company's products or brands.

Production targets are requests, not realized output. The engine applies actual owned/contracted capacity and production cash constraints before calculating sales. Likewise, a list price is a planned offer, not guaranteed realized revenue: buyer affordability, demand, availability and competitors determine sales.

The research tier currently carries the prototype's forecast-accuracy and nominal quarterly cost baseline, but the game Market Research feature does not yet expose probability forecasts or alter information visibility. This remains a separate upcoming vertical.

## 11. Текущая regression baseline игровой версии (2027-01-02)

В ветке `feature/multi-year-balance` добавлен `LongRunEconomicScenarioTest` (`app/src/test/java/com/jaroapps/automotivetycoon/feature/quarter/domain/model/LongRunEconomicScenarioTest.kt`). Его первая матрица:
- шесть профилей: MASS_MARKET/ECONOMY, FAMILY/FAMILY, SUV/SUV, SPORT/SPORT, PREMIUM/PREMIUM и NICHE/SPORT;
- два фиксированных seed на профиль, 40 кварталов (10 игровых лет) на сценарий;
- ручной режим без директора, маркетинга и Market Research; целевой выпуск — 40% доступной мощности;
- диагностический стартовый капитал 5 млрд major units используется для анализа десятилетней динамики без раннего обрыва сценариев из-за стартовой ликвидности;
- отдельный MASS_MARKET/ECONOMY стресс-сценарий с дефолтным капиталом 250 млн и seed 8401 проверяет детерминированную границу платежеспособности.

Для каждого квартала проверяются арифметика operating profit и net cash flow, opening/closing cash reconciliation, производство/мощность/продажи, остатки, доли всех компаний и нормализация предпочтений рынка. Повторный запуск тех же параметров сравнивает полную историю отчётов и GameState, а не только итоговый cash.

Эта матрица — regression harness текущего game resolver, а не окончательная калибровка. В ней нет управляемого инвестирования в заводы, нескольких продуктов, активного R&D и выданных кредитов; будущие сценарии должны добавить эти механики. Не переносить непосредственно в игру банкротства и прибыльность из prototype matrix: у research runner и game resolver разные state contracts, стартовые условия и экономические подсистемы. Сопоставление допустимо после подготовки matched input scenarios против pinned reference commit `fbab5fd0707ba4cb573ff11b1a3005f37b82be22` (AutomotiveTycoonMathematicalModel, CI #124).

CI [#157 SUCCESS](https://github.com/Jaroslav-89/AutomotiveTycoon/actions/runs/53220687962) подтвердил тестовую матрицу. В `app/build.gradle.kts` включён вывод `standardOut`/`standardError`; [CI #158 SUCCESS](https://github.com/Jaroslav-89/AutomotiveTycoon/actions/runs/53221322710) подтвердил настройку. Оба запуска прошли `testDebugUnitTest`, `compileDebugAndroidTestKotlin` и `assembleDebug`.

**Historical pre-correction baseline from PR #20.** These figures were generated before the production-cost and affordability fixes in `feature/reference-model-parity`. Keep them only as a historical comparison; rerun the matrix before drawing current balance conclusions.

Контролируемый baseline, 40 кварталов, USD, стартовый капитал 5 млрд, manual, без marketing/Market Research, production order 40% мощности (суммы накоплены за 40 кварталов; final share — доля в последнем квартале):

| Profile / segment | Seed | Revenue (USD bn) | Cumulative operating profit (USD m) | Closing cash (USD bn) | Final player share |
|---|---:|---:|---:|---:|---:|
| MASS_MARKET / ECONOMY | 9001 | 2.471 | -380.378 | 4.620 | 36.51% |
| MASS_MARKET / ECONOMY | 9002 | 2.471 | -351.169 | 4.649 | 32.01% |
| FAMILY / FAMILY | 9003 | 3.160 | -179.052 | 4.821 | 28.14% |
| FAMILY / FAMILY | 9004 | 3.160 | -167.009 | 4.833 | 27.87% |
| SUV / SUV | 9005 | 3.829 | -138.215 | 4.862 | 30.17% |
| SUV / SUV | 9006 | 3.829 | -108.923 | 4.891 | 26.85% |
| SPORT / SPORT | 9007 | 3.908 | 351.267 | 5.351 | 17.53% |
| SPORT / SPORT | 9008 | 3.908 | 322.057 | 5.322 | 18.86% |
| PREMIUM / PREMIUM | 9009 | 5.559 | 682.642 | 5.683 | 18.31% |
| PREMIUM / PREMIUM | 9010 | 5.559 | 659.906 | 5.660 | 19.70% |
| NICHE / SPORT | 9011 | 2.411 | 455.957 | 5.456 | 10.39% |
| NICHE / SPORT | 9012 | 2.411 | 437.005 | 5.437 | 12.46% |

В двух seed каждого профиля накопленная operating profit была отрицательна в MASS_MARKET/FAMILY/SUV и положительна в SPORT/PREMIUM/NICHE. Это **pre-correction** наблюдение: оно использовало ошибочную формулу unit cost и больше не является текущим балансировочным результатом. См. section 13 для исправленной матрицы.

При default capital 250 млн, MASS_MARKET/ECONOMY, seed 8401, тот же pre-correction сценарий банкротился в Q31. После исправления формул компания остаётся ACTIVE все 40 кварталов; текущий результат записан в section 13.


## 12. Reference-model parity audit and formula corrections (Draft PR #21)

Pinned reference commit: `fbab5fd0707ba4cb573ff11b1a3005f37b82be22`.

The audit found and fixes two formula translation differences:
1. Prototype unit production cost is `actual offer price × productionCostRatio`. The game initialized cost from segment reference price. The fixed factory now derives player and starting AI cost from their actual `listPrice`, rounding once at the currency minor-unit boundary. In MASS_MARKET this changes unit cost from $17,800 to $15,664 for a $17,600 list price.
2. Prototype affordability uses exponent `4 × raw priceElasticity × (offerPrice / buyerBudget − 1)`. The game stores `priceSensitivity = raw elasticity / 2`; its equivalent coefficient is therefore `8 × priceSensitivity`. The old coefficient 4 reduced sensitivity to half the pinned prototype.

Golden tests now pin all six profile parameter sets, all five starting market segments, initial brand values, player/AI list-price/cost relationships and the affordability response curve. See `docs/REFERENCE_MODEL_PARITY.md` for detailed source files and known structural differences.

The previous section's ten-year numeric results are explicitly pre-correction. They remain useful as a record of what CI #158 tested, but they must not be used to judge strategy balance after PR #21. A fresh matrix on the corrected branch is required.

The audit also identifies intentional non-parity: company count and AI roster, deterministic AI policy, market-cycle process, auto refresh/learning, entry/events, physical factories/contracts, and the difference between cash production spending and inventory/COGS accounting. These need aligned scenario adapters and ledger normalization before comparing long-run totals.

## 13. Corrected game baseline after reference parity fixes (CI #164)

[CI #164 SUCCESS](https://github.com/Jaroslav-89/AutomotiveTycoon/actions/runs/53222792570) checked code commit `6f82eb47bbca152a387ca958dced5b00b517eaee`: 158 unit tests passed, including all parity and long-run scenario tests; androidTest source compiled and debug APK assembled.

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

Compared with the pre-correction results in section 11, the corrected cost basis removes the artificial profitability of SPORT/PREMIUM/NICHE that arose because production cost was calculated from segment reference price rather than actual list price. All profiles are negative at the chosen 40% utilization; this points to an operating-scale / price / fixed-overhead question, not an instruction to reintroduce the old cost formula.

The default-capital stress case is no longer bankrupt by year ten: the company stays active after 40 quarters with about $179.4m closing cash. Next experiments must vary utilization and price, calculate break-even contribution, and decompose fixed costs, storage and obsolescence.

## 14. Capacity utilization and static break-even diagnostics (Draft PR #22)

The follow-up scenario test expands the corrected 40% baseline into a 24-run matrix: six strategy profiles × target production levels of 40%, 60%, 80% and 100%, each over 40 quarters with one fixed seed per profile. All runs keep the same USD 5bn diagnostic capital, manual/no marketing/no Market Research/no R&D/no new assets assumptions; the current AI roster, market cycle and quarter settlement remain active.

The structured log separates:
- requested versus realized capacity utilization;
- cumulative production versus sales and ending inventory/book value;
- revenue and production cash spend;
- COGS, fixed operating costs, storage and obsolescence;
- cumulative operating profit and closing cash.

The reported static-volume break-even realized unit price is `ceil(cumulative recognized operating costs / cumulative units sold)` in minor currency units. It answers: “What average realized price would have covered these same recognized costs at this exact sales volume?” It does **not** answer what would happen after changing list price, because affordability, demand, competitive allocation and sales volume would also change. A separate price sensitivity sweep is still required.

Validation: [Android CI #165 SUCCESS](https://github.com/Jaroslav-89/AutomotiveTycoon/actions/runs/53224325062), code commit `c8d9416e050726975e31c310d4056489d7238445`; tests, androidTest compilation and APK assembly passed.


### 14.1. Results and interpretation

| Profile | 40% | 60% | 80% | 100% |
|---|---:|---:|---:|---:|
| MASS_MARKET | -$69.518m | +$26.184m | +$121.887m | +$217.589m |
| FAMILY | -$117.778m | -$39.217m | +$39.344m | +$117.905m |
| SUV | -$211.568m | -$167.337m | -$123.106m | -$79.165m |
| SPORT | -$358.093m | -$371.003m | -$383.912m | -$396.822m |
| PREMIUM | -$571.277m | -$657.832m | -$744.387m | -$830.942m |
| NICHE | -$166.045m | -$89.902m | -$13.758m | +$62.385m |

All scenarios fully utilized the requested production level and sold all cumulative output by quarter 40; closing inventory was zero. SUV/100% registered temporary storage and obsolescence charges during the run, which were included in operating costs. The pattern distinguishes positive contribution (Mass, Family, SUV, Niche) from negative contribution at current price under the realized input-cost trajectory (Sport, Premium). Increased output amortizes fixed costs for the first group but increases losses for Sport/Premium. The SUV segment needs a modestly higher realized average price or lower costs; the Sport/Premium gap is materially larger.

The static-volume break-even threshold at 100% utilization was $16,980.09 (Mass; current $17,600), $29,926.52 (Family; current $30,380), $39,080.51 (SUV; current $38,760), $71,094.99 (Sport; current $68,320), $97,670.23 (Premium; current $92,160), and $76,480.20 (Niche; current $77,280). These thresholds hold realized unit volume fixed and are not forecasts of price elasticity or new-market equilibrium.

Next experiment: at 80% requested utilization, vary list price by −10%, −5%, 0%, +5%, and +10% and measure demand, sold volume, inventory and profit over the same 40-quarter horizon. Do not alter source cost ratios until this response is measured.


## 15. Price sensitivity and demand trade-off experiment (Draft PR #23)

The first pass tested 90%, 95%, 100%, 105% and 110% prices at 80% requested production and passed CI #166. It established that player-allocated demand fell as prices rose, but every produced unit still sold at all five prices, so the realized sales volume and market share were pinned by the supply constraint. This is not sufficient to estimate price elasticity of realized sales.

The revised matrix uses 100%, 120%, 140%, 160% and 200% of initial list price, requests 100% of active capacity, and runs all six profiles for 40 quarters (30 scenarios). Every quarter derives the planned offer from the original starting price to prevent compounding.

First-pass quantitative results (all at 80% requested output):

| Profile | Demand allocation change (100% → 110% price) | Demand at 110% | Output / sales | Profit at 100% price (USD m) | Profit at 110% price (USD m) |
|---|---:|---:|---:|---:|---:|
| MASS_MARKET | -13.9% | 364,866 | 280,800 | +121.887 | +616.095 |
| FAMILY | -13.1% | 305,185 | 208,000 | +39.344 | +671.248 |
| SUV | -12.3% | 256,236 | 197,600 | -123.106 | +642.792 |
| SPORT | -16.5% | 216,840 | 114,400 | -383.912 | +397.668 |
| PREMIUM | -10.5% | 267,088 | 120,640 | -744.387 | +367.431 |
| NICHE | -21.9% | 170,450 | 62,400 | -13.758 | +468.469 |

These are 40-quarter totals at 80% requested production from the first-pass CI #166. At 110% price the allocated demand still exceeded player production for every profile, and every produced unit sold. The profit improvement therefore comes from higher realized price on the same sold volume; it is not evidence that a 10% price increase maximizes long-run demand-adjusted profit.

The revised experiment records player-allocated demand, unserved allocated demand, sales fill rate, output/sales, actual utilization, peak inventory, inventory unit-quarters, ending inventory/book value, revenue, production cash spend, COGS, fixed/storage/obsolescence costs, operating profit, final market share, static-volume break-even price and closing cash. It keeps manual management, USD 5bn diagnostic capital, no marketing/Market Research/R&D and no new assets.

This test is intentionally distinct from the static break-even calculation in section 14: a higher price can raise revenue per sold vehicle while lowering affordability, total market demand and the player's competitive sales allocation. Likewise, a lower price can increase demand but reduce contribution per vehicle and create production/inventory pressure. Only the new resolver results can show the net effect.

First-pass CI #166 SUCCESS on code commit `f1669cbb1290342617e70d66e3fc0fdef4b01e26`. CI #167 was a cancelled intermediate push after the 100–200% input guard was fixed. The revised sweep passed [Android CI #168 SUCCESS](https://github.com/Jaroslav-89/AutomotiveTycoon/actions/runs/53226069299) on code commit `57c34a5e2df0db4ce00e5c0d77f205640b31a6bd`. Assertion commit `73d82af7eaedff0791717ed1c1b0b4c7b25536b2` failed [CI #169](https://github.com/Jaroslav-89/AutomotiveTycoon/actions/runs/53226972498) because it expected PREMIUM to have stock at 140%, when all 150,800 produced units still sold. The corrected 160% threshold is in code commit `cff0ce8a7aa3242532a1facac1743bcc29e81eb9`; [CI #170 SUCCESS](https://github.com/Jaroslav-89/AutomotiveTycoon/actions/runs/53227470739) passed the price sensitivity test, `testDebugUnitTest`, `compileDebugAndroidTestKotlin` and `assembleDebug`.

**Исправленная матрица — результаты CI #168 (40 кварталов, USD 5 млрд стартового капитала).** Спрос и продажи указаны суммарно за горизонт; прибыль — cumulative operating profit, USD млн. Последние два столбца относятся к сценарию с ценой 200%.

| Profile | Allocated demand, 100% → 200% | Sold, 100% → 200% | Operating profit at 100 / 120 / 140 / 160 / 200% (USD m) | Closing inventory at 200% | Closing cash at 200% (USD bn) |
|---|---:|---:|---:|---:|---:|
| MASS_MARKET | 424,025 → 45,318 | 351,000 → 45,318 | +217.6 / +1,086.5 / +829.1 / +150.7 / -551.4 | 294,010 | 0.037 |
| FAMILY | 351,412 → 46,918 | 260,000 → 46,918 | +117.9 / +1,653.1 / +1,734.6 / +1,142.0 / -141.5 | 180,567 | 0.081 |
| SUV | 292,266 → 50,762 | 247,000 → 50,762 | -79.2 / +1,356.8 / +1,605.9 / +1,217.3 / +176.0 | 147,291 | 0.083 |
| SPORT | 259,784 → 36,903 | 143,000 → 36,903 | -396.8 / +1,555.7 / +1,851.4 / +585.6 / +621.5 | 87,208 | 0.085 |
| PREMIUM | 298,303 → 64,363 | 150,800 → 64,363 | -830.9 / +1,902.0 / +4,543.5 / +5,784.6 / +3,557.7 | 86,437 | 0.774 |
| NICHE | 218,154 → 38,235 | 78,000 → 38,235 | +62.4 / +1,268.0 / +1,807.2 / +1,034.2 / +2,214.7 | 39,765 | 4.476 |

At 140%, five fixed-seed profiles (MASS_MARKET, FAMILY, SUV, SPORT and NICHE) sell fewer units than they produce and finish with inventory; PREMIUM still sells all 150,800 produced units because allocated demand is 178,799. At 160% and 200%, all six profiles sell fewer units than they produce and finish with inventory. At 200%, player-allocated demand has fallen sharply; all that allocated demand is served (sales fill rate = 1), but sales are far below output. The unserved allocated demand metric measures allocated demand left unserved, not unsold production.

**Interpretation limit:** operating profit alone is not a pricing objective. Production cash is spent when vehicles are made, while the cost of unsold vehicles remains in inventory book value and is not all recognized as COGS yet; storage and obsolescence are expensed. This is why high-price scenarios can show substantial operating profit while carrying large stocks and much weaker closing cash. For example, MASS_MARKET at 200% ends with 294,010 vehicles and only about $37m cash from the $5bn diagnostic opening balance. The five-point fixed-price sweep is a diagnostic, not an optimal-price search or a recommendation to raise prices.

The sweep confirms that higher prices reduce allocated demand and realized sales. Five profiles build stock at 140%, while PREMIUM joins them at 160%; at 200% all six hold significant unsold stock. These cases expose substantial cash pressure in several profiles. Do not interpret the highest observed operating profit as an optimal price: this is a five-point fixed-price experiment, inventory remains capitalized until sold or written down, and the next step is a matched, accounting-normalized reference comparison.

## 16. Offer-attractiveness formula parity (Draft PR #24)

PR #24 extracts the runtime offer score from `QuarterResolutionEngine` into `QuarterEconomyMath.offerAttractiveness` and adds a comparison against the pinned prototype's `calculateSegmentShares` score. The test spans all six strategy profiles, eight price/reference ratios (`0.40`, `0.70`, `0.85`, `1.00`, `1.15`, `1.30`, `1.60`, `2.50`, including both price-fit clamp boundaries) and five model ages (`0`, `12`, `36`, `72`, `100` quarters). Brand awareness/reputation/satisfaction/loyalty are normalized to the prototype's initial-brand formulas in the test fixture, so the comparison isolates the scoring equation from default AI-brand initialization differences.

The prototype also applies specialization maturity. The current game has not persisted that learning state; the formula test therefore fixes specialization experience at zero, where the prototype multiplier is 1.0. Segment allocation is compared by share proportions with a one-buyer tolerance because the prototype truncates each supplier share independently while the game allocates integer remainders deterministically.

No economic coefficients, AI policy, market-cycle logic, production or accounting rules change in this task. This is formula-level coverage, not a multi-year engine parity claim. CI #175 failed at Kotlin compilation because the extracted helper could not see the former private `Money.toMajorUnits()` extension in the resolver. The extension has been moved to shared `QuarterEconomyMath` (commits `0ba3af3` and `077230f`). Corrected code commit `077230fea1e752366a70d3ee5f00a65171bff847` passed [CI #177 SUCCESS](https://github.com/Jaroslav-89/AutomotiveTycoon/actions/runs/53230838500), including the parity tests, all unit tests, androidTest compilation and debug APK assembly. No economic coefficient changes were made.


## Controlled matched-quarter fixture

The initial shared-input fixture is narrow: MASS_MARKET / ECONOMY, player plus one MASS_MARKET competitor, USD, two equal-price offers, reference-aligned brand signals, 3,000 ECONOMY potential buyers, USD 20,000 buyer budget, raw elasticity 1.75, input-cost index 1.0 and demand multiplier 1.0. Both companies have 8,775 capacity, opening cash USD 250m / USD 180m and receive fixed 1,800-unit production orders. Factory line fixed costs are normalized to capacity × 165 so both companies share the same fixed-cost basis. Explicit competitor orders isolate the common offer/demand/settlement path from the game's AI policy.

The internal test seam is MatchedQuarterResolutionInputs plus QuarterResolutionEngine.resolveWithMatchedInputs. It requires the complete post-planning market, all five segment multipliers and a plan for each active competitor. Ordinary resolve() still uses normal advanceMarket, demand surprises and AiCompetitorManagementPolicy.

The pinned prototype cannot consume this same fixture. SimulationEngine.run(config) creates companies, market and Random locally; it accepts no world snapshot, per-company orders or external market state. A one-year run resolves four turns. This PR therefore verifies common formulas and the game's full ledger, not direct engine-output parity. A reference-side adapter is a prerequisite.

Report three accounting views in parallel: prototype-style revenue less full production cash cost and expenses; game operating profit using COGS; and game net cash flow using production cash spend while excluding non-cash write-down. Reconcile differences through inventory carrying value rather than changing unit cost ratios or overhead coefficients.


The refined game fixture passed Android CI #179 SUCCESS on code SHA e257973abe9e7f8ee786c87f48467de67dc52cb0. It records demand 2,095; allocation 1,047/1,048; player production cash spend USD 28.1952m versus COGS USD 16.400208m. Do not equate game operating profit (-USD 4.63763541m) with game net cash flow (-USD 16.38544744m).


## Verified matched Q1: game and reference-stage adapter

Game CI #180 SUCCESS on code SHA `173b9d843052cabab2cdcae5000a98c588eace3d`; reference CI #146 SUCCESS on code SHA `fff9a602f2168e93fd7304e4a73238a755e4dd13`. Reference CI #144 SUCCESS on `6cc886a...` published the Q1 diagnostic lines.

| Metric (USD per player company) | Reference pure-stage adapter | Game fixture |
|---|---:|---:|
| Offer score | 1.1591179069781818 | 1.1591179069781818 |
| Affordability | 0.6984652160025387 | 0.6984652160025387 |
| Market demand | 2,095 | 2,095 |
| Allocated demand | 1,047 | 1,047 |
| Produced / sold / ending units | 1,800 / 1,047 / 753 | 1,800 / 1,047 / 753 |
| Revenue | 18,427,200 | 18,427,200 |
| Production cash cost | 28,195,200 | 28,195,200 |
| Fixed overhead | 6,523,087.50 | 6,523,087.50 |
| Storage | 94,359.936 | 94,359.94 |
| Obsolescence | 47,179.968 | 47,179.97 |
| Prototype-style/full-production-expense result | -16,432,627.404 | -16,432,627.41 |
| COGS-based operating profit | not part of reference accounting | -4,637,635.41 |
| Actual cash movement | -16,432,627.404 | net cash flow -16,385,447.44 |

The reference uses independent integer truncation (1,047 per company, one buyer unallocated); game largest remainder allocates 1,047/1,048. For the player, full-production-expense result agrees after currency rounding. Game COGS-based operating profit is higher by USD 11,794,992 because the 753 unsold units are capitalized rather than fully expensed. Game cash flow is higher than prototype simplified cash movement by USD 47,179.97 because inventory write-down is non-cash in the game.

Explicit override: marketing and research are zero in the matched adapter. The full prototype runner applies recurring base marketing and AI research costs; those management defaults are classified as an intentional AI/management/accounting difference, not as matched production overhead. The adapter remains test-only and does not execute the full SimulationEngine runner.


## 18. Player-first game-only systems and economic boundaries

The next player-first systems expand the game beyond the pinned mathematical prototype: facility lifecycle and model-to-line assignment; suppliers/components and logistics; licensing and joint development; staged engineering/platforms/product generations; motorsport teams/seasons/sponsorship; equity/ownership/groups/M&A; expanded director decisions and profitability/cash-runway analytics.

These are not missing prototype formulas to be copied verbatim. They are new game systems requiring explicit state, player decisions, contracts, settlement and reports. The pinned prototype remains the reference for compatible market/brand/economic equations only. Do not modify its pinned commit or tune shared coefficients to force game-only mechanics into reference parity.

For each system document cash at signing/capex, recurring commitments, operating profit vs principal/capex/inventory cash effects, timing, risks/cancellation, impacts on company/brand/market and report fields. Multi-quarter effects require deterministic multi-year tests and backward-compatible snapshot handling. Room schema changes require migrations and migration tests. Detailed branch and integration ownership: docs/PARALLEL_DEVELOPMENT_PLAN.md.
