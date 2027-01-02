# Current handoff — Automotive Tycoon, 2027-01-02

## Repositories and pinned source

Game: https://github.com/Jaroslav-89/AutomotiveTycoon
Mathematical prototype: https://github.com/Jaroslav-89/AutomotiveTycoonMathematicalModel
Pinned source: AutomotiveTycoonMathematicalModel@fbab5fd0707ba4cb573ff11b1a3005f37b82be22.

## Game repository status

Current branch: feature/matched-reference-scenarios
Draft PR #25: https://github.com/Jaroslav-89/AutomotiveTycoon/pull/25
Base: feature/reference-offer-attractiveness-parity / PR #24, base SHA 890b9f251b50c13ef8123349b9dcaf5ded727e91.
Latest code-tested SHA: e257973abe9e7f8ee786c87f48467de67dc52cb0.
Android CI #179 SUCCESS: https://github.com/Jaroslav-89/AutomotiveTycoon/actions/runs/53235907337. All workflow steps completed, including testDebugUnitTest, compileDebugAndroidTestKotlin and assembleDebug. CI #178 SUCCESS tested the first cut on SHA 644a1ee63f33361464cba0a4b6be816b9f88847e. Keep the tested code SHA separate from later docs-only PR head SHA.

PR #15–#25 remain OPEN/Draft, unmerged at the last audit. PR #25 is stacked directly on PR #24; no merge performed. main and dev remain on scaffold SHA b609e45af32d53e500c01376e4d06ff503edeed7. Recheck all current heads/status before continuing.

## Matched Q1 game fixture

- Internal MatchedQuarterResolutionInputs supplies fixed post-planning MarketState, a demand multiplier per segment and an explicit approved plan for every active AI company.
- QuarterResolutionEngine.resolveWithMatchedInputs bypasses market evolution and demand surprise only for the test fixture. Normal resolve() still uses market evolution, persisted SplitMix64 and current AI policy.
- Scenario: player + one MASS_MARKET AI, two ECONOMY offers; reference-aligned brands; USD 17,600 price; quality 0.62; cost ratio 0.89; capacity 8,775 per company; opening cash USD 250m / USD 180m; 3,000 buyers; USD 20,000 budget; elasticity 1.75 / game sensitivity 0.875; input index 1.0; demand multiplier 1.0; output 1,800 each.
- CI #179 output: demand 2,095; game allocation 1,047/1,048; player production 1,800, sales 1,047 and closing stock 753. Revenue USD 18.4272m; production cash USD 28.1952m; COGS USD 16.400208m; inventory book value USD 11.74781203m; fixed costs USD 6.5230875m; operating profit -USD 4.63763541m; net cash flow -USD 16.38544744m.
- Prototype-style full production-expense result, game COGS operating profit and game cash flow remain distinct. No economic coefficients changed.

## Mathematical-model reference-side adapter (in progress)

New branch: feature/controlled-quarter-reference-fixture, based on pinned commit fbab5fd0707ba4cb573ff11b1a3005f37b82be22.
Current code commit: b228b6ee375d74efe25ac99cd897bd9ca6223014; prior adapter commit b7ec958e9ca8da5827431c52ffadc8d1580f6f58.
Changes:
- Extracts MarketEconomy.offerAttractiveness from the exact formula inside SimulationEngine.calculateSegmentShares; production engine now calls that helper unchanged.
- Adds test-only MatchedQuarterReferenceAdapter that consumes explicit companies/offers/brands/capacities/market input and composes pinned MarketEconomy, BrandEconomy and DirectorEconomy pure functions. It bypasses random events, macro evolution and AI planning by design.
- Adds a reference Q1 test for two MASS_MARKET / ECONOMY offers, capacity 8,775, starting cash 250m/180m, USD 17,600 price, quality .62, cost ratio .89, 3,000 buyers and explicit 1,800 production each.
- This is a test adapter around pinned pure stages, not direct execution of SimulationEngine.run(); preserve that scope limit.
- CI #140 had started on earlier adapter commit b7ec958e9ca8da5827431c52ffadc8d1580f6f58 and was still in progress at last check. Current branch head b228b6ee375d74efe25ac99cd897bd9ca6223014 needs a successful CI before the reference PR can be marked validated.

## Required next steps

1. Re-check CI #140 and any later reference-model workflow for the current branch; inspect output and fix issues. Ensure current code SHA b228... (or a new SHA) is actually covered.
2. Open/verify a Draft reference-model PR stacked on PR #6 / feature/management-era-diagnostics if adapter tests pass. Do not merge it.
3. Compare reference adapter Q1 output against game CI #179 field by field: offer score, affordability, integer allocation, output, sales, revenue, production cash cost, fixed overhead, storage/write-down, prototype operating profit and simplified prototype cash movement. Record the one-unit allocation difference and exact accounting bridge.
4. Only after a genuine Q1 shared-input table is reviewed should the game fixture grow to four and forty quarters and several explicit scenarios. Same seeds do not pair events.
5. Keep PR #25 Draft and stacked on PR #24; do not merge. Update both repositories README/state/roadmap/workflow/handoff docs after each task. Report exact code-tested SHA separately from docs-only PR head.

## Difference classification reminder

Initialization (roster/AI cash/brands/capacity), formulas (offer/demand/cost), accounting (full production expense vs COGS), AI policy, macro/exogenous/random process and integer allocation are separate discrepancy classes. Never tune coefficients just to align profit.
