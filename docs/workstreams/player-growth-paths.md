# W2 — Player Growth Paths, Licensing & Partnerships

Дата: 2027-01-02  
Базовая ветка: feature/player-first-integration  
Базовый SHA: 6710ba9b6fd54db1bcd7496b37971870ef1afd4f

## Scope and ownership

W2 owns only feature/newgame/**, the new feature/growth/** package, its unit tests and this document. The shared GameState/Company/VehicleModel models, quarter settlement/contracts, Room, navigation/Koin and global MarketAnalytics remain coordinator-owned.

## Starting scenarios

The New Game form offers three starting positions. Suggested opening capital is editable by the player. Starting profiles, product quality/price formula, market state, AI roster, world seed handling, and director/manual management rules are otherwise unchanged.

| Scenario | Gross starting capital | Starting production assets | Opening obligations |
|---|---:|---|---|
| Startup without a factory | $80m | No owned factory, no production line; existing contract capacity 3,000 units/quarter | $1.5m signing fee is deducted at creation; existing manufacturing agreement costs $200k/quarter and charges 125% of standard variable unit cost for two quarters |
| Small manufacturer | $140m | One operational factory and one line, 2,500 units/quarter | $412,500 fixed line cost/quarter; no start contract and no debt |
| Regional manufacturer | $250m | One operational factory and one line; 6,500 base capacity before applying the existing chosen-strategy capacity parameter | $165 fixed cost per capacity unit/quarter; no start contract and no debt |

The contract-first start therefore has $78.5m opening cash at the suggested $80m gross capital. It has no owned production assets. Its 3,000 units/quarter come only from the contract and not from a hidden player-capacity multiplier. The contract is active in the opening quarter and the next quarter, then expires. The player must secure new manufacturing capacity or use the existing production feature's owned-factory investment flow.

The small-manufacturer start uses a direct 2,500-unit production line and does not apply the regional strategy capacity multiplier on top. The regional scenario preserves the existing reference-calibrated player capacity formula. The factory line fixed cost continues to use the current $165 per unit of capacity per quarter rule.

All starts begin debt-free. The opening partner agreement is a real time-limited obligation rather than a free asset. The initial capital values and example commercial terms are design inputs and are not represented as balanced or guaranteed-success starts.

## Positioning and the path from outsourced assembly to an owned plant

The existing strategy profile and target-segment selectors remain in the New Game form. A niche company should choose the NICHE profile and a deliberately narrow target segment (the pinned initial profile historically emphasizes SPORT); niche positioning does not create demand or customer preference automatically. The product still competes through existing offer attractiveness, price, quality, market demand and the competitor roster.

A plausible, non-guaranteed contract-first path is:

1. Start with one focused vehicle programme and use the two-quarter contract to test whether actual market demand supports the chosen product and price. The third-party partner supplies only its contracted capacity; it charges the fixed fee and a 25% variable unit-cost premium.
2. Use actual sales, inventory, realized revenue and available cash—not a forecast multiplier—to decide whether to renew/replace the contract, change the product or stop. A good product may attract demand, but market allocation and competitor actions can still produce low sales or unsold stock.
3. If cash flow and a financing plan support a long-term investment, use the existing production workstream's factory/line build flow. Factory construction has a lead time and incurs real investment/operating costs; do not treat a factory as immediately usable or free.
4. Once the owned line becomes operational, the product can be scheduled against its capacity using the existing production contracts. Expiring external capacity should not be assumed to transfer into owned capacity automatically.

This is a strategic example, not an automatic campaign script. W2 does not adjust sales allocation, unit costs, brand signals or quarter profit to force this outcome.

## Technology and platform licensing

The growth catalogue contains three illustrative offers:

| Technology | Upfront fee | Royalty | Term | Rights / restrictions |
|---|---:|---:|---:|---|
| Regional EV platform (Mercury Engineering) | $0 | 4.5% of actual recognized licensed-product revenue | 8 quarters | Family/SUV only, one model, named regional markets, no sublicensing |
| Compact modular platform (Orion Mobility) | $12m | 3.5% of actual recognized licensed-product revenue | 12 quarters | Economy/Family only, one model, home region, no sublicensing |
| Performance powertrain package (Vela Engineering) | $6m | 2.5% of actual recognized licensed-product revenue | 8 quarters | SUV/Sport only, one model, named domestic markets, no sublicensing |

The free-at-signing platform is not royalty-free: the licensor requires 4.5% of actual recognized sales revenue for the permitted licensed model while the license is active. The offer's segment, model-count, territory and sublicensing restrictions are checked separately. The royalty calculator uses exact Money minor-unit arithmetic with half-up rounding. It is designed to consume realized revenue, never expected demand or a forecast.

These are commercial offer examples, not claims about real-world licensing contracts or verified economic balance. A license does not currently improve quality, reduce production cost or increase demand automatically. Those effects must be tied to the licensed asset in the vehicle-engineering and quarter-settlement integration.

## Joint development

Two initial co-development proposals are modelled as quotes:

- Joint compact platform: total programme budget $40m; player pays 60% ($24m), partner pays 40% ($16m), player owns 60% of the IP, estimated duration 8 quarters.
- Shared performance powertrain: total budget $24m; each party pays 50%, each owns 50% of IP, estimated duration 6 quarters.

Budget contribution and IP ownership are intentionally independent fields. Each quote allocates the player's share into deterministic quarterly tranches that reconcile exactly to the agreed total. Quotes do not create an engineering project, imply guaranteed completion, or confer usable rights before the linked work has passed the future approval/completion flow.

## Partner manufacturing offers and duplicate-agreement boundary

The partner catalogue contains:
- Atlas Contract Assembly: 3,000 units/quarter, 125% variable-cost basis, $1.5m signing fee, $200k quarterly fee, 2 quarters.
- Regional Specialist Works: 1,200 units/quarter, 115% variable-cost basis, $750k signing fee, $120k quarterly fee, 4 quarters.

There is no second manufacturing-agreement model, map or resolver. PartnerManufacturingOffer converts to the existing core ContractManufacturingAgreement; signingFee is passed separately to the existing production SignManufacturingContractUseCase. Existing production capacity calculation and quarter settlement remain the sole source of truth for available capacity and recurring contract charges.

## Tests

- New-game factory: contract-only startup has no player factory/line, its existing contract provides exactly the expected capacity, fee and term, the signing fee is paid from opening capital, and the world passes GameStateValidator.
- New-game factory: small manufacturer owns exactly one factory/line, has 2,500 owned capacity and the expected fixed cost, and has no startup contract.
- New-game factory: the regional scenario/default and existing manual/director tests continue to exercise the pre-W2 starting position.
- Growth domain: license segment/model/territory constraints, zero-upfront royalty-bearing license, affordability and currency rejection, royalty calculation, co-development budget/IP/tranche reconciliation, and partner-offer conversion to the existing manufacturing agreement with correct quarter-boundary dates.

## Integration note — shared fields, settlement and serialization

### Start scenarios

The scenario is a NewGameConfig creation input, not a persistent GameState field. The created world uses only existing serializable fields:
- Company.productionCapacityUnitsPerQuarter is zero for contract-only startup and 2,500 or the existing profile-derived regional capacity for owned starts.
- GameState.factoryFacilities and GameState.productionLines contain owned startup assets only for the small/regional starts.
- GameState.contractManufacturingAgreements contains the contract-only startup obligation using the existing ContractManufacturingAgreement type.
- Company.cash is initial gross capital less the one-time startup signing fee. Company.debt remains zero for all three templates.

No new GameState fields, quarter result fields, Room entities or migration are required for these creation-time scenarios. Existing contract serialization and settlement must preserve and charge the initial partner obligation exactly once. New-game persistence tests should round-trip the contract-only world through the current GameState snapshot/Room repository before final integration.

### Technology licenses — offers/calculators only, not yet persisted or settled

To make license acceptance playable, the coordinator must add a canonical technologyLicenseAgreements collection to GameState plus domain IDs/agreements, snapshot codecs, Room entity/DAO/repository mappings and a schema migration. Agreement data must include company/offer/licensor, technology kind and identifier, eligible segments, licensed product IDs, model-count cap, territory, sublicensing rights, upfront fee, royalty basis points, signing/effective quarter and expiry.

Acceptance must validate player ownership, PLANNING phase, cash/currency and current segment/model/territory restrictions, then charge the upfront fee once. Normal quarter settlement must calculate royalty from actual recognized sales revenue of the explicitly linked licensed products only, within the license term, and add the expense to company cash flow/report exactly once. Legacy snapshot defaults, non-zero round-trip tests and term/expiry tests are required. No current market or forecast multiplier should be added.

### Co-development — proposals/quotes only, not yet persisted or settled

To make joint development active, add a canonical coDevelopmentAgreements collection and Room mapping/migration. Store both budget shares and IP shares independently, partner identity, start/end quarter, linked VehicleDevelopmentProject ID and payment progress. Reuse the existing VehicleDevelopmentProject lifecycle; do not add a second R&D project or double-charge player-funded tranches. Quarter settlement must charge each party's agreed tranche once, pause/report funding failure explicitly, and expose platform/powertrain rights only after the linked engineering project completes. Project quality, timing and outcome remain risk-based.

### Manufacturing, director mode and integration sequencing

PartnerManufacturingOffer.toExistingAgreement supplies the existing ContractManufacturingAgreement to the existing production signing use case together with its signingFee. Do not copy its quarter charges into a parallel W2 ledger.

Director integration must use the existing typed proposal review (accept unchanged, edit, decline); pending/declined proposals must never execute. Manual mode must be able to select and accept/reject each growth action without a director.

No shared GameState, Company, VehicleModel, quarter resolver/report/order, Room, navigation/Koin or global MarketAnalytics file is changed by W2. Coordinator wiring is a separate integration task; W2 belongs after W1 in the documented integration order.

## Known limitations

Technology license and co-development actions are currently catalogue offers and deterministic quotes, not accepted in-game commitments. They have no persistent agreement, quarterly royalty/payment settlement, director proposal integration, post-start management screen or market impact yet. These require the shared-kernel work listed above and later vehicle-engineering integration. Partner manufacturing offers are ready to feed the existing production signing use case.
