# W3 — Vehicle Engineering & Product Lifecycle

Дата: 2027-01-02  
Branch: \`feature/vehicle-engineering-lifecycle\`  
Integration base: \`feature/player-first-integration\`  
Base SHA: \`6710ba9b6fd54db1bcd7496b37971870ef1afd4f\`

## 1. Scope delivered

This workstream deliberately ships a first vertical slice, not the complete engineering/manufacturing simulation:

1. Existing FAST / STANDARD / ECONOMICAL vehicle development projects are presented as an eight-step engineering programme: Concept, Architecture, Design, Prototype, Testing, Refinement, Production preparation, and a separate player-controlled Launch gate.
2. A pure architecture compatibility model covers a reusable vehicle platform, powertrain family, transmission family, and common components. It validates body/segment and dimensional limits as well as power/torque compatibility.
3. A deterministic reuse-cost estimator compares the engineering cost of separate model architectures with a shared architecture plus derivative integration costs.
4. Existing models receive a read-only lifecycle assessment based on model age, current generation, refresh count, and the already existing ACTIVE / DISCONTINUED status.
5. The Products screen displays the derived stage timeline and lifecycle assessment.

No second product aggregate, R&D budget, cash ledger, quarter resolver, persistence layer, or automated launch path was added.

## 2. Existing source-of-truth contracts retained

### Development programme and financing

The only persisted project remains \`core/domain/model/VehicleDevelopmentProject\`.

- FAST remains 2 quarters / $7m base budget.
- STANDARD remains 4 quarters / $6m base budget.
- ECONOMICAL remains 6 quarters / $5m base budget.
- Existing CONSERVATIVE / BALANCED / AGGRESSIVE budget and quality-risk settings are unchanged.
- The existing annual management R&D limit, year-to-date spend, liquidity check and project next-installment calculation remain authoritative.
- The existing quarter resolver continues to pay the project in its current equal quarterly instalments. This workstream does not split a payment into stage-specific cash transactions.
- The stage allocation is an explanatory distribution of the existing total budget. It is not a second R&D envelope or a claim that the amount has already been paid for that stage.
- A completed design still requires the existing manual \`LaunchVehicleDevelopmentProjectUseCase\` action during PLANNING and before quarterly orders are approved. No auto-launch was introduced.

### Product and lifecycle

The only persisted product remains \`core/domain/model/VehicleModel\`. The current \`modelAgeQuarters\`, \`generationNumber\`, \`refreshCount\`, and \`ProductStatus\` fields are read, never mutated by this feature.

Initial read-only age bands:

| Model age | Assessment |
|---|---|
| 0–7 quarters | Introduction |
| 8–15 quarters | Established |
| 16–27 quarters | Aging |
| 28+ quarters | Replacement planning window |
| Any age with DISCONTINUED status | Discontinued |

These thresholds are initial product-management heuristics, not calibrated obsolescence rules. They currently do not change demand, market attractiveness, quality, cost, price, sales, inventory, or cash.

## 3. Engineering programme timeline

The seven funded phases allocate the existing project total budget as follows:

| Phase | Planning allocation |
|---|---:|
| Concept | 10% |
| Architecture | 10% |
| Design | 15% |
| Prototype | 20% |
| Testing | 15% |
| Refinement | 15% |
| Production preparation | 15% |
| Manual launch gate | 0% |

Progress is derived only from \`quartersCompleted / duration.quarters\`. Integer arithmetic and a final remainder allocation ensure that estimated phase allocations reconcile exactly to the existing project total, even for budgets that do not divide evenly.

With short two-quarter FAST projects, multiple conceptual phases may progress between quarter-close checkpoints. The timeline is therefore a programme map, not a claim that each phase has an independently simulated gate or its own settlement event. PAUSED remains the existing project state; resuming remains part of the existing project/resolver contract.

## 4. Reusable architecture model

The new pure domain types describe:

- **Vehicle platform:** supported market segments and body styles, wheelbase range, maximum vehicle mass, first-model engineering investment and derivative adaptation cost.
- **Powertrain family:** ICE / hybrid / plug-in hybrid / battery electric type, maximum power and torque, supported transmission types, and reuse costs.
- **Transmission family:** transmission type, accepted powertrain types, maximum input torque, and reuse costs.
- **Shared components:** compatible powertrain types, optional power ceiling, and reuse costs.

A model request is checked against platform, powertrain, transmission and component limits. An incompatible combination returns typed issues instead of silently exceeding a shared architecture's limits.

For each reusable asset, the estimator uses:

- Independent programmes: \`modelCount × firstModelEngineeringInvestment\`.
- Shared architecture: \`firstModelEngineeringInvestment + (modelCount - 1) × derivativeIntegrationCost\`.

It reports independent cost, shared cost, estimated savings (which can be negative), and average shared cost per model. Values are exact \`Money\` in one currency; BigInteger intermediates prevent multiplication overflow before the final checked conversion.

**Important boundary:** these architecture definitions and quotes are not yet linked to a saved product or development project. They are a tested engineering-domain foundation only. Persisted platform/powertrain/component IDs and project-to-product lineage require coordinator-owned core and snapshot changes.

## 5. Tests added

- Stage allocation reconciliation to the existing project budget, including a non-divisible minor-unit amount.
- FAST programme progress, stage transition, completed-programme waiting state, and explicit manual-launch completion.
- Paused project stage derivation without independent progress.
- Compatible architecture acceptance and rejected segment/body/dimension/power/torque combinations.
- Three-model shared-vs-independent engineering cost comparison and currency/model-count validation.
- Product lifecycle threshold boundaries, discontinued override, and generation/refresh metadata exposure.

## 6. Integration note for the coordinating workstream

The following changes are deliberately **not** made here because they belong to the shared kernel:

1. **Persistable architecture identity:** add typed IDs/links from \`VehicleDevelopmentProject\` to selected platform, powertrain, transmission and shared component definitions, and from launched \`VehicleModel\` to its architecture/generation lineage. Keep \`VehicleModel\` as the sole product aggregate.
2. **Architecture catalogue and snapshots:** choose the catalogue owner and add Room snapshot codec support / backward-compatible defaults with round-trip tests. Do not persist a second copy of product identity in a feature-local store.
3. **Actual modernization / facelift / new generation / retirement:** expose player-approved product lifecycle use cases using the existing product and project entities. A facelift or new generation needs a clear cost, time, risk, inventory/production transition and successor relationship. A new generation should still use the existing development project and manual launch flow.
4. **Quarter economics and reporting:** only when those actions have an executable financial consequence, add their cash settlement and explanatory report fields through the shared quarter contract. Never subtract cash from a UI-only use case or create a separate ledger.
5. **Production readiness:** connect a model's production launch to model/line capability and component availability only after the W1 production contracts and shared ownership contracts are integrated. An engineering design being ready must not imply unbounded factory capacity or supplier availability.

## 7. Current limitations / next sensible increments

- Architecture catalogue is not saved and cannot yet be selected on a persisted development project.
- Phase gates are derived from quarter progress; prototypes, failure/retest loops and individual engineering-stage approvals are not simulated yet.
- Phase budget slices are planning estimates, while actual project cash outflow remains the existing quarterly tranche schedule.
- Modernization, facelift, generation replacement and discontinuation have not yet been made into player actions. Existing generation/refresh counters and discontinued status are only surfaced.
- Model-age thresholds are provisional labels and have no economic effect.
- No supplier sourcing, component shortages, homologation, emissions certification, tooling, plant-specific capability, or production ramp-up is simulated.
- No changes were made to AI competitor development or market analytics.

## 8. Validation

The feature branch is based on the verified integration SHA above. GitHub Actions validation must be reported against the exact final feature head SHA after a run has completed. A queued or absent run is not a successful check. Current project CI compiles Android test sources but does not execute instrumented tests on an emulator.
