# Prompt for the next Automotive Tycoon development chat

Скопируй промт ниже целиком в новый чат.

---

Продолжаем hands-on разработку Android-игры **Automotive Tycoon**.

## Репозиторий и текущая точка

Основной репозиторий игры: https://github.com/Jaroslav-89/AutomotiveTycoon

Pinned reference / математический прототип:
https://github.com/Jaroslav-89/AutomotiveTycoonMathematicalModel

Текущая рабочая ветка: `feature/reference-offer-attractiveness-parity`.

Текущий Draft PR #24:
https://github.com/Jaroslav-89/AutomotiveTycoon/pull/24

PR #24 направлен в `feature/price-sensitivity-analysis` (Draft PR #23), то есть стек продолжается так:

`feature/reference-offer-attractiveness-parity` (#24) → `feature/price-sensitivity-analysis` (#23) → `feature/capacity-break-even-analysis` (#22) → `feature/reference-model-parity` (#21) → дальнейшие родительские feature-ветки.

Последняя проверенная CI для PR #24:
https://github.com/Jaroslav-89/AutomotiveTycoon/actions/runs/53230838500

CI #177 — SUCCESS на code commit `077230fea1e752366a70d3ee5f00a65171bff847`. Успешно прошли два теста `ReferenceOfferAttractivenessParityTest`, весь `testDebugUnitTest`, `compileDebugAndroidTestKotlin` и `assembleDebug`. После этого в PR #24 добавлялись только documentation commits; всё равно проверь актуальные PR head SHA и diff и подтверди, что Kotlin-файлы не изменились после проверенного commit.

На дату последней синхронизации PR #15–#24 были OPEN/Draft, `merged=false`; ни один PR не слит. `main` и `dev` оставались на исходном scaffold commit `b609e45af32d53e500c01376e4d06ff503edeed7`. Это нужно перепроверить по GitHub, не считать гарантированно актуальным.

Pinned mathematical reference:
`AutomotiveTycoonMathematicalModel@fbab5fd0707ba4cb573ff11b1a3005f37b82be22`.

## Обязательное чтение перед работой

Прочитай актуальные версии:

1. `README.md`
2. `docs/PROJECT_STATE.md`
3. `docs/ROADMAP_TO_PLAYABLE_GAME.md`
4. `DEVELOPMENT_WORKFLOW.md` или `docs/DEVELOPMENT_WORKFLOW.md` — проверь фактический путь в репозитории
5. `docs/ECONOMIC_MODEL_MIGRATION.md`
6. `docs/REFERENCE_MODEL_PARITY.md`
7. `docs/GAME_DESIGN.md` и связанные ADR, если они нужны для понимания первоначального замысла.

Затем проверь GitHub: активные branches, PR #15–#24, их base/head, актуальность stacked chain, mergeability, последние CI и точные tested commit SHA. Не полагайся только на этот prompt или предыдущую переписку.

## Что уже реализовано в PR #24

Вынесена формула привлекательности предложения из `QuarterResolutionEngine` в общий helper `QuarterEconomyMath.offerAttractiveness`; resolver вызывает этот helper.

Создан `ReferenceOfferAttractivenessParityTest`, сверяющий формулу с pinned reference:

- шесть игровых профилей;
- восемь price/reference-price ratios: `0.40`, `0.70`, `0.85`, `1.00`, `1.15`, `1.30`, `1.60`, `2.50`;
- крайние ratios проверяют обе clamp boundaries;
- пять model ages: `0`, `12`, `36`, `72`, `100` кварталов;
- брендовые сигналы задаются по формулам инициализации pinned prototype, чтобы не смешивать проверку формулы с отличающимися seed/default values AI-брендов;
- отдельный тест сравнивает within-segment market-share allocation двух ECONOMY offers с погрешностью не более одного покупателя.

Ограничения, которые нельзя скрывать:

- specialization learning в игре пока не портирован; формула проверяется при нулевом опыте, когда prototype specialization multiplier равен 1.0;
- reference prototype усекает долю каждой компании независимо; игра использует deterministic largest-remainder allocation и распределяет всех покупателей;
- это formula-level parity, а не matched multi-year engine parity;
- CI #175 выявил Kotlin compile issue с private `Money.toMajorUnits()`; extension перенесён в общий `QuarterEconomyMath`, после чего CI #177 прошёл.

## Результаты предыдущих экономических экспериментов

PR #22 / CI #165: capacity utilization и static break-even sweep — 6 профилей × 4 загрузки (40/60/80/100%) × 40 кварталов. Это game-only diagnostic.

PR #23 / CI #168 и #170: price sensitivity matrix — 6 профилей × 5 цен (100/120/140/160/200%) × 40 кварталов, при 100% requested production capacity. У всех профилей рост цены снижает allocated demand и realized sales. При цене 140% пять профилей заканчивают с запасом; PREMIUM всё ещё продаёт полный объём. С 160% все шесть профилей формируют непроданный склад. CI #169 выявил слишком ранний общий assertion threshold 140% для PREMIUM; порог исправлен на 160%, CI #170 SUCCESS.

Не трактуй максимальную operating profit как оптимальную цену: непроданные автомобили остаются активами в запасах, производство уже требует денежных средств, а storage/obsolescence дополнительно влияют на результат. Учитывай closing cash и inventory value.

## Следующая задача: перейти от формульной parity к matched-сценариям двух движков

Не начинай сразу с большой десятилетней матрицы. Сначала исследуй оба движка и спроектируй честный общий fixture.

Игра:
- `NewGameFactory`
- `QuarterResolutionEngine`
- `QuarterEconomyMath`
- AI policy и management plan executor
- production capacity, inventory, COGS, operating costs, market evolution, random state.

Pinned prototype (строго на commit `fbab5fd0707ba4cb573ff11b1a3005f37b82be22`):
- `SimulationEngine.kt`
- `SimulationModels.kt`
- `MarketEconomy.kt`
- `BrandEconomy.kt`
- конфигурация симуляции, создание initial companies и allocation logic.

Сначала документируй фактические различия initial company roster, сегментов, цен, качества, брендов, capacity, стартового капитала, buyers/budgets, макроэкономики, AI-поведения, производственного порядка, учета запасов/COGS и random streams.

После аудита создай первый matched fixture, выравнивающий только параметры, которые реально поддерживаются обоими движками. Не делай вид, что текущие NewGameFactory defaults автоматически совпадают с prototype.

Рекомендуемая последовательность:

1. Описать таблицу matched variables и intentional differences.
2. Выбрать минимальный контролируемый сценарий с одинаковыми компаниями/сегментами/offer inputs и сопоставимыми исходными market signals.
3. Для первого этапа по возможности отключить или фиксировать случайные внешние события; если это невозможно — сделать явный adapter/seam для подачи одинаковых exogenous inputs, не ломая production random behavior.
4. Сравнить последовательно: offer scores, segment shares, allocated demand, production/sales, revenue, inventory movement, COGS, operating costs, operating profit и cash movement.
5. Нормализовать accounting semantics перед сравнением итоговой прибыли. Не сравнивать показатели с разным смыслом.
6. Добавить deterministic tests с диагностикой по каждой компании/сегменту/кварталу.
7. Только после прохождения one-quarter fixture расширять сравнение на 4 и 40 кварталов и несколько seeds.
8. Для случайных процессов учитывать различия PRNG и порядок consumption. Одинаковый integer seed в двух разных движках НЕ означает paired randomness.
9. Категоризировать расхождения: formula mismatch, initialization mismatch, accounting mismatch, AI policy difference, random/exogenous difference или intentional game design difference.
10. Не менять economic coefficients, чтобы просто подогнать результаты. Сначала локализуй источник расхождения и обнови parity contract.

Если полная унификация требует существенного изменения обоих движков, сначала предложи минимальный adapter/test seam, не вводя тестовые hooks в production API без необходимости.

## GitHub и development workflow — обязательно соблюдать

- Продолжать от `feature/reference-offer-attractiveness-parity`.
- Следующую независимую задачу оформлять отдельной веткой, ориентировочно `feature/matched-reference-scenarios`, от текущего head PR #24.
- Создать stacked Draft PR #25 с base на PR #24. Перед созданием обязательно проверь, нет ли уже такой ветки/PR.
- Не переключать базу на `main` или `dev` и не rebase всю stacked chain без необходимости и объяснения.
- Никогда не сливать PR без моего прямого указания.
- После каждой завершённой задачи обновлять README, PROJECT_STATE, ROADMAP и затронутые технические документы.
- Обновлять handoff в PROJECT_STATE и DEVELOPMENT_WORKFLOW, чтобы разработка могла продолжаться в новом чате.
- Запускать и проверять точные GitHub Actions run/job logs. Не объявлять CI успешным только по queued/in_progress или подготовительным шагам.
- При неудаче CI читать точный лог, исправлять причину и повторять проверку.
- Не выдавать documentation-only commits за заново протестированный code commit; явно указывай tested code SHA и текущий PR head SHA.
- Не завершать работу на общих советах: изучай репозиторий, вноси конкретные изменения, запускай проверки и обновляй GitHub PR.

## Как начать в новом чате

Сначала отправь краткий план, затем самостоятельно прочитай документы и перепроверь GitHub. Не задавай вопросы, ответы на которые уже есть в документации или истории. После аудита приступай к проектированию минимального matched fixture и реализации следующего небольшого вертикального шага.