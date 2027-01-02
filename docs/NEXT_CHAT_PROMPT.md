# Current handoff — Automotive Tycoon, 2027-01-02

## Repositories and pinned source

Game: https://github.com/Jaroslav-89/AutomotiveTycoon
Mathematical prototype: https://github.com/Jaroslav-89/AutomotiveTycoonMathematicalModel
Pinned source: `AutomotiveTycoonMathematicalModel@fbab5fd0707ba4cb573ff11b1a3005f37b82be22`.

## Game repository status

- Current work branch: `feature/ai-competitor-product-development`.
- Draft PR #28: https://github.com/Jaroslav-89/AutomotiveTycoon/pull/28 (stacked on PR #27 / `feature/ai-competitor-strategies`; no merges).
- Current feature: AI competitors autonomously select uncovered segments, open R&D projects, fund quarterly installments from a 2%-of-cash budget and auto-launch completed models.
- Initial AI R&D code SHA `cc67ab5fa41c105aed7418ec37c3c1bb4da2b989` passed all new feature tests, but CI #210 failed the old price-sensitivity regression horizon because it was no longer isolating a fixed competitor roster. The historical price-only test now explicitly freezes AI R&D via a regression-only resolver entry point; normal gameplay `resolve()` still enables AI R&D. Current code SHA: `814d6f4f92d72366a8f66bdaaa594f1484cec11f`; [Android CI #212](https://github.com/Jaroslav-89/AutomotiveTycoon/actions/runs/53242892339) is in progress.
- Intended Draft PR #28 is to be stacked on Draft PR #27 / `feature/ai-competitor-strategies`. PR #27 remains Draft and unmerged.
- Parent PR #27 profile-driven price/output/marketing/research feature passed [Android CI #197](https://github.com/Jaroslav-89/AutomotiveTycoon/actions/runs/53241311088) on SHA `7185a63b6286b3dbf28bb3cd408c0df9b72e9661`.
- AI R&D has no dedicated persisted annual/YTD budget ledger: the first stage uses a current-cash quarterly ceiling and normal settlement affordability checks. No new GameState or Room schema fields were added; competitor report JSON adds an optional R&D money field defaulting to zero.
- Matched-reference test seam intentionally suppresses AI project starts and automatic AI launch; normal gameplay only.


- Current work branch: `feature/ai-competitor-strategies`.
- Draft PR #27: https://github.com/Jaroslav-89/AutomotiveTycoon/pull/27
- Base: `feature/market-research-forecast` / Draft PR #26, base SHA `c696d057c6ba0394bb3103a1b85707203157376b`.
- Initial AI code SHA `0060e75c5546c1f9ca1ec3189e2a82887c285fa9` failed CI #195 during Kotlin compilation; the two compile errors were fixed. CI #196 on `324b96c1c5f2db17bb1c6d9ab8b9570a7462140d` found that `associate` was called on a Map instead of its entries. Corrected code SHA: `7185a63b6286b3dbf28bb3cd408c0df9b72e9661`; Android CI #197 is queued. Recheck full job and repair any failures before marking the feature validated.
- Market Research parent PR #26 passed Android CI #191 on code SHA `f1daa6a481e14f50016cf25153400039443e1ec3`. PR #26 and PR #27 remain Draft and unmerged.
- This feature adds profile-based competitor pricing, demand/inventory-driven production, marketing and Market Research, without new persistence fields or economic coefficient changes.


- Current work branch: `feature/market-research-forecast`.
- Draft PR #26: https://github.com/Jaroslav-89/AutomotiveTycoon/pull/26
- Base: `feature/matched-reference-scenarios` / Draft PR #25, base SHA `e5c7abc195299a7e37a1d85574f98998e2f35d1c`.
- Initial code SHA `9f9dfcc3c34f572eedf89f8532abd13736471324` failed CI #189 due to an invalid test expectation; the assertion now checks inventory reconciliation. Corrected code SHA `2443adc8249a1e34c6fb16b61a0a01b10ab0d662` passed [Android CI #190 SUCCESS](https://github.com/Jaroslav-89/AutomotiveTycoon/actions/runs/53239380560). Follow-up UI formatting SHA `f1daa6a481e14f50016cf25153400039443e1ec3` preserves the fractional ±27.5% range and passed [Android CI #191 SUCCESS](https://github.com/Jaroslav-89/AutomotiveTycoon/actions/runs/53239780815).
- PR #25 remains Draft and unmerged; PR #26 is Draft and unmerged. Do not merge any PR.
- This task shifts focus from calibration to gameplay: Market Research forecast uses the existing research tiers as a planning-information tool.


### Parent branch / PR #25 — matched reference Q1 history

- Branch: `feature/matched-reference-scenarios`.
- Draft PR #25: https://github.com/Jaroslav-89/AutomotiveTycoon/pull/25
- Base: `feature/reference-offer-attractiveness-parity` / PR #24, base SHA `890b9f251b50c13ef8123349b9dcaf5ded727e91`.
- Latest code-tested SHA: `173b9d843052cabab2cdcae5000a98c588eace3d`.
- [Android CI #180 SUCCESS](https://github.com/Jaroslav-89/AutomotiveTycoon/actions/runs/53237076259) passed `testDebugUnitTest`, `compileDebugAndroidTestKotlin`, `assembleDebug` and the full job.
- PR #15–#25 remain OPEN/Draft, unmerged at the last audit. `main` and `dev` remain at scaffold SHA `b609e45af32d53e500c01376e4d06ff503edeed7`. Recheck heads/status before next work.

## Matched Q1 inputs and results

Controlled inputs: player + one MASS_MARKET AI; two ECONOMY offers; price USD 17,600; quality .62; cost ratio .89; capacity 8,775 each; opening cash USD 250m / USD 180m; 3,000 buyers; average buyer budget USD 20,000; raw elasticity 1.75 / game sensitivity .875; input-cost index1.0; demand multiplier1.0; explicit production1,800 each; no marketing/research/R&D/loans/contracts; SplitMix64 draws0.

Game CI #180:
- Offer score 1.1591179069781818; affordability0.6984652160025387; demand2,095.
- Largest-remainder allocation1,047/1,048; player production/sales/inventory1,800/1,047/753.
- Player revenue USD18.4272m; production cash USD28.1952m; COGS USD16.400208m; inventory book value USD11.74781203m; fixed costs USD6.5230875m; storage USD94,359.94; obsolescence USD47,179.97.
- Game operating profit -USD4.63763541m; net cash flow -USD16.38544744m; prototype-style full-production-expense result -USD16.43262741m.

## Mathematical-model reference-side adapter

- Draft PR #11: https://github.com/Jaroslav-89/AutomotiveTycoonMathematicalModel/pull/11.
- Review branch `feature/controlled-quarter-reference-fixture`, base pinned SHA `fbab5fd0707ba4cb573ff11b1a3005f37b82be22`.
- Latest code-tested SHA `fff9a602f2168e93fd7304e4a73238a755e4dd13`; docs-only head advances separately.
- It extracts production offer score to `MarketEconomy.offerAttractiveness` unchanged and adds a test-only adapter around pinned `MarketEconomy`, `BrandEconomy` and `DirectorEconomy` pure stages.
- [CI #141 SUCCESS](https://github.com/Jaroslav-89/AutomotiveTycoonMathematicalModel/actions/runs/53236363339) validates first adapter; [CI #144 SUCCESS](https://github.com/Jaroslav-89/AutomotiveTycoonMathematicalModel/actions/runs/53236893458) exposes reference stdout; [CI #146 SUCCESS](https://github.com/Jaroslav-89/AutomotiveTycoonMathematicalModel/actions/runs/53237394951) validates strengthened exact assertions plus all matrices and debug APK on current code SHA.
- Reference result per company: offer score1.1591179069781818; affordability0.6984652160025387; market demand2,095; truncation1,047 each, one unallocated; produced/sold/inventory1,800/1,047/753; revenueUSD18.4272m; production costUSD28.1952m; fixedUSD6.5230875m; storageUSD94,359.936; obsolescenceUSD47,179.968; prototype operating result and simplified cash change -USD16.432627404m.
- Zero marketing/research are explicit fixture overrides to match the game no-spend plan, not the full prototype defaults. This adapter does not execute the private full `SimulationEngine.run()`; it bypasses AI, macro, events, refresh and random orchestration. Pinned source commit remains unchanged.

## Classification and accounting bridge

- One buyer difference: reference truncates each share independently (1047/1047, one unallocated); game largest remainder fully allocates 1047/1048.
- Game COGS operating profit is ~USD11.794992m higher than full-production-expense result because 753 unsold units remain capitalized.
- Game net cash flow is ~USD47,179.97 higher than prototype simplified cash change because game inventory write-down is non-cash.
- Same numeric seed is never treated as paired randomness. No economic coefficients changed.

## Next functional steps

1. AI Product Development is validated by Android CI #212 on code SHA `814d6f4f92d72366a8f66bdaaa594f1484cec11f`. Review PR #28 scope and preserve its Draft status.
2. Draft PR #28 is open from `feature/ai-competitor-product-development` on top of Draft PR #27. Do not merge any PR.
3. Next AI functional vertical: factory/line and contract-capacity investment decisions, using real capex/asset domain contracts, cash constraints and report visibility.
4. Then AI borrowing/financing, and longer-horizon competitor portfolio/lifecycle strategies.
5. Keep future AI policies deterministic, pre-surprise and company-scoped; no coefficient tuning under feature development.



Keep game PR #25 and PR #26 plus mathematical-model PR #11 Draft; do not merge. Report the exact code-tested SHA separately from later docs-only heads.
