# Current handoff — Automotive Tycoon, 2027-01-02

Game repository: https://github.com/Jaroslav-89/AutomotiveTycoon
Pinned model: https://github.com/Jaroslav-89/AutomotiveTycoonMathematicalModel

Current branch: feature/matched-reference-scenarios
Stacked Draft PR to create/verify: #25, base feature/reference-offer-attractiveness-parity / PR #24.
Code commit currently pushed: 644a1ee63f33361464cba0a4b6be816b9f88847e.
Pinned prototype: AutomotiveTycoonMathematicalModel@fbab5fd0707ba4cb573ff11b1a3005f37b82be22.

PR #24 remains OPEN/Draft, head before this task 890b9f251b50c13ef8123349b9dcaf5ded727e91; CI #177 SUCCESS tested code SHA 077230fea1e752366a70d3ee5f00a65171bff847. PR #15–#24 were confirmed OPEN/Draft and unmerged. Recheck all current PR bases/heads, branch heads and CI. CI #178 was started for code SHA 644a1ee63f33361464cba0a4b6be816b9f88847e; at the time of this handoff it was still in_progress. Read job logs and do not call it successful until completed.

## Implemented in PR #25 branch

- Internal MatchedQuarterResolutionInputs contains a fixed post-planning MarketState, one demand multiplier for each segment and explicit approved plans for every active AI competitor.
- QuarterResolutionEngine.resolveWithMatchedInputs enters the shared settlement pipeline without calling market evolution or per-segment demand surprise draws. Normal resolve() still calls advanceMarket, consumes SplitMix64 and applies AiCompetitorManagementPolicy.
- MatchedReferenceQuarterFixtureTest builds player + one MASS_MARKET AI (two ECONOMY offers), normalizes both brands to pinned initial-brand formulas, sets 3,000 ECONOMY buyers / USD 20,000 budget / raw elasticity 1.75 / game sensitivity 0.875 / input-cost index 1.0 / demand multiplier 1.0, and explicit production of 1,800 units per company.
- The controlled demand is below total supply. The test records offer scores, affordability, allocation within one buyer, production, sales, revenue, production cash spend, COGS, closing inventory book value/write-down, operating profit and net cash flow.
- Diagnostic output: MATCHED_Q1, MATCHED_Q1_PLAYER, MATCHED_Q1_COMPETITOR.

Critical limitation: this is not a direct prototype Q1 execution. Pinned SimulationEngine.run(config) hides state and RNG locally; it accepts no external market, orders or company state; years=1 executes four turns. Do not claim engine-output parity or paired randomness.

## Next tasks

1. Re-check CI #178 status, steps and full job log. Review MATCHED_Q1 output. Fix compile/test failures and rerun if necessary.
2. Open/verify Draft PR #25 over PR #24; inspect changed files, base/head SHA and mergeability. Do not merge.
3. Design a minimal reference-side adapter in the mathematical-model repository as a separate explicit commit, without moving or rewriting the pinned snapshot. Expose one-quarter state/orders/market inputs or an equivalence-tested test adapter around the pinned pure stages.
4. Only when identical canonical roster, prices, quality, brands, budgets, market state, explicit plans and shocks enter both pipelines, compare Q1 attractiveness, share, demand, production, sales, revenue, inventory, COGS/production expense, costs and cash.
5. Keep accounting views separate: prototype-style full production-expense contribution; game COGS-based operating profit; game net cash flow. Reconcile inventory valuation before interpreting differences.
6. Only after a genuine Q1 two-engine run, expand to four and forty quarters and several scenarios. Same seeds do not pair events.

## Source audit

See docs/REFERENCE_MODEL_PARITY.md section 17 for the full comparison table. Key distinctions: reference defaults to 10 companies with randomized AI; game starts with player + four fixed AI templates. Player reference brand initialization matches; default AI brand seeds do not. Initial segment budgets/buyers/price elasticities and six strategy profile prices/qualities/cost ratios match. The prototype uses continuous multi-factor macro cycles and six temporary event types; the game uses a discrete four-phase macro system and has no equivalent event engine. Reference AI forecasts/adapts price/output and refreshes/pivots; game AI deterministically generates current-state price/output orders. Reference uses Kotlin Random local to run; game persists SplitMix64. Prototype expenses full production cash cost in operating profit; game capitalizes unsold inventory and recognizes weighted-average COGS.

Read README.md, docs/PROJECT_STATE.md, docs/ROADMAP_TO_PLAYABLE_GAME.md, docs/DEVELOPMENT_WORKFLOW.md, docs/ECONOMIC_MODEL_MIGRATION.md, docs/REFERENCE_MODEL_PARITY.md and this handoff before continuing. Update them after every task; preserve Draft-only workflow and no-merge rule.
