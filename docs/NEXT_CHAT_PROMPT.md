# Current handoff — Automotive Tycoon, 2027-01-02

## Repositories and verified base

Game: https://github.com/Jaroslav-89/AutomotiveTycoon
Mathematical prototype: https://github.com/Jaroslav-89/AutomotiveTycoonMathematicalModel
Pinned source: AutomotiveTycoonMathematicalModel@fbab5fd0707ba4cb573ff11b1a3005f37b82be22.

Current validated game parent: feature/ai-competitor-financing, Draft PR #30.
- Branch head: cd619b685ed4b16c28410e2cba8d774f64e73d56.
- Exact tested code/test SHA: 7a8c9d70ec957694fc91451d4f2454c68c3fe200.
- Android CI #231 completed SUCCESS: all 196 logged test cases passed, testDebugUnitTest, compileDebugAndroidTestKotlin, assembleDebug and the full job succeeded. Two commits after tested SHA are documentation-only.
- Parent PR #29 CI #220 SUCCESS on code/test SHA 399550451a01e9cb865d3b58caddd728d6f211a8.
- Parent PR #28 CI #212 SUCCESS on code/test SHA 814d6f4f92d72366a8f66bdaaa594f1484cec11f.
- Parent PR #27 CI #197 SUCCESS on code/test SHA 7185a63b6286b3dbf28bb3cd408c0df9b72e9661.
- PR #27–#31 are OPEN/Draft, unmerged at this handoff. Check GitHub for all earlier PRs before acting.
- main and dev remain on the scaffold commit at the last audit; never use them as a base for current gameplay work.

## Product direction change — PLAYER FIRST

The next phase prioritizes features for the player’s own company, not another AI expansion. Planned systems:
- grow a small automotive company through start scenarios, niches, licensing, partnerships and outsourced manufacturing;
- own/manage factories and lines, assign vehicles, improve/idle/sell/close assets, manage costs, suppliers and components;
- develop vehicles through engineering stages and prototypes, platforms, powertrains, updates, facelifts and generations;
- establish or acquire a motorsport team, build staff/facilities, run seasons, attract sponsors/prize flows and create delayed brand/engineering effects;
- expand finance: partial repayments/refinancing/credit history/default/restructuring;
- expand ownership: investors, shares, voting, dividends, IPO, holdings, subsidiaries and M&A;
- make the director cover all systems while preserving player approval and a complete manual mode;
- produce explainable plan-vs-actual, model/factory/project profitability and cash runway reports.

Do not substitute these player systems with more AI automation or another round of coefficient tuning.

## Parallel development foundation

Umbrella integration branch: feature/player-first-integration.
Umbrella Draft PR: #31, base feature/ai-competitor-financing.
Use the live HEAD of feature/player-first-integration when starting a child chat; do not rely on an old copied SHA.

Wave 1:
1. W1 feature/player-production-management — feature/operations/**, feature/production/**.
2. W2 feature/player-growth-paths — feature/newgame/**, new feature/growth/**.
3. W3 feature/vehicle-engineering-lifecycle — feature/products/**, new feature/engineering/**.
4. W4 feature/player-motorsport-management — new feature/motorsport/**.

Wave 2:
5. W5 feature/player-finance-corporate-development — feature/finance/**, new feature/corporate/**.
6. W6 feature/player-management-analytics — new feature/management/**, feature/reports/**.

Each chat owns only its feature package and unique docs/workstreams/<slug>.md. Shared kernel is exclusive to the coordinating chat: core GameState/Company/Brand/VehicleModel; quarter resolver/QuarterReport/QuarterOrders/management contracts; Room persistence/snapshots/schema; global navigation/Koin; global MarketAnalytics. Child chats provide integration notes instead of editing those shared files. The coordinator integrates sibling PRs one at a time and consolidates shared README/state/roadmap/workflow/handoff after each integration.

Full branch rules, file ownership, validation requirements and six copy-ready chat prompts: docs/PARALLEL_DEVELOPMENT_PLAN.md.

## How to continue

1. Fetch latest repo and inspect feature/player-first-integration, all open PRs and exact CI jobs before acting.
2. Read README, PROJECT_STATE, ROADMAP_TO_PLAYABLE_GAME, DEVELOPMENT_WORKFLOW, GAME_DESIGN, TECHNICAL_ARCHITECTURE, ECONOMIC_MODEL_MIGRATION, REFERENCE_MODEL_PARITY, UX_UI_SPEC and PARALLEL_DEVELOPMENT_PLAN.
3. For a workstream chat, use only its assigned scope/branch, keep its PR Draft and target feature/player-first-integration.
4. For the coordinating chat, review sibling PRs, integration notes, conflicts and tested SHA, then integrate in the documented order.
5. Run ./gradlew --no-daemon testDebugUnitTest compileDebugAndroidTestKotlin assembleDebug; wait for actual CI completion and inspect logs. Current CI compiles androidTest but does not execute it on emulator.
6. Never merge umbrella PR #31 into feature/ai-competitor-financing, dev or main without direct user instruction.

## Design and economic constraints

- Manual management remains a first-class mode; directors propose, players approve/edit/reject.
- No hidden future information and no real-time progression.
- Every strategic decision must have cost, duration, prerequisites, risk, alternatives and visible consequences.
- Avoid parallel GameState/accounting/resolver/persistence systems.
- Keep the pinned prototype unchanged; compare only shared formulas under matched inputs. Game-only systems are not parity defects.
- Do not tune economic coefficients implicitly under feature development.
