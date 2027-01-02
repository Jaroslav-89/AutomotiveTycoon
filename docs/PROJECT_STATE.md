# Project State

Последнее обновление: 2027-01-02

## 1. Назначение

Этот документ — точка восстановления контекста разработки. Он фиксирует фактическое состояние репозитория, принятые решения, выполненные задачи и ближайшие шаги.

## Актуальный статус на 2027-01-02

### Новое продуктовое направление — Player-first и параллельная разработка

С 2027-01-02 основной приоритет меняется: в первую очередь развиваем возможности игрока управлять собственной автомобильной компанией. AI-конкуренты остаются конкурентной средой. Новая интеграционная база — feature/player-first-integration, umbrella Draft PR #31 поверх текущей вершины feature/ai-competitor-financing (PR #30).

Первая волна независимых workstreams: управление производственными активами игрока; рост компании/стартовые сценарии/лицензии/партнёрства; инженерия и жизненный цикл автомобилей; собственная гоночная команда. Вторая волна: расширенные финансы/корпоративное развитие; директор/управленческая и финансовая аналитика.

Подробные границы владения файлами, интеграционный контракт и готовые промты: docs/PARALLEL_DEVELOPMENT_PLAN.md. Shared GameState, QuarterResolutionEngine, QuarterReport/Orders, Room persistence, app navigation/DI и global MarketAnalytics принадлежат только координирующему чату. Параллельные чаты реализуют feature-owned пакеты и передают integration notes. Все sibling Draft PR направляются в feature/player-first-integration; в dev/main ничего не интегрировать без согласования.


### AI Financial Management — кредитование и управление долгом AI-конкурентов (Draft PR #30)

- Current branch: feature/ai-competitor-financing; Draft PR #30 stacked on Draft PR #29 / feature/ai-competitor-factory-investment. Core financing code/test SHA 14ce2fa065fa8cf1f004eaeb0d6a870d63e85b26 passed [Android CI #230 SUCCESS](https://github.com/Jaroslav-89/AutomotiveTycoon/actions/runs/53248011665), including testDebugUnitTest, compileDebugAndroidTestKotlin, assembleDebug and the complete job. Final test SHA 7a8c9d70ec957694fc91451d4f2454c68c3fe200 adds a MarketAnalytics integration assertion for credit proceeds, repayments, interest, debt and credit profile; [Android CI #231 SUCCESS](https://github.com/Jaroslav-89/AutomotiveTycoon/actions/runs/53249024030) passed the full job on that final test SHA, including the MarketAnalytics debt/credit/quarterly-flow integration assertions.
- CI #226 on an earlier intermediate head exposed a duplicate loanProceeds argument in CompanyQuarterSettlement; this was removed before the successful SHA #230. The final feature branch head may be newer because of documentation-only commits; keep the code/test SHA distinct.
- Added deterministic PLANNING-only AiFinancialManagementPolicy for active AI competitors. It uses existing LoanOfferGenerator / LoanContract, cash-first investment decisions, smallest eligible draw and offer sorting by estimated total interest. Credit funds only owned line/factory expansion, never short contracts or recurring operating losses.
- A financed investment is allowed only when projected incremental contribution covers the next scheduled payment plus new recurring fixed costs with 1.25× coverage, while preserving the existing cash reserve and a construction-bridge payment for a new plant.
- When no new investment/loan is suitable, AI may early repay one expensive loan if total expected future interest savings exceed the early repayment fee and post-payoff liquidity still covers the protected reserve and other payments due. The paid-off loan is removed from scheduled servicing in that quarter; no duplicate principal repayment.
- New loans originate in normal quarter settlement and begin scheduled amortization in the following quarter. Cash flow/debt reconciliation includes loan proceeds, scheduled/early principal, interest and early repayment fee. Competitor QuarterReport adds optional loanProceeds, loanPrincipalRepaid, interestExpense, closingDebt; older report JSON defaults missing fields to zero.
- Market analytics/UI show live debt, credit score/rating, active loan count and the latest AI loan proceeds, principal repayments and interest/fees. Player uses the existing loan use cases; the UI labels player debt servicing separately from AI loan origination.
- Added six policy tests (productive minimum borrowing, no short-term contract loan, reject unprofitable expansion, best early repayment, preserve reserve, player/phase isolation), two resolver integration tests (origination and early repayment without double principal), non-zero financing snapshot round-trip assertions and a MarketAnalytics integration assertion. CI #230 passed the core financing suite; CI #231 SUCCESS on SHA 7a8c9d70ec957694fc91451d4f2454c68c3fe200 confirms the final analytics assertions, all unit tests, androidTest Kotlin compile and debug APK assembly.
- No new GameState fields or Room schema migration. Matched-reference and historical price-only regression paths explicitly suppress AI financial decisions alongside AI product/factory automation.
- Remaining: refinancing, restructuring, partial repayment, arrears/default, credit history, asset sales/closure, entry/exit and long-horizon strategic learning.

### Parent — AI Factory Investment (Draft PR #29)

- Parent branch: feature/ai-competitor-factory-investment; Draft [PR #29](https://github.com/Jaroslav-89/AutomotiveTycoon/pull/29), stacked on Draft PR #28 / feature/ai-competitor-product-development.
- Code/test SHA 399550451a01e9cb865d3b58caddd728d6f211a8 passed [Android CI #220 SUCCESS](https://github.com/Jaroslav-89/AutomotiveTycoon/actions/runs/53245775765): full unit tests, androidTest Kotlin compilation, debug APK assembly and full job. The strengthened persistence test round-trips non-zero $12m capex.
- AI factory policy and settlement details are retained below as the parent feature state; PR #30 layers financing on top without changing factory decision presets or player asset use cases.

### Parent — AI Product Development (Draft PR #28)

- Parent branch: `feature/ai-competitor-product-development`; Draft [PR #28](https://github.com/Jaroslav-89/AutomotiveTycoon/pull/28), based on Draft PR #27 / `feature/ai-competitor-strategies`; open, Draft, unmerged.
- AI development policies, project financing, automatic launch, Market UI and backward-compatible report field passed [Android CI #212 SUCCESS](https://github.com/Jaroslav-89/AutomotiveTycoon/actions/runs/53242892339) on code/test SHA `814d6f4f92d72366a8f66bdaaa594f1484cec11f`. Full job passed unit tests, androidTest Kotlin compile and debug APK assemble.
- One active unlaunched project per AI company, up to three active portfolio vehicles; deterministic profile choice and 2%-of-cash quarterly R&D budget. Pauses without losing progress if not affordable. Player launch flow remains manual.
- No GameState persistence fields or Room schema migration.

### Parent — profile-driven AI competitor strategies (Draft PR #27)

- Parent branch: `feature/ai-competitor-strategies`; Draft [PR #27](https://github.com/Jaroslav-89/AutomotiveTycoon/pull/27), base Draft PR #26 / `feature/market-research-forecast`.
- Initial code commits failed CI #195/#196 at Kotlin compile; the issues were fixed in `7185a63b6286b3dbf28bb3cd408c0df9b72e9661`, which passed [Android CI #197 SUCCESS](https://github.com/Jaroslav-89/AutomotiveTycoon/actions/runs/53241311088).
- AI profiles drive stable segment-relative pricing (quarterly price step max ±1.5%), demand-/inventory-based output, brand marketing, Market Research tier and cash-aware spending. The policy is deterministic, uses the pre-surprise GameState and the shared company-scoped ManagementPlanExecutor.
- Total marketing + Market Research commitments are capped at 2% current cash; research tier can be downgraded when cash is low. No economic coefficient tuning.


### Historical parent snapshot — profile-driven AI competitor strategies at PR #27

The active PR #27 scope is now extended by AI Product Development in the current PR #28 block above. The following records the parent feature state before AI R&D was added.

- Parent branch: `feature/ai-competitor-strategies`; Draft [PR #27](https://github.com/Jaroslav-89/AutomotiveTycoon/pull/27), stacked on Draft PR #26 / `feature/market-research-forecast`.
- Initial code SHA `0060e75c5546c1f9ca1ec3189e2a82887c285fa9` failed Android CI #195 at Kotlin compilation (marketing map returned a List instead of Map; constants used an invalid nested companion object). Both compile errors were fixed. Code SHA `324b96c1c5f2db17bb1c6d9ab8b9570a7462140d` failed CI #196 at compilation because `associate` was called on a Map instead of its entries. Fixed with `entries.associate` in current code SHA `7185a63b6286b3dbf28bb3cd408c0df9b72e9661`; Android CI #197 is queued. Do not mark the feature validated until the exact run finishes.
- Replaced one-size-fits-all price/75%-capacity orders with a deterministic profile-driven policy for MASS_MARKET, FAMILY, SUV, SPORT, PREMIUM and NICHE.
- Prices move toward the profile's stable segment-relative target, with a maximum quarterly step of ±1.5%; the target receives a limited affordability correction and does not compound indefinitely.
- The policy estimates no-surprise segment demand with the same affordability, offer-attractiveness and weighted-allocation helpers as quarter resolution. Production targets cover expected demand plus a profile/research-dependent stock buffer, less opening inventory, capped by available capacity.
- Profiles choose their own stock buffers, marketing cash share and preferred MarketResearchLevel. Marketing budgets are distributed by expected brand demand; research is automatically downgraded when its commitment exceeds 1.2% of current cash.
- Total marketing + research commitments are capped at 2% of current cash. The plan sets matching annual ceilings and still passes the shared company-scoped ManagementPlanExecutor.
- AI decisions remain deterministic and use only the shared pre-surprise GameState; no random draws, hidden future inputs, new persistence fields or Room migrations.
- New tests cover plan determinism/executor validation, different profile prices/research/marketing, stock-driven production reduction, zero-demand output stop and cash-constrained spending.
- Remaining after this parent feature: AI factory/line expansion, contract-manufacturing decisions, AI borrowing and strategic portfolio lifecycle/entry/exit.


### Market Research forecast — Draft PR #26

- Current branch: `feature/market-research-forecast`; Draft [PR #26](https://github.com/Jaroslav-89/AutomotiveTycoon/pull/26), stacked on Draft PR #25 / `feature/matched-reference-scenarios`.
- Initial code SHA `9f9dfcc3c34f572eedf89f8532abd13736471324` failed Android CI #189 on one invalid test expectation for non-zero closing inventory; 165 tests completed and only `forecastUsesApprovedProductionPlanToEstimateSalesAndInventory` failed. The test now checks the inventory reconciliation identity. Corrected code SHA `2443adc8249a1e34c6fb16b61a0a01b10ab0d662` passed [Android CI #190 SUCCESS](https://github.com/Jaroslav-89/AutomotiveTycoon/actions/runs/53239380560): 166 unit tests, `compileDebugAndroidTestKotlin`, `assembleDebug` and full job. Follow-up UI formatting commit `f1daa6a481e14f50016cf25153400039443e1ec3` preserves the fractional ±27.5% BASIC band and passed [Android CI #191 SUCCESS](https://github.com/Jaroslav-89/AutomotiveTycoon/actions/runs/53239780815), including all 166 tests, `compileDebugAndroidTestKotlin`, `assembleDebug` and full job.
- Added `MarketResearchForecastFactory`: computes planning-phase demand using the same affordability, offer-attractiveness and weighted-allocation helpers as the quarter engine; applies planned player prices/output and deterministic current AI price/output policy.
- Forecast distinguishes approved player plan, pending director proposal and current-portfolio baseline. Declined proposals are ignored.
- Segment/total estimates include market demand and an uncertainty band, player allocated demand/sales, production, opening/expected closing inventory, revenue, expected-demand share and shortage/excess supply warnings.
- Existing research levels are now consumed: NONE/BASIC/ADVANCED/PREMIUM forecastAccuracy values 20/45/72/90% map to displayed model bands ±40/±27.5/±14/±5%. These bands are an information-design heuristic, not statistically calibrated confidence intervals.
- Forecast is a read-only planning estimate. It does not change demand, actual quarter resolution, AI, RNG or economic coefficients. It holds current market and competitor assumptions fixed and excludes future shocks and production cash constraints.
- Unit tests cover narrowing bands without changing the central estimate, the effect of approved production on expected sales/inventory, MarketAnalytics integration and phase gating.
- No Room schema changes are required; forecast is derived from GameState plus the current planning session.


### Matched reference scenarios — Draft PR #25

- Current branch: `feature/matched-reference-scenarios`; Draft PR #25 stacked on Draft PR #24 / `feature/reference-offer-attractiveness-parity`. Base SHA: `890b9f251b50c13ef8123349b9dcaf5ded727e91`. Latest code-tested SHA: `173b9d843052cabab2cdcae5000a98c588eace3d`.
- Game-side internal seam: `MatchedQuarterResolutionInputs` + `QuarterResolutionEngine.resolveWithMatchedInputs`. It injects the post-planning market, one demand multiplier per segment and an explicit approved plan for each active competitor. Normal `resolve()` retains existing market evolution, demand surprise draws, persisted SplitMix64 and AI policy.
- Matched setup: player + one MASS_MARKET AI, two ECONOMY offers; reference-aligned brands; USD 17,600 price, quality 0.62, cost ratio 0.89; 3,000 ECONOMY buyers; budget USD 20,000; raw elasticity 1.75 / game sensitivity 0.875; inputCostIndex 1.0; demand multiplier 1.0; capacity 8,775 each; opening cash USD 250m / USD 180m; fixed output 1,800 each. Both production lines use capacity × 165 fixed-cost basis.
- [Android CI #180 SUCCESS](https://github.com/Jaroslav-89/AutomotiveTycoon/actions/runs/53237076259) tested code SHA `173b9d843052cabab2cdcae5000a98c588eace3d`; `testDebugUnitTest`, `compileDebugAndroidTestKotlin`, `assembleDebug` and the complete job passed. The log emits the full cost breakdown.
- Game Q1: affordability 0.6984652160; market demand 2,095; game allocation 1,047 / 1,048; production 1,800 each; sales 1,047 / 1,048; inventory 753 / 752. Player revenue USD 18.4272m; production cash USD 28.1952m; COGS USD 16.400208m; inventory book value USD 11.74781203m; fixed cost USD 6.5230875m; storage USD 94,359.94; obsolescence USD 47,179.97; zero marketing/research/R&D/interest/principal; game COGS operating profit -USD 4.63763541m; net cash flow -USD 16.38544744m; prototype-style full-production-expense result -USD 16.43262741m.
- Companion reference adapter: [Mathematical Model Draft PR #11](https://github.com/Jaroslav-89/AutomotiveTycoonMathematicalModel/pull/11), branch `feature/controlled-quarter-reference-fixture`, base pinned commit `fbab5fd0707ba4cb573ff11b1a3005f37b82be22`, latest tested code SHA `fff9a602f2168e93fd7304e4a73238a755e4dd13`. It extracts the prototype offer score into `MarketEconomy.offerAttractiveness` and composes pinned pure market/brand/director stages.
- [Reference CI #146 SUCCESS](https://github.com/Jaroslav-89/AutomotiveTycoonMathematicalModel/actions/runs/53237394951) validated the strengthened reference adapter assertions and full workflow on SHA `fff9a602f2168e93fd7304e4a73238a755e4dd13`. [CI #144 SUCCESS](https://github.com/Jaroslav-89/AutomotiveTycoonMathematicalModel/actions/runs/53236893458) provided the visible `REFERENCE_MATCHED_Q1` job-log ledger; [CI #141 SUCCESS](https://github.com/Jaroslav-89/AutomotiveTycoonMathematicalModel/actions/runs/53236363339) validated the initial adapter and long-run suites.
- Reference per-company Q1: same offer score and affordability; demand 2,095; truncation allocates 1,047 / 1,047 and leaves one buyer unallocated; production/sales/inventory 1,800 / 1,047 / 753; revenue USD 18.4272m; production cash USD 28.1952m; fixed overhead USD 6.5230875m; storage USD 94,359.936; obsolescence USD 47,179.968; prototype result and simplified cash change -USD 16.432627404m.
- The reference adapter sets marketing and research expenses to zero as explicit test inputs to match the game's no-spend plan. The full prototype defaults instead add recurring base marketing and AI research expenses; this is a known management/accounting override, not full production-runner parity. The adapter bypasses the private full-engine macro/AI/random/refresh/entry orchestration. The original pinned reference SHA remains unchanged.
- Accounting bridge: the game recognizes weighted-average COGS on the 1,047 sold units and capitalizes the remaining 753 units (USD 11,794,992 before write-down); therefore game operating profit is about USD 11.794992m higher than the prototype-style full-production-expense result. Game cash flow is about USD 47,179.97 higher than the prototype simplified cash change because the game treats inventory obsolescence as non-cash.



Этот блок и `docs/ROADMAP_TO_PLAYABLE_GAME.md` имеют приоритет над более ранними историческими записями ниже.

- **Предыдущая feature-ветка:** `feature/reference-offer-attractiveness-parity`, Draft PR #24 stacked поверх `feature/price-sensitivity-analysis` (Draft PR #23). Текущая ветка и PR #25 зафиксированы в актуальном блоке выше. Code commits: helper refactor `1f75baa00236ada2681c1bb3e8531c966504487e` + resolver wiring `6b7424d26a56b753d957527f268acf949a9fb9c8`; latest code commit `077230fea1e752366a70d3ee5f00a65171bff847` (shared Money conversion wiring; test matrix commit `8a3dbb71f0cf5a48f3836a0ef19ec573f0f5d47c`); документационные коммиты добавляются после них. CI #175 выявил compile error: вынесенный helper не видел private `Money.toMajorUnits()` extension из resolver; extension перенесён в общий `QuarterEconomyMath`. Исправленный code commit `077230fea1e752366a70d3ee5f00a65171bff847` прошёл [CI #177 SUCCESS](https://github.com/Jaroslav-89/AutomotiveTycoon/actions/runs/53230838500): оба parity tests, весь `testDebugUnitTest`, `compileDebugAndroidTestKotlin` и `assembleDebug`. Родительская PR #23 завершена по текущему scope: price sweep из 30 сценариев прошёл CI #168, а corrected inventory threshold assertions прошли CI #170 SUCCESS на code commit `cff0ce8a7aa3242532a1facac1743bcc29e81eb9`. CI #169 выявил неправильный тестовый порог 140% для PREMIUM (не ошибку движка); общий порог исправлен на 160%. CI #167 был отменён concurrency, первый supply-constrained проход прошёл CI #166, PR #22 capacity sweep прошёл CI #165.
- **Стек:** `feature/matched-reference-scenarios` (Draft PR #25, base feature/reference-offer-attractiveness-parity) → `feature/reference-offer-attractiveness-parity` (Draft PR #24) (Draft PR #24, base `feature/price-sensitivity-analysis`) → `feature/price-sensitivity-analysis` (Draft PR #23, base `feature/capacity-break-even-analysis`) → `feature/capacity-break-even-analysis` (Draft PR #22, base `feature/reference-model-parity`) → `feature/reference-model-parity` (Draft PR #21, base `feature/multi-year-balance`) → `feature/multi-year-balance` (Draft PR #20, base `feature/market-analytics`) → `feature/market-analytics` (#19) → `feature/dynamic-loans` (#18) → `feature/product-development` (#17) → `feature/production-assets` (#16) → `feature/room-persistence` (#15) → `feature/ai-competitor-market` (#14) → `docs/playable-game-roadmap` (#13).
- **Статус PR:** PR #15–#25 остаются OPEN/Draft, `merged=false`; PR #25 → #24 → #23 → #22 → #21 — текущая верхушка стека. Слияния не выполнялись.
- **Pinned reference:** `AutomotiveTycoonMathematicalModel@fbab5fd0707ba4cb573ff11b1a3005f37b82be22`; detailed parity contract — `docs/REFERENCE_MODEL_PARITY.md`.
- **Промт для следующего чата:** `docs/NEXT_CHAT_PROMPT.md` содержит актуальную точку входа, проверяемые SHA/CI, ограничения parity и последовательность следующего matched-scenario этапа.
- **Последняя завершённая Android CI:** [run #179 SUCCESS](https://github.com/Jaroslav-89/AutomotiveTycoon/actions/runs/53235907337), code SHA e257973abe9e7f8ee786c87f48467de67dc52cb0; testDebugUnitTest, compileDebugAndroidTestKotlin, assembleDebug и все workflow steps прошли. CI #178 SUCCESS подтвердил первый Q1 fixture на SHA 644a1ee63f33361464cba0a4b6be816b9f88847e. PR #24 code baseline — CI #177 SUCCESS на 077230fea1e752366a70d3ee5f00a65171bff847.
- **Предыдущий CI #163:** сценарная матрица и affordability test прошли; общий run не прошёл только capacity fixture test из-за усечения ожидаемого Double. Исправление fixture на `roundToLong()` проверено run #164.
- **`main` и `dev`:** остаются на исходном scaffold SHA `b609e45af32d53e500c01376e4d06ff503edeed7`; stacked-цепочка не интегрирована в `dev`.
- **Уже реализовано:** создание мира игрока и четырёх AI-компаний; директорские предложения и ручное управление; детерминированные AI-планы и конкурентный квартальный расчёт; Room save slots и атомарное сохранение квартала; собственные заводы/линии, строительство и временные контракты; проекты разработки моделей с R&D-траншами и отдельным запуском; динамические предложения трёх банков, фиксированные кредитные договоры, поквартальная амортизация и досрочное погашение; Market screen с макроэкономикой, сегментами, конкурентами, модельными предложениями и историей долей.
- **Parity correction:** unit production cost для player и стартовых AI теперь равна actual `listPrice × productionCostRatio`; affordability использует `8 × normalized priceSensitivity`. Golden tests закрепляют все шесть profile calibrations, пять сегментов, брендовые сигналы, AI cost ratios и восемь price/budget ratios.
- **Offer-attractiveness parity (PR #24):** формула из квартального resolver вынесена в общий helper `QuarterEconomyMath.offerAttractiveness`; тест готовит reference-aligned brand signals и проверяет шесть профилей × восемь price/reference ratios (`0.40`, `0.70`, `0.85`, `1.00`, `1.15`, `1.30`, `1.60`, `2.50`; крайние точки проверяют обе clamp boundaries) × пять возрастов модели (`0`, `12`, `36`, `72`, `100` кварталов). Отдельно проверяется within-segment allocation для двух ECONOMY offers с погрешностью не более одного покупателя. Ограничение: specialization learning проверяется только при нулевом опыте (factor 1.0); multi-year engine parity не заявляется.
- **Post-correction long-run baseline:** при 40% capacity и 5 млрд USD cumulative operating profit отрицательна у всех шести профилей; default-capital MASS_MARKET stress run остаётся ACTIVE после 40 кварталов с $179.4 млн cash. Это только один режим загрузки, не итоговая оценка стратегий.
- **Что ещё блокирует playable release:** выполнить matched сравнение game resolver с pinned prototype с согласованием учета запасов/COGS, количества конкурентов, AI, циклов и случайных событий; проверить рост, кризисы, expansion, R&D и кредиты; реализовать полноценные Market Research/AI прогнозы и plan-vs-actual explainability; завершить instrumented/UI tests и Room recovery на эмуляторе.
- **Важное ограничение:** parity исправляет две общие формулы и стартовые параметры, но не делает два quarter engines идентичными. Одинаковый integer seed не задаёт парную случайность между разными PRNG и разным порядком потребления random values.
- **Сверка с первоначальными идеями:** директор/ручной режим, контрактное производство, разные сроки разработки, базовые кредиты и базовая аналитика рынка реализованы; быстрое развитие небольшой компании требует дальнейшей проверки на разных загрузках; гоночная команда остаётся после MVP.
## 2. Репозиторий и ветки

- Репозиторий: https://github.com/Jaroslav-89/AutomotiveTycoon
- Основная стабильная ветка: `main`.
- Интеграционная ветка разработки: `dev`.
- Базовый commit исходного Android scaffold: `b609e45af32d53e500c01376e4d06ff503edeed7`.
- Документационная ветка: `feature/project-foundation-and-game-spec`.
- Ветка настройки CI: `feature/android-ci` (stacked поверх документационной ветки).
- Ветка адаптивной UI-оболочки: `feature/adaptive-game-shell` (stacked поверх CI-ветки).
- Ветка доменной основы: `feature/game-state-domain-foundation` (stacked поверх UI-оболочки).
- Ветка продукта и квартальных заказов: `feature/product-quarter-order-contract` (stacked поверх доменной основы).
- Ветка архитектурного перехода: `feature/clean-architecture-foundation` (stacked поверх PR #5).
- Ветка доменного контракта руководства: `feature/director-management-contract` (stacked поверх PR #6).
- Ветка создания новой игры: `feature/new-game-flow` (stacked поверх PR #7).
- Ветка годового/квартального управления и смены директора: `feature/annual-quarter-management` (stacked поверх PR #8).
- Ветка генератора предложений директора: `feature/director-proposal-generation` (stacked поверх `feature/annual-quarter-management`).
- Ветка экрана рассмотрения годовых и квартальных планов: `feature/management-proposal-review` (stacked поверх `feature/director-proposal-generation`).
- Ветка первого квартального движка и отчёта: `feature/quarter-resolution-engine` (stacked поверх `feature/management-proposal-review`).
- Ветка конкурентного рынка и AI-компаний: `feature/ai-competitor-market` (stacked поверх документационного PR #13).
- Ветка Room persistence и save slots: `feature/room-persistence` (stacked поверх `feature/ai-competitor-market`, Draft PR #15).
- Разработка ведётся через feature branches и Draft PR.

## 3. Текущее состояние приложения

- Android application на Kotlin и Jetpack Compose.
- Архитектура: feature-first Clean Architecture в одном Gradle-модуле, MVVM, Navigation Compose, Koin и Coroutines/Flow.
- Package/applicationId: `com.jaroapps.automotivetycoon`.
- В репозитории есть Gradle Kotlin DSL, Version Catalog и Gradle Wrapper.
- Используются Gradle 9.6.0 и Gradle daemon JDK 25 (зафиксировано в `gradle/gradle-daemon-jvm.properties`).
- Android compile SDK и target SDK заданы как API 37; min SDK — 26.
- Демонстрационный Greeting удалён; реализована адаптивная игровая оболочка на Compose.
- Реализованы разделы «Штаб-квартира», «Рынок», «Продукты», «План», «Операции» и «Финансы».
- Навигация реализована через Navigation Compose. Нижняя панель используется при ширине окна меньше 600 dp, боковая Navigation Rail — при ширине от 600 dp.
- Штаб-квартира отделена в feature/headquarters/presentation и использует HeadquartersViewModel + StateFlow.
- Реализован экран новой игры с настройкой названия компании/бренда, стратегического профиля, сегмента, стартового капитала и директора/ручного режима.
- NewGameFactory создаёт валидный начальный GameState: компанию игрока и четыре AI-компании, каждая со своим брендом/моделью, рынок из пяти сегментов и каталог семи архетипов директоров; директор назначается только компании игрока, пустой выбор включает её ручное управление.
- Приложение использует RoomGameRepository как общий persistence adapter для игровых миров, сессий управления и истории отчётов; InMemoryGameRepository оставлен для unit tests.
- Штаб-квартира отображает фактические данные активного GameState, загружаемого из Room при запуске. Выручка и прибыль пока показываются прочерками, пока не завершён первый квартал.
- Есть шаблонные unit и instrumented tests.
- Добавлен GitHub Actions workflow `.github/workflows/android-ci.yml`: unit tests и debug build.
- Первая попытка CI остановилась до Gradle из-за package ID `platforms;android-37`. После исправления на `platforms;android-37.0` и установки Build-Tools 37.0.0 повторный запуск #2 завершился успешно: unit tests и debug APK build прошли.
- Реализована доменная основа: деньги с точной целочисленной арифметикой, календарь, сегменты, компании, бренды, макроэкономика и GameState с проверкой связей.
- Добавлена модель VehicleModel и связь продукта с брендом и компанией.
- Добавлены QuarterOrders, уровни исследования рынка, цены/планы выпуска по продуктам и бюджеты маркетинга по брендам; валидация проверяет владение, статус продукта, фазу хода, валюту и допустимость значений.
- Общие доменные модели находятся в core/domain/model; квартальные заказы и их валидация — в feature/quarter/domain/model.
- Добавлены семь архетипов директоров, нормализованные характеристики, nullable-связь Company.directorId и каталог directors в GameState; отсутствие директора означает ручное управление.
- Unit tests модели продукта и квартальных заказов, а также debug build прошли CI run #8.
- Реализованы генератор и экран «План управления»: годовые и квартальные рекомендации можно принять, изменить или отклонить, либо задать решения вручную. Квартальные формы редактируют цену/выпуск по моделям и маркетинг по брендам. Текущий QuarterResolutionEngine рассчитывает общий конкурентный рынок игрока и четырёх AI-компаний: спрос, выпуск, продажи, запасы, деньги и доли рынка. AI-политика использует StrategicProfile для цены, выпуска, маркетинга, исследований и R&D-проектов новых моделей; новые AI-модели запускаются автоматически после завершения проекта. Планирование и история кварталов сохраняются в Room; физические заводы и кредитные договоры ещё отсутствуют.
- Приложение должно поддерживать портретную и альбомную ориентации. Не включать принудительную ориентацию.

## 4. Выполнено

- [x] Проверен доступ к новому GitHub-репозиторию.
- [x] Изучена структура начального Android-проекта и ключевые Gradle-конфигурации.
- [x] Создана ветка `dev` от исходного commit `main`.
- [x] Создана feature-ветка `feature/project-foundation-and-game-spec`.
- [x] Подготовлены базовые игровые и технические спецификации (Game Design, UX/UI, Technical Architecture, README и workflow).
- [x] Создана feature-ветка `feature/android-ci` поверх документационной ветки.
- [x] Добавлен Android CI workflow для unit tests и debug APK.
- [x] Подтверждён успешный запуск CI после исправления Android SDK package ID.
- [x] Реализован первый частичный конкурентный вертикальный срез: новая игра → решения игрока/AI → общий конкурентный квартальный расчёт → отчёт с долями рынка → следующий квартал. Полный playable vertical slice ещё не завершён: см. `docs/ROADMAP_TO_PLAYABLE_GAME.md`.
- [x] Зафиксирован доменный контракт директора и жизненного цикла управленческих предложений; CI run #19 — SUCCESS: https://github.com/Jaroslav-89/AutomotiveTycoon/actions/runs/53174503395 (commit `3ae76ad7c9a5b0b14d098c7d434ac9d3dce6d565`).
- [x] Проверить продуктовую модель и QuarterOrders в CI run #8 и открыть Draft PR #5.
- [x] Подтвердить CI для актуального доменного commit и обновить PR #4 (run #6 — success).
- [x] Адаптивная UI-оболочка проверена в CI run #3: https://github.com/Jaroslav-89/AutomotiveTycoon/actions/runs/53165757299

## 5. Принятые решения

1. Разработка игры начинается в этом репозитории; существующий репозиторий математической модели используется как источник проверенных экономических правил и эталонных сценариев.
2. `main` остаётся стабильной веткой; `dev` — интеграционной.
3. Задачи выполняются в feature-ветках; PR остаются Draft до отдельного согласования.
4. Игровое время пошаговое, единица времени — квартал.
5. Движок принимает состояние и подтверждённые заказы игрока и возвращает новое состояние, события и отчёт за квартал.
6. UI отделён от экономики; расчёты не выполняются внутри Compose.
7. Поддерживаются портретная и альбомная ориентации и адаптивная компоновка.
8. Системы добавляются постепенно; будущая функциональность не должна приводить к фиктивным или неиспользуемым сущностям.
9. Стратегии с высокой потенциальной прибылью могут иметь высокий риск банкротства. Не балансировать их путём искусственного снижения доходности без результатов новых экспериментов.
10. CI использует JDK 25 в соответствии с Gradle daemon JVM и Android SDK API 37 в соответствии с compileSdk проекта.
11. Архитектурный ориентир — DailyBrain: feature-first Clean Architecture в одном Gradle-модуле, MVVM/StateFlow, Navigation Compose и Koin.
12. Shared domain размещается в core/domain; feature-specific domain/usecase/data/presentation — внутри feature-пакетов.
13. Room используется для игровых сохранений и истории кварталов; Preferences DataStore остаётся отдельной будущей подсистемой пользовательских настроек.
14. Экономическое ядро не зависит от Android, Compose, Navigation, Koin, Room и Firebase.

## 6. Следующие задачи

Подробная продуктовая дорожная карта, исходные идеи и критерии первой играбельной версии находятся в [ROADMAP_TO_PLAYABLE_GAME.md](ROADMAP_TO_PLAYABLE_GAME.md). Краткий порядок:

1. **Многолетний баланс и reference model.** В PR #20 добавлена первая десятилетняя регрессионная матрица. Остаются matched comparisons с prototype, сценарии expansion/crisis, ценовой войны, расширения мощностей, R&D и кредитов, а также анализ достаточности стартового капитала.
2. **Market research и AI.** Влияние уровней исследований на точность/видимость данных, прогнозы спроса, более глубокая политика конкурентов и объяснение изменений долей.
3. **Release hardening.** Onboarding, обработка ошибок, instrumented/UI tests, доступность и проверка восстановления игры.

### Уже завершено в текущем вертикальном срезе
- [x] Android UI-shell и навигация, новая игра и начальная фабрика мира.
- [x] Общие модели компании/бренда/рынка/продукта и типизированный контракт квартальных заказов.
- [x] Годовые и квартальные планы, общая валидация и executor.
- [x] Директорские предложения и выбор: принять, отредактировать или отклонить.
- [x] Полностью ручной режим при отсутствии директора.
- [x] Отложенное назначение/снятие директора с нового квартала.
- [x] Конкурентный квартальный расчёт для компании игрока и четырёх AI-компаний; учёт запасов, финансов игрока, агрегатов конкурентов, долей рынка и переход времени.
- [x] Room save slots: сериализация полного мира, AI-компаний, randomState, director appointments, proposal review, YTD spending и истории квартальных отчётов.
- [x] Загрузка/удаление сохранённых миров и восстановление активного слота из Room; UI списка сохранений.
- [x] Атомарное сохранение завершённого квартала (GameState + planning session + QuarterReport) в одной Room transaction.
- [x] Android CI: unit tests и debug APK build (run #53201116555).

### Необходимо до первой играбельной версии
- [x] Базовый конкурентный мир: четыре AI-компании, детерминированная политика цены/выпуска, общий спрос и доли рынка в квартальном отчёте. Улучшенная стратегия AI, маркетинг/R&D конкурентов и полноценная рыночная аналитика остаются будущими задачами.
- [x] Базовые долговременные локальные сохранения и загрузка после перезапуска (Draft PR #15); миграции будущих версий и emulator/force-stop validation остаются hardening-задачами.
- [x] Базовые заводы/линии, строительство/расширение и временное контрактное производство (Draft PR #16); полноценные поставщики/компоненты/логистика остаются будущими системами.
- [x] Базовые проекты разработки моделей: FAST/STANDARD/ECONOMICAL сроки, R&D-бюджеты и транши, риск качества, квартальный прогресс и отдельный запуск.
- [x] Базовые кредитные договоры, динамические предложения банков, проценты/амортизация и досрочное погашение (Draft PR #18).
- [x] Рабочие экраны продуктов, операций, финансов и базовой аналитики рынка на реальных данных; история market shares за последние восемь кварталов.
- [ ] Прогнозы спроса, аналитика цен/выручки во времени и влияние Market Research на точность раскрываемых показателей.
- [ ] Многолетнее тестирование, баланс и сверка с математической моделью.
- [ ] UI/instrumented tests ключевого игрового пути.

### После первой играбельной версии
- [ ] Глубокая цепочка поставок, комплектующие и сбои поставок.
- [ ] Полная структура расходов: payroll, dealers, warranty, taxes.
- [ ] Несколько брендов, платформы, рестайлинг и смена поколений.
- [ ] Собственная/приобретённая гоночная команда, персонал, инфраструктура и спонсоры.
- [ ] Акционерная структура, холдинги, M&A, IPO, дивиденды и права на IP.
- [ ] Расширенные макрособытия, сезонность, совет директоров и сложные AI-стратегии.

## 7. Реализованные доменные типы

- `Money` хранит сумму в целых минимальных единицах валюты; сложение, вычитание, умножение и сравнение точные и проверяют переполнение/совпадение валют.
- Поддержаны коды USD, EUR, GBP и JPY; курсовой конвертации пока нет.
- `GameCalendar` проверяет год и квартал, переводит Q4 в Q1 следующего года.
- Добавлены сегменты ECONOMY, FAMILY, SUV, SPORT, PREMIUM.
- Добавлены Company/CompanyId и Brand/BrandId; бренд хранит собственные метрики узнаваемости, репутации, удовлетворённости и лояльности по сегментам.
- Добавлены MacroEconomicState, MarketSegmentState, MarketState.
- `GameStateValidator` проверяет наличие компании игрока, валюту денежных полей и ссылки компания ↔ бренд ↔ продукт. Банкротство игрока допустимо как терминальное состояние.
- `VehicleModel` описывает активную/снятую с производства модель, сегмент, цену, базовую себестоимость, качество, складские остатки и возраст поколения.
- `QuarterOrders` хранит частичные решения игрока по цене и выпуску каждой модели, маркетинговым бюджетам брендов и уровню исследования рынка.
- `Director` хранит архетип и семь нормализованных характеристик; семь стартовых профилей перенесены из reference-прототипа. `Company.directorId == null` означает ручное управление.
- `NewGameFactory` детерминированно строит начальный мир по `NewGameConfig`: компанию игрока и четыре AI-компании, каждая со своим брендом/моделью, рынок из пяти сегментов и необязательного директора игрока. При повторном создании с одинаковым seed получается одинаковый GameState.
- Стартовый капитал по умолчанию — 250 млн USD; игрок может изменить его в UI. Текущая стартовая дата — 2027 Q1.
- `RoomGameRepository` сохраняет полный `GameState`, сессию планирования и историю отчётов; `InMemoryGameRepository` остаётся тестовым адаптером.
- `ManagementProposal<TDecision>` отделяет рекомендации от приказов: только принятый без изменений или отредактированный вариант возвращает payload для дальнейшей валидации/исполнения; ожидающее и отклонённое предложение ничего не исполняет. Отсутствующая позиция означает сохранение текущего плана.
- `QuarterOrdersValidator` блокирует управление чужими продуктами/брендами, снятыми с производства моделями, отрицательными значениями, неверной валютой и изменением решений вне фазы PLANNING.
- `MarketResearchLevel` сохраняет уровни и параметры точности/стоимости из прототипа; исследование повышает точность прогноза, но не меняет фактический рынок.
- Unit tests покрывают деньги, календарь, связи компании/бренда/продукта, валидацию заказов, генерацию/рассмотрение предложений и квартальный resolver (детерминизм, спрос, выпуск, продажи, запасы, COGS/write-down, денежный поток, отчёт и переход Q1→Q2).

Текущий движок — первый игровой вертикальный срез, а не полная промышленная симуляция. Выпуск ограничивается суммой доступных собственных линий и активных контрактных источников, а также ликвидностью. R&D projects финансируются траншами из утверждённого годового лимита и влияют на прибыль/cash flow. Ещё нет компонентов/поставщиков, логистики, payroll, дилерской сети, гарантии, налогов, амортизации и обслуживания; AI остаётся ограниченным детерминированной политикой цены/выпуска.

## 8. Блокеры и риски

- Старый математический движок — пакетный долгосрочный runner с локальным скрытым состоянием; его нельзя напрямую вызывать для одного игрового квартала. В новой игре создан отдельный pure Kotlin resolver с явным входом/выходом и seed/randomState.
- Нельзя копировать лабораторные агрегаты напрямую в игровой UI: требуется контракт игровых данных и отчётов.
- Денежная точность новой модели зафиксирована в минимальных единицах валюты; при переносе формул старого движка потребуется явный адаптер из Double и документированное округление.
- `targetProductionUnits` — управленческий запрос, а не гарантированный объём: resolver ограничивает его доступными заводскими/контрактными мощностями и средствами. Очерёдность использования источников определяется их переменной себестоимостью. R&D проекты оплачиваются отдельно от производства и могут автоматически приостанавливаться при недостатке денег/годового лимита.
- Сложность систем требует сохранения стабильной схемы состояния и миграций.
- GameState, ManagementPlanningSession и QuarterReport history пока существуют в памяти и теряются при завершении процесса. Для согласованного восстановления нужно сериализовать единым слоем Room игровые данные, отчёты и состояние review-сессии.
- CI run #6 успешно проверил текущую доменную основу; instrumentation tests пока не включены, поскольку требуют отдельного эмуляторного job.
- Workflow запускает unit tests и debug build; instrumentation tests требуют отдельного эмуляторного job и пока не включены.

## 9. Как продолжать работу после переноса контекста

Для нового чата использовать следующий handoff:

1. Репозиторий: https://github.com/Jaroslav-89/AutomotiveTycoon. Pinned reference: `AutomotiveTycoonMathematicalModel@fbab5fd0707ba4cb573ff11b1a3005f37b82be22`.
2. Прочитать `README.md`, `docs/PROJECT_STATE.md`, `docs/ROADMAP_TO_PLAYABLE_GAME.md`, `docs/DEVELOPMENT_WORKFLOW.md`, `docs/ECONOMIC_MODEL_MIGRATION.md` и `docs/REFERENCE_MODEL_PARITY.md`.
3. Проверить GitHub branches, PR #15–#21, их head/base SHA и завершённые CI runs.
4. Текущая ветка — `feature/price-sensitivity-analysis`, Draft PR #23 поверх `feature/capacity-break-even-analysis` (PR #22). Final code commit `57c34a5e2df0db4ce00e5c0d77f205640b31a6bd`; Android CI #168 pending. CI #167 связан с предыдущей версией теста, где диапазон входной валидации не соответствовал тестовым 140–200%. CI #166 SUCCESS на первом варианте выявил, что при 80% выпуска весь объём продавался при всех ценах; текущая версия тестирует 100% мощности и 100/120/140/160/200% цены. PR #22 проверен CI #165 SUCCESS, code commit `c8d9416e050726975e31c310d4056489d7238445`.
5. Два исправления формул внесены и проверены: unit production cost = actual list price × production-cost ratio; affordability exponent использует `8 × normalized priceSensitivity`, потому что game sensitivity = raw prototype elasticity / 2.
6. PR #20 decade table — pre-correction data. Updated post-correction matrix и default-capital stress results сохранены в `docs/ECONOMIC_MODEL_MIGRATION.md` и `docs/REFERENCE_MODEL_PARITY.md`.
7. После CI #22 прочитать `CAPACITY_BREAK_EVEN` logs и сравнить actual output/sales, ending inventory, production cash spend, COGS, fixed costs, storage, obsolescence, operating profit and closing cash across 40/60/80/100% utilization. Статическая break-even price — total recognized operating costs / actual units sold; это не price-demand forecast.
8. Затем выполнить price sensitivity sweep, а после него проектировать matched scenarios с учетом разницы accounting (production cash cost vs capitalized inventory/COGS), числа и roster конкурентов, AI, macro cycles, events, PRNG и capacity system. Не сравнивать totals напрямую, если входы не совпадают.
9. После calibration — growth/expansion, contraction/crisis, price war, factory/contract capacity, R&D и loans; далее Market Research/AI, plan-vs-actual explainability и release hardening.
9. Каждый slice вести отдельной stacked feature branch и Draft PR, обновлять README, state, roadmap, workflow и связанные спецификации. PR не сливать без прямого указания пользователя.

## 10. Текущие Pull Requests

Последняя проверка GitHub: 2027-01-02. Текущая stacked-цепочка PR #15–#20 остаётся OPEN и Draft, `merged=false`; PR #1–#14 в таблице ниже сохранены как исторические ссылки. Merge не выполнялся.

| PR | Ветка | Base | Содержание |
|---|---|---|---|
| [#1](https://github.com/Jaroslav-89/AutomotiveTycoon/pull/1) | `feature/project-foundation-and-game-spec` | `dev` | Проектная документация и спецификации |
| [#2](https://github.com/Jaroslav-89/AutomotiveTycoon/pull/2) | `feature/android-ci` | `feature/project-foundation-and-game-spec` | Android CI |
| [#3](https://github.com/Jaroslav-89/AutomotiveTycoon/pull/3) | `feature/adaptive-game-shell` | `feature/android-ci` | Адаптивная UI-оболочка |
| [#4](https://github.com/Jaroslav-89/AutomotiveTycoon/pull/4) | `feature/game-state-domain-foundation` | `feature/adaptive-game-shell` | Доменные модели игры |
| [#5](https://github.com/Jaroslav-89/AutomotiveTycoon/pull/5) | `feature/product-quarter-order-contract` | `feature/game-state-domain-foundation` | VehicleModel и QuarterOrders |
| [#6](https://github.com/Jaroslav-89/AutomotiveTycoon/pull/6) | `feature/clean-architecture-foundation` | `feature/product-quarter-order-contract` | Clean Architecture и MVVM |
| [#7](https://github.com/Jaroslav-89/AutomotiveTycoon/pull/7) | `feature/director-management-contract` | `feature/clean-architecture-foundation` | Директора и management proposal contracts |
| [#8](https://github.com/Jaroslav-89/AutomotiveTycoon/pull/8) | `feature/new-game-flow` | `feature/director-management-contract` | Создание новой игры |
| [#9](https://github.com/Jaroslav-89/AutomotiveTycoon/pull/9) | `feature/annual-quarter-management` | `feature/new-game-flow` | Годовое/квартальное управление и смена директора |
| [#10](https://github.com/Jaroslav-89/AutomotiveTycoon/pull/10) | `feature/director-proposal-generation` | `feature/annual-quarter-management` | Генератор предложений директора |
| [#11](https://github.com/Jaroslav-89/AutomotiveTycoon/pull/11) | `feature/management-proposal-review` | `feature/director-proposal-generation` | Review flow планов |
| [#12](https://github.com/Jaroslav-89/AutomotiveTycoon/pull/12) | `feature/quarter-resolution-engine` | `feature/management-proposal-review` | Первый квартальный resolver и отчёт |
| [#13](https://github.com/Jaroslav-89/AutomotiveTycoon/pull/13) | `docs/playable-game-roadmap` | `feature/quarter-resolution-engine` | Сводная дорожная карта до playable MVP |
| [#14](https://github.com/Jaroslav-89/AutomotiveTycoon/pull/14) | `feature/ai-competitor-market` | `docs/playable-game-roadmap` | AI-компании и общий конкурентный рынок |
| [#15](https://github.com/Jaroslav-89/AutomotiveTycoon/pull/15) | `feature/room-persistence` | `feature/ai-competitor-market` | Room persistence и save slots |
| [#16](https://github.com/Jaroslav-89/AutomotiveTycoon/pull/16) | `feature/production-assets` | `feature/room-persistence` | Заводы, линии и контрактное производство |
| [#17](https://github.com/Jaroslav-89/AutomotiveTycoon/pull/17) | `feature/product-development` | `feature/production-assets` | Проекты разработки моделей и R&D |
| [#18](https://github.com/Jaroslav-89/AutomotiveTycoon/pull/18) | `feature/dynamic-loans` | `feature/product-development` | Динамическое кредитование и финансовый экран |
| [#19](https://github.com/Jaroslav-89/AutomotiveTycoon/pull/19) | `feature/market-analytics` | `feature/dynamic-loans` | Аналитика рынка, конкурентов, моделей и история долей |
| [#20](https://github.com/Jaroslav-89/AutomotiveTycoon/pull/20) | `feature/multi-year-balance` | `feature/market-analytics` | Десятилетняя сценарная матрица и экономические regression checks |
| [#21](https://github.com/Jaroslav-89/AutomotiveTycoon/pull/21) | `feature/reference-model-parity` | `feature/multi-year-balance` | Калибровка себестоимости и affordability по pinned reference model |
| [#22](https://github.com/Jaroslav-89/AutomotiveTycoon/pull/22) | `feature/capacity-break-even-analysis` | `feature/reference-model-parity` | Capacity utilization / break-even sweep; CI #165 SUCCESS |
| [#23](https://github.com/Jaroslav-89/AutomotiveTycoon/pull/23) | `feature/price-sensitivity-analysis` | `feature/capacity-break-even-analysis` | Expanded price-demand / inventory sweep; CI #168 pending |

- PR #12 head SHA: `54538fdd2c3c554b2d84bc4b1a44bdfb0b07b487`.
- CI run #53193812421 — SUCCESS для предыдущего single-company code slice: https://github.com/Jaroslav-89/AutomotiveTycoon/actions/runs/53193812421.
- PR #13 открыт Draft, stacked поверх PR #12.
- PR #14 открыт Draft, base `docs/playable-game-roadmap`, code commit `2cb434593460a90027905e0ba638f405d986b624`; mergeable на последней проверке.
- CI run #53201116555 — **SUCCESS** для конкурентной реализации: `testDebugUnitTest` и `assembleDebug` прошли. https://github.com/Jaroslav-89/AutomotiveTycoon/actions/runs/53201116555
- `main` и `dev` повторно проверены: обе ветки остаются на `b609e45af32d53e500c01376e4d06ff503edeed7`; stacked-цепочка PR ещё не интегрирована.

## 11. Годовое и квартальное управление, смена директора

Ветка: `feature/annual-quarter-management`, основана на актуальной ветке `feature/new-game-flow` (Draft PR #8).

### Что добавлено в домен

- `AnnualManagementPlan`: год, стратегический фокус, предпочитаемый уровень исследования рынка, годовые лимиты расходов на маркетинг, исследования рынка, R&D и капитальные вложения, минимальный денежный резерв.
- `QuarterOrders` остаётся единственным квартальным контрактом: цены и выпуск задаются по ProductId, маркетинговые бюджеты — по BrandId, уровень исследования рынка — на квартал.
- `ManagementPlanValidator` проверяет период, валидность QuarterOrders, валюту, накопленные расходы с начала года, годовые лимиты, достаточность денег на планируемые маркетинг/исследования и предупреждает о риске нарушения минимального резерва.
- `ApprovedManagementPlan` и `ManagementPlanApproval` сохраняют источники годового и квартального решений отдельно: ручное управление, одобренное предложение директора или AI policy. Все источники проходят одну проверку и получают одинаковую структуру подготовленных команд.
- `ManagementPlanApprovalFactory` отвергает незавершённые и отклонённые предложения. Для редакции сохраняется исходный ID предложения и признак изменения игроком.
- `DirectorAppointmentPolicy` записывает назначение на следующий квартал. Текущий квартал не переписывается; в начале запланированного квартала назначение применяется, а запись остаётся в истории. Передача null снимает директора и включает MANUAL.
- NewGameFactory хранит в мире все семь archetypes даже при ручном управлении, поэтому позднее можно назначить любого существующего директора без создания фиктивной сущности.

### Границы текущего игрового прототипа

Первый QuarterResolutionEngine применял утверждённые решения игрока для одной компании. Следующий stacked этап (PR #14) расширяет его до общего рынка игрока и четырёх AI-компаний. Годовые R&D и capital-investment envelopes пока остаются только бюджетными резервами до инженерных/заводских подсистем. Детальные кредитные графики, поставки и Room persistence ещё отсутствуют.

Смена директора интегрирована в переход между кварталами: назначение применяется на границе нового квартала до генерации следующего предложения. Генератор и UI сохраняют оригинальную рекомендацию, решение игрока и audit metadata; только явно утверждённый план допускается к QuarterResolutionEngine.

### Проверки

Добавлены unit tests годового бюджета, накопленных расходов, cash feasibility, reserve warning, currency/period mismatch, одинакового order preparation для разных источников, запрета pending/declined proposal, смены директора со следующего квартала и детерминированного каталога семи архетипов. Результат CI будет зафиксирован после проверки exact branch head.


## Генерация предложений директора

Реализация находится в `feature/quarter/domain/model/DirectorManagementProposalGenerator.kt`.

- Годовое предложение формируется только в Q1; квартальное — в каждом квартале. Обе функции возвращают `null` в ручном режиме, когда `Company.directorId == null`.
- Стратегический фокус выбирается детерминированной оценкой размера сегмента, предпочтения покупателей, доступности цены, лояльности бренда, соответствия текущему портфелю и характеристик директора.
- Годовой бюджет — консервативная доля текущих денег компании, зависящая от склонности директора к риску и финансовой дисциплины. Минимальный резерв и категории маркетинга/исследований/R&D/capex рассчитываются без floating-point арифметики денег; распределение использует целые minor units.
- Квартальные маркетинг и исследование распределяются в пределах остатка годовых лимитов с учётом фактических расходов с начала года, количества оставшихся кварталов и денежного резерва. Исследовательский уровень дополнительно ограничен характеристикой marketInsight и годовым решением.
- ID предложений стабильны для компании, директора и периода; повторная генерация одного периода даёт одинаковый результат. Все предложения создаются в статусе PENDING и не исполняются автоматически.
- `productOrders` пока остаётся пустым: генератор не меняет цены и целевой выпуск до появления расчёта спроса и производственных мощностей. UI рассмотрения, редактирование/отклонение и долговременное хранение предложений остаются следующими задачами.

Последний проверенный CI родительского PR #9: run #53187510848 — SUCCESS, commit `e007d6f`. Для PR #10 run #53187970095 — SUCCESS на code commit `1bc2dd5`. Для PR #11 run #53189595237 — SUCCESS на code commit `aa066ca`.


## Экран рассмотрения годовых и квартальных планов

Ветка: `feature/management-proposal-review`, stacked поверх `feature/director-proposal-generation`.

- Добавлен раздел навигации «План» и переход к нему с главной панели.
- `ManagementPlanningSession` содержит отдельно оригинальные предложения директора и утверждённые решения игрока. Для каждой части записывается источник: ручное решение или предложение директора; при редактировании сохраняется response EDITED и исходный proposal ID.
- Годовое предложение можно принять без изменений, изменить и утвердить либо отклонить. После отклонения доступен ручной годовой план.
- После утверждения годового плана генерируется квартальное предложение, которое проходит тот же review-процесс. В ручном режиме формы доступны без скрытых предложений.
- Квартальная форма позволяет редактировать цены/цели выпуска по моделям, маркетинг по брендам и уровень исследования рынка. Фактический выпуск рассчитывается QuarterResolutionEngine и ограничивается общей квотой/ликвидностью.
- Перед сохранением утверждённых квартальных заказов выполняются QuarterOrdersValidator и ManagementPlanExecutor/ManagementPlanValidator. Pending и declined proposal не может попасть в ApprovedManagementPlan.
- Сессия временно хранится в InMemoryManagementPlanningRepository; она сбрасывается при смене saveId и сохраняет годовой план между кварталами того же сохранения. Это ещё не долговременное сохранение приложения.
- Утверждение само по себе не запускает расчёт: игрок явно нажимает «Завершить квартал». QuarterResolutionEngine применяет утверждённые решения, формирует отчёт, затем игрок отдельно открывает следующий квартал.


## Первый квартальный цикл

Ветка: feature/quarter-resolution-engine, stacked поверх feature/management-proposal-review.

- `Company.productionCapacityUnitsPerQuarter` сохранено как legacy fallback для старых миров; новые миры создаются с `FactoryFacility` и `ProductionLine` для игрока и каждой AI-компании.
- VehicleModel.inventoryBookValue хранит средневзвешенную балансовую стоимость запасов. При продажах COGS списывается из стоимости начального запаса плюс стоимость нового выпуска; непроданные машины остаются запасом и не списываются в COGS текущего квартала.
- QuarterResolutionEngine.resolve — pure Kotlin resolver. Он принимает GameState + ApprovedManagementPlan + YTD actual spend и возвращает новый GameState, QuarterReport и результат валидации.
- Resolver проверяет PLANNING phase и утверждённые решения игрока. Для AI-компаний строит детерминированные планы из того же pre-surprise GameState; все компании используют общий company-scoped validator/executor, после чего единый рынок распределяет спрос и обновляет все компании.
- После подачи игроком заказов рынок обновляется детерминированно через SplitMix64-поток из GameState.randomState. Макроэкономика и предпочтения сегментов меняются после планирования; ценовая доступность использует фактическую priceSensitivity сегмента.
- Спрос распределяется по активным моделям с учётом цены, качества, бренда и возраста. Производство ограничено доступными источниками мощности (собственные линии и активные контракты), деньгами после обязательных операционных расходов и спросом; отчёт разделяет собственный и контрактный выпуск.
- Денежный отчёт отделяет production cash spend (оплаченный весь выпуск) от COGS (себестоимость только проданного). Непроданные автомобили остаются на балансе запасов по средневзвешенной стоимости. Хранение считается денежным расходом, а обесценение запасов — неденежным write-down: оно снижает book value и operating profit, но не net cash flow.
- Бренды обновляют awareness, reputation, satisfaction и лояльность по результатам продаж и маркетинга; отчёт содержит разрез по моделям и сегментам.
- AdvanceQuarterUseCase требует утверждённые annual + quarterly decisions, защищён от повторного расчёта одного периода и переводит игру в REPORT. ContinueToNextQuarterUseCase требует сохранённый отчёт, переводит календарь в следующий квартал и применяет назначение директора до формирования нового квартального предложения.
- RoomGameRepository хранит GameState, review session и историю отчётов в одном save slot; завершение квартала сохраняется атомарно.
- Банкротство фиксируется при отрицательном прогнозном денежном остатке: cash обнуляется, компания получает BANKRUPT, следующий квартал не открывается.
- Следующие задачи: продуктовые проекты с переменным сроком, кредитные договоры, полные рыночные/финансовые экраны и многолетняя сверка с reference model.

## Конкурентный рынок и AI-компании — первый этап

Ветка: `feature/ai-competitor-market`.

- NewGameFactory создаёт четыре AI-компании с собственными брендами и моделями. Их ID выводятся из seed, поэтому одинаковая конфигурация мира воспроизводима.
- `AiCompetitorManagementPolicy` формирует детерминированные цены и цели выпуска по информации, известной до обновления текущего квартального рынка. В первой версии нет расходов AI на маркетинг и исследование рынка.
- `QuarterOrdersValidator`, `ManagementPlanValidator` и `ManagementPlanExecutor` поддерживают scope `companyId`: игрок и конкуренты используют одни типы заказов, правила собственности, валютные проверки, финансовые лимиты и executor.
- Все компании формируют планы из исходного состояния до рыночного сюрприза. Затем единый resolver обновляет рынок и распределяет спрос по всем активным предложениям. Производство, продажи, запасы, cash flow, profit, bankruptcy и брендовые показатели рассчитываются отдельно для каждой компании.
- `QuarterReport` сохраняет подробные продуктовые/финансовые результаты игрока и агрегаты конкурентов, общий объём продаж отрасли, общую долю игрока и доли по сегментам. Инварианты сверяют совокупные продажи с сегментами и отчётами конкурентов.
- На экране квартального отчёта выводятся карточки доли игрока и AI-компаний.
- Ограничения: базовые заводы/линии и контракты уже есть, но нет комплектующих/поставщиков, логистики, payroll, амортизации/ремонта, AI маркетинга/R&D и глубокого стратегического поведения. Это не следует называть завершённой промышленной или конкурентной симуляцией.


## Production assets — статус текущей вертикали (2027-01-02)

Draft PR #16 добавляет `FactoryFacility`, `ProductionLine` и `ContractManufacturingAgreement` в `GameState`. В новых мирах игрок и четыре AI-компании начинают с одного действующего завода и линии; стартовая мощность и фиксированные расходы соответствуют прежней квоте. Строительство нового завода стоит 35 млн, занимает 2 квартала, после ввода даёт 2 500 авто/квартал и 600 тыс. постоянных расходов. Расширение действующего завода стоит 12 млн, добавляет 1 200 авто/квартал и 250 тыс. постоянных расходов.

Контрактный пресет даёт до 3 000 авто/квартал на 2 квартала, требует 1,5 млн платы за подписание и 200 тыс. за активный квартал; переменная себестоимость внешней сборки на 25% выше базовой. Источники мощности сортируются по unit-cost multiplier: более дешёвые источники используются первыми; фактический выпуск дополнительно ограничен доступным cash.

При закрытии квартала уменьшается `constructionQuartersRemaining`; завод становится доступен для следующего периода после завершения последнего строительного квартала. В квартальном отчёте отдельно сохраняются own/contracted capacity и production output. Старые payload без asset collections восстанавливаются с legacy capacity; при первом строительстве старый объём преобразуется в synthetic operational factory/line.

Пока не реализованы поставщики и компоненты, география/логистика, назначение моделей на конкретные линии, простои и загрузка, payroll, амортизация и обслуживание. Покупка активов немедленно списывает деньги, но пока не интегрирована с годовым director capex envelope. Эти функции не считаются готовыми.
## Product development — статус текущей вертикали (2027-01-02)

Draft PR #17 (`feature/product-development`, stacked поверх Draft PR #16) вводит `VehicleDevelopmentProject` как сущность `GameState` с идентификатором компании и бренда, модельным именем, сегментом, list price/unit cost, целевым качеством, сроком, профилем риска, полным бюджетом, оплаченными траншами, числом пройденных кварталов и статусом.

Доступные presets: FAST — 2 квартала / 7 млн базового бюджета; STANDARD — 4 квартала / 6 млн; ECONOMICAL — 6 кварталов / 5 млн. Бюджет масштабируется по сегменту и риску. CONSERVATIVE увеличивает стоимость на 25% и даёт 5% шанс снизить качество на 0,025; BALANCED — базовая стоимость, 15% шанс shortfall на 0,055; AGGRESSIVE снижает стоимость на 15%, но даёт 35% шанс shortfall на 0,110. Риск разрешается один раз, на последнем транше, через детерминированный QuarterRandom.

В каждом квартале проект просит очередной точный транш. Он оплачивается, только если остатка утверждённого годового R&D envelope и cash после обязательных расходов достаточно. Иначе проект переходит в PAUSED; при следующем квартале он проверяется снова. Фактический R&D расход включается в `actualManagementSpending`, YTD, operating profit и net cash flow.

После COMPLETED модель не появляется в продаже сама. Игрок нажимает «Запустить модель в производство»; проект становится LAUNCHED, а новый активный VehicleModel добавляется в брендовый портфель. Если директорская квартальная рекомендация ещё PENDING, она пересоздаётся с новой моделью, но требует обычного подтверждения. Если квартальные решения уже approved, запуск доступен после перехода к следующему планированию, чтобы не менять утверждённый приказ задним числом.

Сохранение проекта и R&D поля QuarterReport добавлены в JSON snapshots с defaults; Room schema version 1 не менялась. Unit tests покрывают бюджет/срок/риск, транши, паузу из-за недостатка бюджета или cash, завершение, launch, refresh pending director proposal и JSON round trip.

Пока не реализованы инженерные этапы, тестирование прототипов, инженерная команда и payroll, совместные платформы, использование R&D для качества/технологий других систем и AI-разработка моделей. Значения duration/risk/segment multipliers — первый балансировочный набор и требуют многолетних экспериментов.

## Dynamic lending — статус базовой вертикали (2027-01-02)

Ветка: `feature/dynamic-loans`; Draft [PR #18](https://github.com/Jaroslav-89/AutomotiveTycoon/pull/18), base `feature/product-development`. PR #18 не слит.

### Реализовано

- `LoanBank` задаёт три профиля банков: разная надбавка к базовой ставке, лимит относительно залоговой базы, минимальный credit score, срок и комиссия досрочного погашения.
- `LoanOfferGenerator` рассчитывает credit score 300–850, буквенный рейтинг, долговую нагрузку и доступный лимит по cash, запасам, реальным заводским/контрактным мощностям и текущему долгу.
- Ставка предложения использует macro annual interest rate, фазу экономического цикла, банковский spread и risk premium по credit score. Ставка и срок фиксируются в `LoanContract` при выдаче.
- `AcceptLoanOfferUseCase` выдаёт договор только активной компании игрока и только в PLANNING; повторно проверяет актуальность предложения, валюту, минимальную сумму и кредитный лимит.
- `LoanContract.paymentDue` строит равные principal installments с округлением в minor units и начисляет проценты на текущий остаток. Первый платёж — в квартале после выдачи.
- `QuarterResolutionEngine` учитывает договорный процент и principal repayment отдельно от legacy aggregate debt. Основной долг снижает cash и `Company.debt`, но не operating profit; проценты уменьшают operating profit и cash flow. `QuarterReport.loanPrincipalRepaid` показывает отдельную сумму погашения.
- `RepayLoanEarlyUseCase` закрывает договор полностью при достаточном cash и взимает bank-specific fee. Finance screen запрашивает подтверждение перед этой необратимой операцией.
- Finance screen показывает cash/debt, credit score/rating/debt ratio, банковские условия, выбор объёма кредита 25/50/75/100% от лимита и активные договоры.
- GameState и QuarterReport snapshots сохраняют договоры и principal repayment; при отсутствии новых полей в прежнем JSON используются defaults. Room schema v1 не изменялась.

### Тестовое покрытие

Добавлены проверки выдачи кредита и баланса cash/debt, влияния фазы экономического цикла и долга на предложение, досрочного закрытия и отказа при нехватке денег, графика равного principal, квартального списания и JSON round trip/legacy defaults.

### Ограничения и следующие улучшения

Нет частичных платежей, refinancing, variable-rate loans, credit history, arrears/default, restructuring, covenants и отдельного залога с обращением взыскания. AI-компании не берут кредиты самостоятельно. Текущие банковские профили и формула рейтинга — первая балансировочная версия. Следующий крупный этап — рыночная аналитика и многолетние прогоны экономики.


## Market analytics — статус базовой вертикали (2027-01-02)

Ветка: `feature/market-analytics`; Draft [PR #19](https://github.com/Jaroslav-89/AutomotiveTycoon/pull/19), base `feature/dynamic-loans` (Draft PR #18). PR #19 не слит.

### Реализовано

- `MarketAnalyticsFactory.create(state, reports)` — чистая агрегация текущего игрового состояния и сохранённых `QuarterReport`; доменная модель не зависит от Compose/Android.
- История фильтруется по `saveId`, сортируется по календарю и ограничивается последними восемью кварталами. Переключение save slot не смешивает отчёты разных миров.
- Пять сегментов показывают потенциальных покупателей, средний бюджет, предпочтение, чувствительность к цене и показатели фактического последнего квартала: market demand, industry sales, player sales, player share и affordability.
- Сравнение компании игрока и четырёх AI включает выпуск, продажи, выручку, общую долю рынка и долю по сегментам.
- Сравнение модельных предложений показывает бренд/компанию, сегмент, цену, качество, складские запасы, узнаваемость и репутацию бренда; есть фильтр по сегменту.
- Историческая диаграмма показывает доли игроков рынка и подробные строки по каждому из восьми последних кварталов.
- Market screen явно разделяет текущие параметры `GameState.market` и фактические продажи/доли из последнего завершённого `QuarterReport`; до первого квартального расчёта не подставляет фиктивные продажи и доли.

### Проверки

`MarketAnalyticsFactoryTest` покрывает пустой новый мир, состав пяти компаний/сегментов/моделей, агрегацию результата квартала, общие и сегментные доли, фильтрацию чужого saveId и ограничение/сортировку восьми последних отчётов.

CI [run #156 — SUCCESS](https://github.com/Jaroslav-89/AutomotiveTycoon/actions/runs/53218673052) проверил code commit `cd1284502ba185a2aaa12f27fb8485022a6e6c0e`: `testDebugUnitTest`, `compileDebugAndroidTestKotlin`, `assembleDebug`.

### Ограничения

Это первая аналитическая версия на фактических данных модели. Пока нет сценарных прогнозов/диапазонов неопределённости, динамики цен и выручки по истории, влияния уровня Market Research на раскрываемые показатели, трендов узнаваемости/лояльности и углублённой аналитики продуктовых запусков. Следующий приоритет — многолетние economic scenarios и сверка с reference mathematical model.

## Multi-year balance regression baseline (Draft PR #20, 2027-01-02)

**Historical pre-correction baseline.** The figures below were generated before PR #21 corrected unit production cost and affordability elasticity. Do not treat the profile-profit conclusion or Q31 default-capital stress outcome as current; see the post-correction section at the end of this file.

**Historical pre-correction baseline.** The values in this section were generated before PR #21 corrected unit production cost and affordability elasticity. Do not use its profit conclusions as current strategy balance; the verified post-correction table appears in the final section of this document.

`LongRunEconomicScenarioTest` adds a 40-quarter / 10-year reproducibility matrix with six profile/segment pairs and two deterministic seeds per pair. Controlled scenarios use manual management, no marketing or market research, production orders at 40% of current capacity and 5bn diagnostic starting capital. A separate default-capital stress scenario (250m, MASS_MARKET/ECONOMY, seed 8401) checks deterministic solvency termination.

Each quarter checks the P&L/net-cash-flow formulas, closing cash reconciliation, capacity and production constraints, sales/inventory accounting, player/AI industry sales and market shares, normalized preference weights and finite macro indices. The same scenarios are run twice and compare all report snapshots and final states.

CI [#157 SUCCESS](https://github.com/Jaroslav-89/AutomotiveTycoon/actions/runs/53220687962) проверил сценарную матрицу; [#158 SUCCESS](https://github.com/Jaroslav-89/AutomotiveTycoon/actions/runs/53221322710) проверил включённый testLogging и сохранил строки сценариев в Actions logs. Оба запуска прошли `testDebugUnitTest`, `compileDebugAndroidTestKotlin` и `assembleDebug`.

Условия controlled matrix: USD, 5 млрд стартового капитала, manual mode, без маркетинга и Market Research, заказ выпуска 40% текущей мощности, 40 кварталов на сценарий. Revenue/operating profit — накопленные значения игрока; closing cash включает начальный капитал; доля — последний квартал. Денежные значения ниже округлены до USD млн / млрд.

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

Наблюдение: при этих фиксированных условиях MASS_MARKET, FAMILY и SUV имеют отрицательную cumulative operating profit на двух seed; SPORT, PREMIUM и NICHE — положительную. Различия показывают чувствительность текущих фиксированных настроек к профилю/сегменту, но не являются окончательным рейтингом стратегий.

Default-capital stress: MASS_MARKET / ECONOMY, seed 8401, USD 250 млн, manual mode, выпуск 40% мощности, без маркетинга/исследований. Результат — BANKRUPT в 31-м квартале, closing cash 0.

Это regression harness, а не balance sign-off. В нём нет активного многопродуктового портфеля, расширения фабрик, R&D и кредитного портфеля; дальнейшая калибровка требует matched reference scenarios и отдельных expansion/crisis/R&D/loan сценариев.


## Reference model parity correction (feature/reference-model-parity)

Pinned source: `AutomotiveTycoonMathematicalModel@fbab5fd0707ba4cb573ff11b1a3005f37b82be22`.

- Production unit cost now applies the strategy production-cost ratio to actual list price for the player and initial AI products. MASS_MARKET at $17,600 list price now has $15,664 unit cost (0.89 × list price), rather than $17,800 (0.89 × $20,000 segment reference price).
- The game stores price sensitivity as raw prototype elasticity / 2. The affordability exponent now uses 8 × normalized sensitivity, restoring the prototype's 4 × raw elasticity curve.
- Golden tests cover all six profile parameter sets, all five starting market segments, initial player brand signals, all initial AI cost ratios and eight affordability price/budget ratios.
- The previous PR #20 10-year numeric table is explicitly pre-correction and must be rerun before tuning conclusions.
- Structural differences and the matched-comparison protocol are documented in `docs/REFERENCE_MODEL_PARITY.md`.

## Post-correction 10-year scenario results (CI #164, Draft PR #21)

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

Историческая таблица PR #20 относится к формулам до corrections. Следующий эксперимент — загрузка мощности 40/60/80/100%, ценовые точки вокруг break-even и анализ вкладов unit margin/fixed overhead/storage.

## Capacity utilization and break-even sweep (Draft PR #22)

- Добавлена сценарная матрица из шести стартовых профилей и четырёх целевых уровней выпуска: 40%, 60%, 80% и 100% доступной мощности (24 детерминированных сценария по 40 кварталов).
- Условия сохраняют corrected baseline: USD 5 млрд diagnostic capital, manual management, без marketing/Market Research/R&D, без покупки новых активов и проектов; player AI competition and quarter resolver остаются включёнными.
- Логи `CAPACITY_BREAK_EVEN` содержат requested/actual utilization, produced/sold units, closing inventory, revenue, production cash spend, COGS, fixed costs, storage, obsolescence, operating profit, static-volume break-even realized unit price и closing cash.
- Break-even unit price = округлённая вверх величина (cumulative recognized operating costs / cumulative units sold). Это бухгалтерский порог при неизменном фактическом объёме продаж; изменение цены меняет affordability, спрос и sales allocation, поэтому не является demand forecast.
- Проверка: [Android CI #165 SUCCESS](https://github.com/Jaroslav-89/AutomotiveTycoon/actions/runs/53224325062), code commit `c8d9416e050726975e31c310d4056489d7238445`; прошли unit tests, `compileDebugAndroidTestKotlin` и `assembleDebug`.


### Capacity sweep results (CI #165)

**Conditions:** USD 5bn diagnostic capital, manual management, no marketing/Market Research/R&D, one fixed seed per profile, 40 quarters, unchanged list prices. Requested and realized utilization were equal in all 24 scenarios; every unit produced was sold by the end of the horizon and closing inventory was zero. One SUV/100% run nevertheless recognized temporary storage ($290,182.35) and obsolescence ($145,091.18) costs during the horizon.

| Profile | Operating profit at 40% (USD m) | 60% | 80% | 100% | Static break-even price at 100% | Current list price |
|---|---:|---:|---:|---:|---:|---:|
| MASS_MARKET | -69.518 | +26.184 | +121.887 | +217.589 | $16,980.09 | $17,600 |
| FAMILY | -117.778 | -39.217 | +39.344 | +117.905 | $29,926.52 | $30,380 |
| SUV | -211.568 | -167.337 | -123.106 | -79.165 | $39,080.51 | $38,760 |
| SPORT | -358.093 | -371.003 | -383.912 | -396.822 | $71,094.99 | $68,320 |
| PREMIUM | -571.277 | -657.832 | -744.387 | -830.942 | $97,670.23 | $92,160 |
| NICHE | -166.045 | -89.902 | -13.758 | +62.385 | $76,480.20 | $77,280 |

**Interpretation:** Mass Market becomes profitable by 60% utilization; Family by 80%; Niche is close to break-even at 80% and positive at 100%. SUV improves with scale but does not break even. Sport and Premium lose more as output rises, indicating negative average variable contribution at current prices under the evolving input-cost index; simply increasing utilization is not a solution for those profiles. Break-even price at fixed realized volume is an accounting diagnostic, not a price-change forecast. The next controlled step is a 90/95/100/105/110% price sensitivity sweep at 80% requested utilization.


## Price sensitivity experiment (Draft PR #23)

- Test: `LongRunEconomicScenarioTest.priceSensitivitySweepTracksDemandInventoryAndProfit`.
- Initial pass (CI #166 SUCCESS): 90/95/100/105/110% price with 80% requested production passed, but all produced units sold at every price. Player-allocated demand did fall as price rose; however, sales and market share stayed fixed because output was the binding constraint. This pass is a supply-constrained revenue test, not a price/volume equilibrium.
- First-pass CI #166 numbers (40 quarters at 80% output) are recorded below: a +10% price reduced allocated offer demand by 10.5–21.9%, but it still exceeded the amount produced for all six profiles, so all output sold. Profit increased at a fixed sales volume; this is not a pricing optimum.

| Profile | Demand allocation change (100% → 110% price) | Demand at 110% | Output / sales | Profit at 100% price (USD m) | Profit at 110% price (USD m) |
|---|---:|---:|---:|---:|---:|
| MASS_MARKET | -13.9% | 364,866 | 280,800 | +121.887 | +616.095 |
| FAMILY | -13.1% | 305,185 | 208,000 | +39.344 | +671.248 |
| SUV | -12.3% | 256,236 | 197,600 | -123.106 | +642.792 |
| SPORT | -16.5% | 216,840 | 114,400 | -383.912 | +397.668 |
| PREMIUM | -10.5% | 267,088 | 120,640 | -744.387 | +367.431 |
| NICHE | -21.9% | 170,450 | 62,400 | -13.758 | +468.469 |

These are 40-quarter totals at 80% requested production from the first-pass CI #166. At 110% price the allocated demand still exceeded player production for every profile, and every produced unit sold. The profit improvement therefore comes from higher realized price on the same sold volume; it is not evidence that a 10% price increase maximizes long-run demand-adjusted profit.

**Исправленная матрица — результаты CI #168 (40 кварталов, USD 5 млрд стартового капитала).** Спрос и продажи указаны суммарно за горизонт; прибыль — cumulative operating profit, USD млн. Последние два столбца относятся к сценарию с ценой 200%.

| Profile | Allocated demand, 100% → 200% | Sold, 100% → 200% | Operating profit at 100 / 120 / 140 / 160 / 200% (USD m) | Closing inventory at 200% | Closing cash at 200% (USD bn) |
|---|---:|---:|---:|---:|---:|
| MASS_MARKET | 424,025 → 45,318 | 351,000 → 45,318 | +217.6 / +1,086.5 / +829.1 / +150.7 / -551.4 | 294,010 | 0.037 |
| FAMILY | 351,412 → 46,918 | 260,000 → 46,918 | +117.9 / +1,653.1 / +1,734.6 / +1,142.0 / -141.5 | 180,567 | 0.081 |
| SUV | 292,266 → 50,762 | 247,000 → 50,762 | -79.2 / +1,356.8 / +1,605.9 / +1,217.3 / +176.0 | 147,291 | 0.083 |
| SPORT | 259,784 → 36,903 | 143,000 → 36,903 | -396.8 / +1,555.7 / +1,851.4 / +585.6 / +621.5 | 87,208 | 0.085 |
| PREMIUM | 298,303 → 64,363 | 150,800 → 64,363 | -830.9 / +1,902.0 / +4,543.5 / +5,784.6 / +3,557.7 | 86,437 | 0.774 |
| NICHE | 218,154 → 38,235 | 78,000 → 38,235 | +62.4 / +1,268.0 / +1,807.2 / +1,034.2 / +2,214.7 | 39,765 | 4.476 |

At 140%, five profiles (MASS_MARKET, FAMILY, SUV, SPORT and NICHE) already sell fewer units than they produce and finish with inventory; PREMIUM still sells its full 150,800-unit output because allocated demand is 178,799. At 160% and 200%, all six fixed-seed profiles sell fewer units than they produce and finish with inventory. At 200%, player-allocated demand has fallen sharply; all that allocated demand is served (sales fill rate = 1), but sales are far below output. The unserved allocated demand metric measures allocated demand left unserved, not unsold production.

**Interpretation limit:** operating profit alone is not a pricing objective. Production cash is spent when vehicles are made, while the cost of unsold vehicles remains in inventory book value and is not all recognized as COGS yet; storage and obsolescence are expensed. This is why high-price scenarios can show substantial operating profit while carrying large stocks and much weaker closing cash. For example, MASS_MARKET at 200% ends with 294,010 vehicles and only about $37m cash from the $5bn diagnostic opening balance. The five-point fixed-price sweep is a diagnostic, not an optimal-price search or a recommendation to raise prices.

- Revised matrix: six profiles × five price levels (100%, 120%, 140%, 160%, 200%) × 40 quarters = 30 scenarios; request 100% of active production capacity.
- Controls remain USD 5bn diagnostic capital, manual management, no marketing/Market Research/R&D, no new assets and the same fixed profile seeds.
- Price is recomputed each quarter from the original starting price (no compounding).
- `PRICE_SENSITIVITY` now reports allocated demand, unserved allocated demand, sales fill rate, produced/sold units, actual utilization, peak inventory, inventory unit-quarters, closing stock/book value, revenue, production cash spend, COGS, storage, obsolescence, operating profit, static break-even price, final share and closing cash.
- Sweep code commit `57c34a5e2df0db4ce00e5c0d77f205640b31a6bd` passed [Android CI #168 SUCCESS](https://github.com/Jaroslav-89/AutomotiveTycoon/actions/runs/53226069299). Commit `73d82af7eaedff0791717ed1c1b0b4c7b25536b2` added demand/sales/inventory assertions but CI #169 failed because the shared-inventory threshold was set too early at 140% for PREMIUM. Corrected threshold: 160% for all six profiles, in current code commit `cff0ce8a7aa3242532a1facac1743bcc29e81eb9`; [Android CI #170 SUCCESS](https://github.com/Jaroslav-89/AutomotiveTycoon/actions/runs/53227470739) passed the price sensitivity test, `testDebugUnitTest`, `compileDebugAndroidTestKotlin` and `assembleDebug`. No tuning or price recommendation is justified by this diagnostic matrix.


## Player-first integration foundation — 2027-01-02

- Integration branch: feature/player-first-integration; umbrella Draft PR #31, base feature/ai-competitor-financing.
- Purpose: integrate player-owned feature verticals from sibling branches while keeping the existing PR #15–#30 stack untouched and unmerged.
- Parallel workstreams: W1 production management, W2 growth/licensing/partnerships, W3 engineering/product lifecycle, W4 motorsport; Wave 2 W5 finance/corporate, W6 management/analytics.
- Every workstream owns a unique feature package and docs/workstreams/<slug>.md. The coordinator owns shared GameState/quarter/persistence/navigation/analytics contracts and consolidates README/state/roadmap/handoff updates.
- Full branch topology, file ownership, test contract and prompts: docs/PARALLEL_DEVELOPMENT_PLAN.md.
