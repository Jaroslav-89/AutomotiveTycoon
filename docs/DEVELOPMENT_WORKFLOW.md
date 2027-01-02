# Development Workflow

## Player-first parallel development addendum — authoritative from 2027-01-02

Текущая проверенная основа — feature/ai-competitor-financing / Draft PR #30. Новая umbrella integration branch — feature/player-first-integration, Draft PR #31, base feature/ai-competitor-financing.

Все workstream branches — sibling branches от актуального HEAD feature/player-first-integration. Их Draft PR направляются обратно в эту integration branch. Не использовать dev/main: эти ветки пока содержат только scaffold commit. Не направлять sibling PR друг в друга.

Workstreams:
- W1 feature/player-production-management — feature/operations/**, feature/production/**.
- W2 feature/player-growth-paths — feature/newgame/**, feature/growth/**.
- W3 feature/vehicle-engineering-lifecycle — feature/products/**, feature/engineering/**.
- W4 feature/player-motorsport-management — feature/motorsport/**.
- W5 feature/player-finance-corporate-development — feature/finance/**, feature/corporate/**.
- W6 feature/player-management-analytics — feature/management/**, feature/reports/**.

Shared kernel exclusive owner: core GameState/Company/Brand/VehicleModel; quarter resolver/reports/orders/management contracts; persistence/Room/snapshots/schema; app navigation/Koin; global MarketAnalytics; shared world initialization and regression fixtures. Child chats implement only their owned feature package and a unique docs/workstreams/<slug>.md integration note. The coordinator alone changes shared kernel and consolidates README/PROJECT_STATE/ROADMAP/WORKFLOW/NEXT_CHAT_PROMPT after each integration.

Full details and six copy-ready prompts: docs/PARALLEL_DEVELOPMENT_PLAN.md. This addendum has priority over older historical branch instructions below.

## 1. Ветки

- `main` — стабильная ветка.
- `dev` — основная интеграционная ветка активной разработки.
- `feature/<short-description>` — отдельная задача или законченная часть функциональности.
- `fix/<short-description>` — исправление дефекта.
- `docs/<short-description>` — изолированное изменение документации, если оно не является частью текущей feature-задачи.

Каждая feature-ветка создаётся от актуальной `dev`, если задача независима. Если задача зависит от ещё не интегрированного PR, допускается stacked branch от родительской feature-ветки. Такая зависимость обязательно отражается в описании PR.

## 2. Pull Requests

- Основная цель — направлять feature PR в `dev`.
- Пока работа продолжается или ожидает проверки, PR открывается как Draft.
- Зависимые изменения допускается оформлять stacked PR с base на родительской feature-ветке. После интеграции родительской ветки зависимый PR нужно перепроверить и при необходимости перенаправить в `dev`.
- Перед созданием PR проверить diff, тесты, документацию и отсутствие случайных файлов IDE/сборки.
- Не выполнять merge PR без явного согласования пользователя.
- После интеграции обновить рабочий контекст от актуального `dev` перед началом следующей независимой задачи.

## 3. Размер задач

Каждая задача должна иметь проверяемый результат:
- один основной системный результат на feature branch;
- отдельные тесты на новую логику;
- обновление документации в том же PR;
- отсутствие несвязанных рефакторингов.

Большие системы разбивать на вертикальные части, каждая из которых проходит путь домен → application API → presentation → тесты.

## 4. Обязательное обновление документации

После каждой задачи обновлять:
- `docs/PROJECT_STATE.md` — отмечать завершённые пункты, новые решения, блокеры и следующие шаги;
- `docs/TECHNICAL_ARCHITECTURE.md` — при изменениях доменных контрактов, слоёв или формата сохранения;
- `docs/GAME_DESIGN.md` — при изменении механик и правил;
- `docs/UX_UI_SPEC.md` — при изменении навигации, экранов и UX-поведения;
- `README.md` — если меняется текущий способ запуска, структура или основные возможности.

Не отмечать пункт выполненным до фактической проверки результата.

## 5. Проверка перед PR

Минимальные проверки для Kotlin/Android:
```bash
./gradlew --no-daemon testDebugUnitTest assembleDebug
```

При изменении Compose UI также запускать подходящие instrumented/UI tests, если они доступны в CI или на эмуляторе.

Для экономического движка добавлять:
- unit tests формул и ограничений;
- детерминированные сценарии;
- проверки инвариантов;
- сравнение с эталонными сценариями математической модели, когда они применимы.

## 6. CI

Workflow: `.github/workflows/android-ci.yml`.

- Push в `dev`, `feature/**` и `fix/**` при изменении Android/build/workflow файлов запускает проверки.
- Pull Request в `dev` с изменениями этих файлов запускает проверки.
- Есть ручной запуск через `workflow_dispatch`.
- Используется Temurin JDK 25, совпадающий с `toolchainVersion=25` в `gradle/gradle-daemon-jvm.properties`.
- Устанавливаются Android SDK Platform API 37 (пакет SDK Manager `platforms;android-37.0`) и Build-Tools 37.0.0. Суффикс `.0` — часть фактического package ID Android 17 SDK.
- Выполняются `testDebugUnitTest` и `assembleDebug`.
- Instrumentation tests пока не включены: для них нужно отдельное окружение с Android emulator.

Первый повторный запуск после исправления идентификатора Android 17 SDK завершился успешно: run #2 — https://github.com/Jaroslav-89/AutomotiveTycoon/actions/runs/53165111023. Проверка считается успешной только после получения завершённого успешного workflow run. Ожидающий или отсутствующий запуск не считается пройденным.

## 7. Commits

Использовать короткие содержательные сообщения:
- `docs: define game architecture and UX`
- `ci: add Android build and unit test workflow`
- `feat: add quarterly game state`
- `test: cover deterministic quarter resolution`
- `fix: preserve planning orders on rotation`

Не переписывать общую историю ветки без необходимости. Не применять force push для обычного процесса интеграции.

## 8. Завершение задачи

В конце каждой задачи:
1. Проверить diff и соответствие требованиям.
2. Запустить применимые тесты и сборку.
3. Обновить документацию.
4. Создать/обновить Draft PR.
5. Сообщить ссылку на ветку и PR, commit SHA, результаты CI и оставшиеся ограничения.
6. Не сливать PR без явного согласия пользователя.


## 9. Архитектурные соглашения

- Использовать feature-first структуру: `feature/<name>/{domain,data,presentation}`; общие доменные модели и UI-компоненты размещать в `core`.
- Направление зависимостей: Compose → ViewModel → UseCase → Repository interface; реализация repository и Room находятся в data.
- ViewModel публикует immutable `UiState` через StateFlow. Compose собирает Flow lifecycle-aware.
- Composable не обращается напрямую к DAO, репозиториям или экономическому движку.
- Koin конфигурируется в app layer; не использовать глобальный service locator в domain/presentation.
- Domain не зависит от Android, Compose, Koin, Room или Firebase.
- Не создавать все слои формально: добавлять domain/data/usecase тогда, когда появляется реальная логика или источник данных.
- Не разбивать проект на Gradle-модули до появления стабильной границы, которую действительно выгодно собирать отдельно.


## 10.1. Текущий вертикальный срез

На 2027-01-02 stacked feature-chain включает `feature/price-sensitivity-analysis` (Draft PR #23) → `feature/capacity-break-even-analysis` (Draft PR #22) → `feature/reference-model-parity` (Draft PR #21) → `feature/multi-year-balance` (Draft PR #20) → `feature/market-analytics` (#19) → `feature/dynamic-loans` (#18) → `feature/product-development` (#17) → `feature/production-assets` (#16) → `feature/room-persistence` (#15) и предыдущие основания. PR #15–#30 остаются OPEN/Draft и не слиты. PR #21 направлен в `feature/multi-year-balance`; PR #22 направлен в `feature/reference-model-parity`; PR #23 направлен в `feature/capacity-break-even-analysis`; PR #24 направлен в `feature/price-sensitivity-analysis`; PR #28 — в `feature/ai-competitor-strategies`; PR #29 — в `feature/ai-competitor-product-development`; PR #30 — в `feature/ai-competitor-factory-investment`.

`main` и `dev` остаются на исходном scaffold commit; не считать реализацию интегрированной в `dev` только потому, что существует stacked-цепочка. Следующую зависимую работу вести от актуальной родительской feature-ветки. Не выполнять merge автоматически.

RoomGameRepository сохраняет GameState, AI-компании, randomState, planning session/review, YTD spending и report history. Quarter commit должен атомарно сохранять новое GameState, updated session и QuarterReport одной Room transaction. Schema v1 — первая durable schema; destructive migrations запрещены, будущие версии требуют явных migration и migration tests.

## 10.2. Передача контекста в новый чат

Перед началом следующей задачи:

1. Прочитать `README.md`, `docs/PROJECT_STATE.md`, `docs/ROADMAP_TO_PLAYABLE_GAME.md`, `docs/ECONOMIC_MODEL_MIGRATION.md`, `docs/REFERENCE_MODEL_PARITY.md`, `docs/NEXT_CHAT_PROMPT.md` и этот workflow.
2. Повторно проверить GitHub branches, PR #15–#24, head/base SHA и завершённые/текущие CI runs; сверить PR #24 (base PR #23) и [CI #177 SUCCESS](https://github.com/Jaroslav-89/AutomotiveTycoon/actions/runs/53230838500) на code SHA `077230fea1e752366a70d3ee5f00a65171bff847`, а также родительский [CI #170](https://github.com/Jaroslav-89/AutomotiveTycoon/actions/runs/53227470739). В PR #24 после CI добавлялись только документационные коммиты; проверить, что Kotlin diff остался тем же.
3. Проверить исходный код родительской ветки и актуальный head, не полагаться только на текст предыдущего чата.
4. CI #168 SUCCESS подтвердил 30-сценарную price sweep на code commit `57c34a5e2df0db4ce00e5c0d77f205640b31a6bd`. Assertion commit `73d82af7eaedff0791717ed1c1b0b4c7b25536b2` не прошёл CI #169: для PREMIUM при цене 140% спрос (178,799) всё ещё превышал выпуск (150,800), поэтому конечного запаса не возникало. Текущий code commit `cff0ce8a7aa3242532a1facac1743bcc29e81eb9` перенёс общий порог inventory assertion на 160%; CI #170 SUCCESS подтвердил price sensitivity test, `testDebugUnitTest`, `compileDebugAndroidTestKotlin` и `assembleDebug`. CI #167 был отменён concurrency при следующем push. CI #164 ранее подтвердил corrected parity branch; PR #20 таблица относится к состоянию до formula correction.
5. PR #24 (`feature/reference-offer-attractiveness-parity`) извлёк `offerAttractiveness` из resolver в общий pure helper и добавил reference formula checks: шесть профилей × восемь price/reference ratios (`0.40`, `0.70`, `0.85`, `1.00`, `1.15`, `1.30`, `1.60`, `2.50`, включая обе priceFit clamp boundaries) × пять model ages (`0`, `12`, `36`, `72`, `100` кварталов); отдельная проверка сегментного распределения на двух ECONOMY offers. CI #175 упал на compile error `Unresolved reference toMajorUnits` после выноса helper; private resolver extension перенесён в общий `QuarterEconomyMath` (commits `0ba3af3`/`077230f`). Исправленный code commit `077230fea1e752366a70d3ee5f00a65171bff847` прошёл [CI #177 SUCCESS](https://github.com/Jaroslav-89/AutomotiveTycoon/actions/runs/53230838500): оба `ReferenceOfferAttractivenessParityTest`, `testDebugUnitTest`, `compileDebugAndroidTestKotlin` и `assembleDebug` successful. Сверка ограничена нулевым specialization experience; брендовые сигналы в тесте явно нормализуются по prototype initial-brand formula. Игра распределяет целых покупателей largest-remainder методом, в отличие от prototype per-company truncation, поэтому сравнение допускает до одного покупателя на оффер.
6. После нового baseline проектировать matched scenarios с pinned prototype, отдельно выравнивая competitor roster, unit economics, exogenous cycles и accounting. Одинаковый seed между разными PRNG не является парной случайностью.
7. Market Research forecast — первый функциональный срез в Draft PR #26; дальше — объяснение факторов и forecast-vs-actual, затем AI marketing/research/R&D/investments, рост/кризисы/ценовые войны и release hardening.
8. После каждой задачи обновлять состояние, roadmap и технические/UI-документы, если они затронуты; PR оставлять Draft, merge не выполнять без прямого указания пользователя.
## Management plan and director succession checks

- Keep `QuarterOrders` as the sole quarterly command contract; annual plans add guardrails and do not duplicate product/brand orders.
- Every annual/quarterly plan validation must include year-to-date actual expenses supplied by the quarter report, not infer expenses from cash differences.
- Use `Money` for all budget amounts and reject cross-currency arithmetic.
- Manual, director-approved and AI-origin plans must share the same validator and order-preparation mapping.
- Pending or declined director proposals must never produce executable orders.
- Director replacement/removal is scheduled for the next quarter; do not mutate the active director or rewrite historical reports retroactively.
- The quarter-transition workflow must call the pending director appointment policy before generating the new period's plans.
- Do not claim R&D/capital investments execute until their engineering/factory subsystems exist.


## Quarter resolution test requirements

- Resolver input must be an explicitly approved annual+quarterly plan; pending/declined proposal payloads are never executable.
- Same GameState, approved plan and randomState must produce equal logical QuarterResolution output.
- Resolver is immutable: source GameState remains unchanged; next state advances randomState and enters REPORT.
- Money stays in the world's currency and uses checked integer/BigInteger arithmetic at rounding boundaries.
- Requested production is not actual production: test company capacity and available-cash limits separately.
- Sales cannot exceed demand or opening inventory plus actual production.
- Inventory value follows weighted-average cost; full production cash spend is distinct from COGS on units sold.
- Storage expenses reduce cash flow; inventory write-downs reduce operating profit and book value but are non-cash and must not reduce net cash flow.
- Report totals reconcile with product-level totals, operating profit and cash-flow formulas; repeated report insertion for one saveId/period is rejected.
- The same quarter cannot resolve twice. Calendar advancement requires REPORT plus a saved report and applies due director appointments before new planning starts.
- Every active non-player company must receive a deterministic policy plan from the same pre-surprise GameState as the player plan; execute it through the shared validator/executor with explicit companyId scope. Bankrupt companies must not create new offers or receive a new settlement.
- AI factory policy must be deterministic and consume no random draws; cash reserves, recurring fixed costs, upfront capex and contract duration must be tested separately.
- New line/contract capacity may enter current-quarter AI orders; construction capacity must remain unavailable until the existing factory lifecycle activates it. Capex must reduce cash flow but remain outside operating profit.
- Current limitations (one player-controlled company plus AI competitors, approximate overhead, preset production/project parameters, no detailed suppliers/components/workforce, no AI refinancing/default or credit history, Room schema v1 without future migration set; profile-driven AI plus AI R&D/new-product launch, AI capex/line/contract expansion and cash-aware borrowing/early repayment) must remain visible in docs and report warnings.
## Room persistence test requirements

- GameState snapshot round-trip preserves all AI companies, brands, products/inventory, market segments, directors/appointments, saveId and exact randomState.
- Planning-session round-trip preserves pending/accepted/edited/declined proposal responses, approved decisions, source/audit metadata and YTD spending.
- QuarterReport round-trip preserves player product/segment details, competitor aggregates and market-share reconciliation, including optional AI R&D, capital investment and AI financing fields with backward-compatible zero fallbacks.
- Slot tests cover create/list/load/delete/active-slot fallback and no cross-slot leakage.
- Instrumented Room tests cover durable reopen, atomic quarter commit and duplicate-commit rejection; emulator execution is required before claiming process-death recovery.
## Production assets test requirements

- Every company in a new world has an operational factory and at least one active line; initial capacity/costs remain equivalent to the previous quota-based baseline.
- Closed facilities and inactive lines contribute no capacity or fixed operating cost; a facility under construction contributes zero until its final construction quarter closes.
- An active contract contributes capacity and recurring quarterly fee only inside its effective period; its variable production cost uses the configured multiplier.
- Resolver processes cheaper capacity sources first, caps output by requested units, available source capacity and remaining cash, and reports own/contracted capacity/output separately.
- Building a factory or adding a line deducts the correct investment and rejects insufficient cash or assets owned by another company.
- AI capacity policy selects line, short contract or factory from the same no-surprise demand/inventory projection; protects liquidity reserves and creates no overlapping construction commitments. The full scenario set must pass `testDebugUnitTest`, `compileDebugAndroidTestKotlin` and `assembleDebug`; AI policy/resolution tests passed CI #219 on code SHA `99bae92c152a881f2bf65160abfcb754ee461950`; the non-zero capex round-trip refinement is being validated by CI #220 on `399550451a01e9cb865d3b58caddd728d6f211a8`.
- AI line/contract investments increase same-quarter production capacity, while a new factory contributes no capacity until construction completes; competitor capex is reported and round-trips through old/new report JSON.
- AI loans may fund only owned line/factory expansion; verify the smallest draw, bank-offer ranking, positive incremental contribution, 1.25× debt-service coverage, cash reserve and one-quarter construction bridge. Do not finance short manufacturing contracts or recurring operating losses.
- A new loan must increase cash and debt in the same quarter, have no payment in its origination quarter and begin the existing amortization schedule next quarter. Principal is a cash/debt movement, not an operating expense.
- Early repayment must account for the payoff fee and all other payments due; the repaid contract is excluded from that quarter's scheduled payment list.
- Reconcile AI loan proceeds, principal repaid, interest/fees, closing cash and closing debt; verify optional snapshot fields and legacy report JSON defaults.
- When the first factory is built in a legacy save, convert the old company quota into an operational legacy facility/line so no existing capacity disappears.
- GameState and QuarterReport snapshot round trips preserve production assets and source breakdown; legacy JSON without production fields must still decode using the quota fallback.
## Product development test requirements

- Project factory must compute deterministic total budgets from duration, segment and risk presets with the selected currency minor-unit scale.
- Development project must pay exact installments and reach COMPLETED only after all selected quarters and the full budget are paid.
- Risk shortfall is resolved once, only on the final paid quarter, and is reproducible from the same randomState.
- A project must PAUSE without losing progress if the current annual R&D envelope or available company cash cannot cover its next installment; it must resume automatically when both become sufficient.
- Starting a project requires PLANNING, an active player company, a player-owned brand, an approved annual plan and room in the R&D envelope/cash for all committed next installments.
- Launch is permitted only for a COMPLETED project owned by the player, adds an ACTIVE VehicleModel and updates Company.productIds.
- A pending quarterly director proposal is refreshed to include a launched product but remains PENDING; an already-approved quarterly order set must never be silently changed.
- GameState snapshots round-trip project specs, progress, status, resolved quality and launched product ID; old JSON without the project collection must decode with an empty collection.
- QuarterReport snapshots round-trip actual R&D spending; legacy reports without the new field must decode through the actual management spending fallback.

## Dynamic lending vertical

PR #18 (branch `feature/dynamic-loans`) is stacked on PR #17 / `feature/product-development`. Keep it Draft and do not merge until the user explicitly requests integration. The finance feature must be validated with unit tests for credit offers, loan schedule, quarter cash/debt accounting, early repayment and snapshot backward compatibility. Room schema v1 is unchanged because loan data is stored in existing JSON snapshot payloads.


## Market analytics vertical

PR #19 (branch `feature/market-analytics`) is stacked on PR #18 / `feature/dynamic-loans`. Keep it Draft and do not merge until the user explicitly requests integration. The analytics aggregation must filter persisted QuarterReport data by active `saveId`, preserve chronological ordering, and distinguish current `MarketState` values from realized last-quarter sales. Tests cover new-world empty state, quarter result aggregation, competitor/segment shares and the eight-quarter history window.


## Multi-year scenario regression requirements

- Long-run tests use explicit fixed seeds and record the full report sequence plus final GameState; identical state/order/seed inputs must replay identically.
- Every resolved quarter must reconcile revenue, COGS, operating profit, production cash spend, interest, principal repayment and closing cash. Bankruptcy is an explicit terminal transition.
- Production cannot exceed requests, active asset capacity or affordable cash; sales cannot exceed demand or opening inventory plus actual output.
- Player and AI sales must reconcile to industry sales; market shares must remain finite/in-range and sum to 1 when industry sales are positive. Segment preference weights must normalize to 1.
- Scenario baselines must state horizon, starting capital, profile, target segment, director/manual mode, market-research/marketing policy, production target and seed. Never compare two scenario outputs without checking these inputs.
- Reference-model metrics are not balance targets unless starting conditions and modeled mechanics are matched. Explain structural differences before tuning coefficients; preserve a pinned prototype commit and cite it in the scenario report.
- Android CI must complete `testDebugUnitTest`, `compileDebugAndroidTestKotlin` and `assembleDebug`; a pending run is not successful validation. Long-run scenario tests must also emit structured, reviewable baseline lines to standard output (`testLogging` includes `standardOut`/`standardError`), not only assertions that disappear after the run.


## Reference model calibration rules

- Pin the prototype source commit: `fbab5fd0707ba4cb573ff11b1a3005f37b82be22`; do not compare against a moving branch.
- The prototype's `productionCostRatio` multiplies actual offer price. The game must not multiply it by segment reference price.
- The game's price sensitivity is normalized as reference elasticity / 2. Reconstruct the reference affordability exponent using `8 × priceSensitivity`, preserving the clamp and price/budget ratio.
- Starting strategy, buyer budget/count, preference, brand initialization and capacity are golden-fixture inputs. Change them only with explicit source change and test updates.
- Same integer seed across engines is not paired randomness because PRNG algorithms, consumption order and state transitions differ. Compare distributions over seed sets and align exogenous inputs.
- Do not compare operating profit directly without normalizing accounting: the reference deducts full quarterly production spending immediately, while the game capitalizes unsold inventory and recognizes COGS on sale.

## Current parity baseline and next experiment

- Pinned reference commit: `fbab5fd0707ba4cb573ff11b1a3005f37b82be22`.
- CI #164 SUCCESS passed 158 unit tests, `compileDebugAndroidTestKotlin` and `assembleDebug`.
- At 40% capacity/no marketing/no research, all profile strategies show negative cumulative operating profit over 10 years; default $250m Mass Market stress remains active through Q40 with about $179.4m cash.
- Draft PR #22 adds the capacity utilization sweep (40/60/80/100%) and static-volume accounting break-even output; code commit `c8d9416e050726975e31c310d4056489d7238445` passed Android CI #165 SUCCESS.
- Review every `CAPACITY_BREAK_EVEN` log row before changing coefficients. Separate recognized COGS and fixed/holding/write-down expense from production cash spend and closing inventory. Static break-even unit price assumes actual units sold remain unchanged; a real price change modifies affordability and demand.
- Follow with a price sensitivity sweep, then matched prototype scenarios. Same-seed outcomes are not paired across engines.
- Compare ledgers after isolating production cash cost, COGS, inventory capitalization, fixed operating costs, storage and obsolescence. Only then add a matched prototype harness for common player + competitor inputs.

## Capacity utilization / break-even sweep requirements

- Cover all six strategy profiles at requested output levels 40%, 60%, 80% and 100% of current active capacity; use fixed seeds and a 40-quarter horizon.
- Keep the comparison controls explicit: player manual management, no marketing/research/R&D, no new assets, fixed starting capital, and the same market/AI resolver.
- Report requested target separately from realized utilization, because cash affordability and active production sources may reduce actual output.
- Keep production cash spend separate from COGS: unsold production remains inventory and changes cash conversion and inventory book value without immediately entering operating profit.
- Calculate static-volume break-even only as a transparent accounting diagnostic (recognized operating costs / actual sales). Do not present it as a new price recommendation or a demand forecast.
- CI #165 SUCCESS on code commit `c8d9416e050726975e31c310d4056489d7238445`: unit tests, androidTest Kotlin compilation and debug APK assembly all passed. Record the exact tested code commit and CI run before publishing conclusions.


## Capacity sweep findings and next experiment

- CI #165 passed the 24 scenarios (six profiles × 40/60/80/100%, 40 quarters). Realized utilization matched each requested target and cumulative produced units were all sold by horizon end.
- At 60%: Mass Market +$26.184m; Family -$39.217m; SUV -$167.337m; Sport -$371.003m; Premium -$657.832m; Niche -$89.902m.
- At 80%: Mass Market +$121.887m; Family +$39.344m; SUV -$123.106m; Sport -$383.912m; Premium -$744.387m; Niche -$13.758m.
- At 100%: Mass Market +$217.589m; Family +$117.905m; SUV -$79.165m; Sport -$396.822m; Premium -$830.942m; Niche +$62.385m.
- Interpret the sign and slope separately: Mass/Family/Niche have positive contribution at the tested prices and benefit from spreading fixed costs; SUV has positive but insufficient contribution; Sport/Premium worsen with volume, indicating negative variable contribution after input-cost changes.
- CI #166 passed the initial PR #23 matrix, but 80% requested output remained below player-allocated demand at every price; all output sold, so no change in realized market share or sales volume was observed. This was insufficient to estimate the full price/volume trade-off.
- Revised PR #23 uses 100% requested production and 100/120/140/160/200% of original starting price; final code commit `57c34a5e2df0db4ce00e5c0d77f205640b31a6bd`, CI #168 pending. CI #167 ran before the validation range was expanded to 200%. It now records peak inventory and inventory unit-quarters as well as sales fill rate.


## Price sensitivity sweep requirements

- Cover all six profiles at 100%, 120%, 140%, 160% and 200% of the original starting list price; request 100% active capacity over 40 quarters. The first 80%-output pass sold every produced unit and was supply-constrained.
- Recompute the planned price from original starting price each quarter so adjustments do not compound.
- Keep controls constant (USD 5bn, manual orders, no marketing/Market Research/R&D, no new assets, same seed per profile).
- Record player-allocated demand, unserved allocated demand, sales fill rate, produced/sold units, actual utilization, peak inventory, inventory unit-quarters, closing stock/book value, operating profit, market share and cash.
- Do not infer demand at a changed price from static break-even price; the resolver recomputes affordability and competitive allocation.
- Final corrected matrix requires CI #168 to pass unit tests, androidTest Kotlin compilation and debug APK assembly before publishing price/volume conclusions.


## Matched-reference fixture workflow

- Keep the pinned prototype immutable. Pin its SHA and distinguish copied-formula tests from actual reference-engine execution.
- A controlled game quarter may use an internal seam for explicit post-planning market state, per-segment demand multipliers and approved AI plans. The normal resolver must retain its existing market evolution, random consumption and AI policy.
- Record a per-company/segment ledger: offer score/share, allocated demand, requested/actual production, sales, revenue, opening/closing inventory and book value, production cash spend, COGS, storage/write-down, operating profit and net cash flow.
- Before a direct engine comparison, prove that both engines consumed identical explicit values. Equal numeric seeds are not paired events. If the reference engine cannot accept state/orders, record that API limitation and add a reference-side test adapter.
- Keep prototype-style production-expense result, game COGS operating profit and actual cash flow as separate metrics. Never tune coefficients just to make these figures equal.


### Матched Q1 fixture — проверенный результат

- Code SHA: e257973abe9e7f8ee786c87f48467de67dc52cb0; Android CI #179 SUCCESS.
- Контролируемая пара: MASS_MARKET / ECONOMY, цена USD 17,600, качество 0.62, cost ratio 0.89, мощность 8,775, стартовая ликвидность USD 250m / USD 180m, фиксированный выпуск 1,800 единиц.
- Спрос 2,095; игра распределила 1,047/1,048, reference per-company truncation даёт 1,047/1,047 и оставляет одного покупателя нераспределённым. Это различие integer allocation, не mismatch формулы спроса/привлекательности.
- Хранить отдельно prototype-style full-production-expense result, game COGS operating profit и game net cash flow.


### Матched Q1 — оба адаптера проверены

- Game code SHA `173b9d843052cabab2cdcae5000a98c588eace3d`; [Android CI #180 SUCCESS](https://github.com/Jaroslav-89/AutomotiveTycoon/actions/runs/53237076259).
- Reference code SHA `fff9a602f2168e93fd7304e4a73238a755e4dd13`; [reference CI #146 SUCCESS](https://github.com/Jaroslav-89/AutomotiveTycoonMathematicalModel/actions/runs/53237394951). [CI #144 SUCCESS](https://github.com/Jaroslav-89/AutomotiveTycoonMathematicalModel/actions/runs/53236893458) made the reference Q1 stdout ledger visible.
- Offer score and affordability match to floating-point tolerance. Demand is 2,095. Reference truncates to 1,047 / 1,047, leaving one buyer; game largest-remainder allocates 1,047 / 1,048.
- Game player breakdown (USD): revenue 18,427,200; production cash spend 28,195,200; COGS 16,400,208; fixed costs 6,523,087.50; storage 94,359.94; obsolescence 47,179.97; game operating profit -4,637,635.41; net cash flow -16,385,447.44; prototype-style full-production-expense result -16,432,627.41.
- Reference player/competitor rows (USD each): revenue 18,427,200; production cash 28,195,200; fixed costs 6,523,087.50; storage 94,359.936; obsolescence 47,179.968; simplified prototype result and cash change -16,432,627.404.
- Test adapter sets marketing/research to zero as explicit overrides; full prototype defaults include recurring values and are not matched here. Never label this as full SimulationEngine parity.


## Market Research forecast — Draft PR #26

Новая исследовательская механика должна оставаться read-only относительно фактического квартального движка. Прогноз использует общие domain helpers там, где поведение должно совпадать, и отдельный `MarketResearchForecastFactory`; не добавляй скрытые random draws или модификацию `GameState`. Любые ограничения/эвристики (фиксированные текущие макроусловия, исключение production cash constraint, модельные диапазоны без статистической калибровки) должны быть видны в UI и тестах. Первый Android CI #189 на SHA `9f9dfcc3c34f572eedf89f8532abd13736471324` выявил неверное тестовое ожидание inventory balance; тест заменён на инвариант `opening inventory + production = sales + closing inventory`. Исправленный code SHA `2443adc8249a1e34c6fb16b61a0a01b10ab0d662` прошёл [Android CI #190 SUCCESS](https://github.com/Jaroslav-89/AutomotiveTycoon/actions/runs/53239380560), включая 166 unit tests, instrumentation-test Kotlin compile и debug APK. Отдельный UI commit `f1daa6a481e14f50016cf25153400039443e1ec3` исправляет округление ±27.5% и прошёл [Android CI #191 SUCCESS](https://github.com/Jaroslav-89/AutomotiveTycoon/actions/runs/53239780815) целиком.


## AI competitor strategy requirements (Draft PR #27)

- All AI policies must use the shared pre-surprise GameState; never read the just-generated surprise, future events or hidden state.
- Policies remain deterministic and must not consume or advance `QuarterRandom`.
- Use the existing company-scoped `ManagementPlanExecutor`; do not introduce a weaker AI-only validation or settlement route.
- Market calculations should reuse shared affordability, attractiveness and weighted-allocation helpers when estimating demand.
- Requested production must account for current inventory and available company capacity. Zero demand or stock covering the target supply must not create additional output.
- Marketing and Market Research commitments must be cash-aware, included in annual spending limits and represented in normal quarter settlement.
- Add tests for strategic differentiation, stock/demand response, cash constraints, determinism and cross-company ownership.
- AI R&D and new-product launch now use the existing `VehicleDevelopmentProject` lifecycle and common quarter settlement (Draft PR #28). Further AI factory/capacity investment, contract expansion and lending still require their own explicit domain contracts and tests; do not smuggle capex/loan actions into `QuarterOrders`.


### AI policy CI note (2027-01-02)

Android CI #195 on AI code SHA `0060e75c5546c1f9ca1ec3189e2a82887c285fa9` stopped at Kotlin compilation: `allocateMarketingByBrand` returned a List where a Map was declared, and the standalone Kotlin `object` incorrectly contained a nested companion object. Those issues were corrected in `324b96c1c5f2db17bb1c6d9ab8b9570a7462140d`; CI #196 then found that `associate` was called on the Map instead of its entries. This is corrected by `entries.associate` in `7185a63b6286b3dbf28bb3cd408c0df9b72e9661`; Android CI #197 is queued. The test/feature status must be tied to the latest code SHA, not documentation-only descendants.


## AI Product Development requirements (Draft PR #28)

- AI development decisions are deterministic and use only pre-surprise GameState; no policy may read future market shocks.
- Reuse `VehicleDevelopmentProjectFactory`, `VehicleDevelopmentProject`, and the ordinary quarter R&D settlement. Do not fork the player R&D money/quality/duration rules.
- Only one unlaunched project per competitor in this first stage; cap active product portfolio at three.
- Project selection must use uncovered segments, current potential buyers/preferences, offer competition and StrategicProfile; no project when no uncovered demand exists.
- Quarterly AI R&D commitments are cash-based (2% opening cash). The settlement rechecks available cash after mandatory costs, pauses without losing progress when underfunded, and resumes when funds recover. Do not describe this as a persisted annual AI YTD ledger.
- Completed AI models auto-launch into the same Company/Product/GameState maps and become market offers from the next quarter. Player launch stays manual.
- Competitor R&D spend is present in QuarterReport and its JSON snapshot. New snapshot values must remain optional/defaulted so old report JSON still decodes; no Room schema migration is expected for this field.
- Market analytics separate project pipeline from active vehicle offers and distinguish actual completed-quarter R&D spend from future budgets.
- Matched-reference test inputs deliberately suppress AI project creation/auto-launch; keep controlled fixtures deterministic and unchanged.
- Tests must cover profile decisions, cash/portfolio/market constraints, full funding → completion → launch, competitor report values and legacy/current report snapshot round-trips.


### AI R&D vs historical economic regression suites (Draft PR #28)

The normal gameplay resolver always enables AI R&D and auto-launch. Matched-reference tests suppress it because they inject controlled competitor plans. The historical price-sensitivity sweep also uses the explicit internal `resolveWithoutAiProductDevelopmentForRegression` path to retain its old fixed-roster price-only purpose; this is not a gameplay toggle. Do not weaken the 40-quarter assertions or tune coefficients to accommodate the new competitor portfolio. AI R&D has separate tests for profile selection, cash-limited quarterly funding, pause/resume-compatible state, completion, launch, market visibility and JSON report persistence.


### AI Product Development CI result (Draft PR #28)

The initial AI R&D code SHA `cc67ab5fa41c105aed7418ec37c3c1bb4da2b989` introduced no failed new-feature tests; all new policy, lifecycle, analytics and snapshot tests passed. It changed the fixed-roster assumptions of the historical price-only regression, which failed its 40-quarter horizon. The price sweep now opts into `resolveWithoutAiProductDevelopmentForRegression` to isolate the historical price/demand/inventory question. Normal gameplay `resolve()` still enables AI R&D. The corrected code SHA `814d6f4f92d72366a8f66bdaaa594f1484cec11f` passed [Android CI #212 SUCCESS](https://github.com/Jaroslav-89/AutomotiveTycoon/actions/runs/53242892339): full unit tests, androidTest Kotlin compilation, debug APK assembly and full job.


## AI competitor financing requirements (Draft PR #30)

- Financial policies are PLANNING-only, company-scoped, deterministic and use only pre-surprise GameState; no new random draws.
- Prefer cash-funded productive expansion. Compare current bank offers and draw only the minimum eligible amount; credit is restricted to owned production lines and factories, never temporary manufacturing contracts or recurring operating losses.
- Check debt-service coverage against projected incremental contribution and new fixed costs, including protected liquidity and construction bridge reserve.
- Do not originate and early-repay debt in the same quarter. Existing active loans continue their scheduled amortization.
- New origination must not charge interest or principal in its issue quarter. Scheduled payments start next quarter through the existing LoanContract logic.
- Early repayment must compare interest saved with the fee, preserve operating reserve and other due payments, close the loan, skip its scheduled installment for that quarter and avoid double principal deduction.
- CompetitorQuarterResult and optional QuarterReport snapshot fields must reconcile proceeds, principal, interest/fees and closing debt. Legacy report JSON without these fields defaults to zero. No GameState or Room schema change is expected.
- Tests must cover bank selection/cost, minimum draw, no borrowing for contracts, unprofitable expansion rejection, high-rate early repayment, reserve protection, resolver cash/debt reconciliation, MarketAnalytics report-to-screen mapping and persistence.
- Core AI finance policy/resolver tests passed full Android CI #230 on SHA `14ce2fa065fa8cf1f004eaeb0d6a870d63e85b26`; final MarketAnalytics assertion passed full Android CI #231 on SHA `7a8c9d70ec957694fc91451d4f2454c68c3fe200`.
- Normal QuarterResolutionEngine.resolve() enables AI financing; matched-reference and fixed-roster historical regressions explicitly suppress it along with AI product development and factory investment.


## Parallel sibling PR validation and integration rules

A child workstream must inspect current integration base SHA, open PRs, sibling changes and CI state; create only its own branch from current integration HEAD; keep changes within the assigned feature package; avoid shared-kernel changes; add deterministic tests; create a Draft PR into feature/player-first-integration; report exact base/tested SHAs; never merge its PR or push directly to the shared integration branch.

The coordinator integrates W1 → W2 → W3 → W4 → W5 → W6 one at a time, connects shared GameState/quarter/Room/navigation contracts, runs the full Gradle pipeline and inspects completed CI logs. Internal inclusion into feature/player-first-integration does not authorize merging umbrella PR #31 into feature/ai-competitor-financing, dev or main.
