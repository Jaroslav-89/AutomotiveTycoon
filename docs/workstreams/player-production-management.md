# W1 — Player Production Management

Status: feature-owned first slice implemented; shared quarter integration intentionally pending.

## Branch and ownership

- Workstream: W1 — player-owned production operations.
- Branch: `feature/player-production-management`.
- Base integration branch: `feature/player-first-integration`.
- Base HEAD used when the branch was created: `6710ba9b6fd54db1bcd7496b37971870ef1afd4f`.
- Target for the Draft PR: `feature/player-first-integration`.
- All application changes in this workstream are limited to `feature/operations/**` and `feature/production/**`; tests mirror the production feature package.
- This workstream does not edit GameState, Company, Brand, VehicleModel, QuarterOrders, QuarterReport, the shared quarter resolver, persistence/Room, navigation/Koin wiring, or global MarketAnalytics.

## Delivered in this slice

### Production allocation planning

`ProductionAllocationPlanner` is a deterministic, side-effect-free planning preview. It accepts a player model target map and line-to-model allocations, then reports:

- per-line nominal and available capacity, allocated units, idle capacity and utilization;
- per-model requested, allocated and unallocated units;
- estimated variable production cost using the existing model unit cost and line cost multiplier;
- current owned-line fixed costs, other production fixed costs (for example contract fees), and an estimated total.

It rejects invalid phase, foreign/inactive products, foreign/closed/unavailable lines, duplicate line/model pairs, negative targets/allocations, allocations without a model target, model over-allocation and line capacity overrun. It does not resolve sales, inventory, market supply, cash settlement or quarter results.

### Existing assets and operations

New use cases use the existing `GameRepository`, current `GameState`, `Money` value type and `GameStateValidator`:

- stop/restart an owned production line; stopped lines do not contribute capacity or fixed operating cost;
- mothball/reopen an owned factory; a mothballed factory and all attached lines stop contributing capacity and fixed cost;
- modernize an active line by adding capacity and/or reducing its existing unit-cost multiplier, for an explicitly quoted capex and additional quarterly fixed expense;
- sell a stopped line or a mothballed factory, crediting an explicitly negotiated sale price to the existing company cash balance and removing the sold asset from the current GameState.

There is no second money ledger. Capex, restart expenses and proceeds update the existing company cash value; recurring fixed costs continue to be derived by the existing production-capacity model and settled by the shared quarter engine.

### Operations UI

The existing Operations screen now shows individual lines, active capacity, cost multiplier and current fixed cost. It exposes stop/restart, factory mothball/reopen, modernization and sale actions with amount-entry/confirmation UI. Actions are only enabled in PLANNING.

Existing construction, line expansion and short-term manufacturing-contract actions remain available. Existing factory construction lead time and current contract terms are unchanged.

## Important boundaries and limitations

1. **Line/model assignments are not yet saved or settled.** The current shared `ProductionLine` has no assigned-model field and `QuarterOrders` only stores model-level target volume. This branch provides the feature-owned allocation model and deterministic preview, but does not claim that the preview changes actual quarter production.
2. **No line-level actual utilization report yet.** The preview is a plan estimate. Actual production, demand allocation, inventory and cash outcomes remain the responsibility of the existing shared quarter resolver and report.
3. **Temporary stop uses the existing CLOSED status reversibly.** It is an operational convention in this feature: a stopped line can be reactivated, and a mothballed factory can be reopened. A sold asset is removed from GameState. There is not yet a persisted lifecycle history distinguishing mothballing, decommissioning and prior sale.
4. **No automatic sale valuation.** The sale dialog requires the player to enter an agreed price. The current asset model has no book value, condition, market valuation or sale transaction history.
5. **Modernization is immediate.** The existing shared models have no modernization project or lead-time fields. Capex is deducted immediately and changed capacity/efficiency/fixed cost apply to the next shared quarter settlement. A multi-quarter shutdown/upgrade project needs a shared lifecycle contract.
6. **No new economic coefficients are asserted as balance truths.** The modernization dialog asks the player to supply capex, capacity gain, efficiency improvement and incremental fixed cost. The UI shows the immediate cash cost and recurring expense change; it warns that sales/ROI are not guaranteed.
7. Maintenance, repairs, staffing/payroll, depreciation, component supply, supplier contracts and logistics remain out of scope for this first slice.
8. Director proposals are not added here. The screen remains directly player-controlled and therefore supports the existing manual mode; proposal generation for these actions belongs in the shared director/management integration.
9. No shared Room schema or migration was changed. The allocation plan is currently a pure feature-owned input/preview and is not durable across process restarts.

## Shared integration note for the coordinating workstream

The following must be integrated by the owner of the shared kernel before allocation plans become authoritative game decisions:

1. **GameState and domain aggregate:** add a typed, validated production assignment/plan aggregate keyed by player company, quarter, line and product. Preserve backwards compatibility for old saves and do not duplicate Company/VehicleModel or money state.
2. **Planning contract:** extend the shared quarter planning/order contract (or its owning planning session) so manual player orders can contain line assignments while retaining current model-level requested volumes. Add ownership, active model, facility/line availability, duplicate assignment and total line capacity validation. Director proposals may later produce the same contract but must remain optional.
3. **Quarter resolver:** consume the accepted line assignments within the existing resolver. The resolver remains the single source of truth for actual units, market allocation, inventory, variable cost and cash settlement. Add line-level capacity/idle/utilization calculations there; do not create a second resolver or ledger.
4. **Quarter report:** record actual per-line and per-model production, utilization, idle capacity, fixed/variable costs, stoppage and modernization consequences, with defaults for legacy snapshots.
5. **Persistence:** extend the existing GameState snapshot DTO/codec and Room version/migration as required; add legacy decode and migration tests. Do not create a workstream-owned database or parallel persistence layer.
6. **Lifecycle projects:** if modernization must take multiple quarters, add a shared project/lifecycle representation with start/effective quarter, capex schedule, downtime, commissioning, risk and cancellation outcomes. Then keep the feature-owned screen as the UI for that shared contract.
7. **Integration tests:** cover a manual plan across multiple models/lines, over-capacity rejection, mothballed capacity and fixed-cost removal, restart costs, modernization and sale proceeds through the existing quarter settlement and snapshot round-trip.

Navigation and Koin do not require changes in this slice: the pre-existing Operations route and ViewModel registration remain in use.

## Tests added

- `ProductionAllocationPlannerTest`: multi-line allocation, utilization/idle units, variable-cost estimate, foreign product, stopped line, line capacity overrun, duplicate assignments, invalid targets and phase rejection.
- `ProductionAssetManagementUseCasesTest`: line stop/restart and recurring cost effects; factory mothball/reopen; modernization capex/capacity/fixed-cost effects; line/factory sale proceeds and asset removal; planning-phase and affordability rejection.

The branch CI run and its actual job logs are the authoritative validation record; add the resulting run URL and SHA to the PR description after CI completes.
