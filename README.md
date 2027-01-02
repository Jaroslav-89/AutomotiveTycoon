# Automotive Tycoon

Мобильная управленческая игра о создании и развитии автомобильной компании. Игрок принимает долгосрочные решения о продуктах, технологиях, производстве, финансах, брендах и положении компании на меняющемся мировом рынке.

Проект строится на отдельной экономической модели, развиваемой в [AutomotiveTycoonMathematicalModel](https://github.com/Jaroslav-89/AutomotiveTycoonMathematicalModel). Текущий репозиторий — полноценная игра с пользовательским интерфейсом, игровым состоянием, сохранениями, действиями игрока и постепенным расширением экономических систем.

## Текущее состояние

- Android-приложение на Kotlin и Jetpack Compose.
- Архитектура: feature-first Clean Architecture, MVVM, Navigation Compose и Koin. Последующие feature-ветки добавили доменную модель продукта, управление директором, генератор предложений, экран рассмотрения планов и первый квартальный движок (Draft PR #5–#12).
- Реализован адаптивный UI-shell: штаб-квартира, рынок, продукты, план управления, операции и финансы.
- Реализован сценарий создания нового мира: название компании/бренда, профиль стратегии, целевой сегмент, стартовый капитал и выбор директора либо ручного режима. После создания стартовые данные отображаются в штаб-квартире (PR #8, stacked).
- Добавлены доменные модели компаний, брендов и автомобилей, типизированные квартальные заказы, годовые бюджеты, общий валидатор и executor для ручных, директорских и AI-решений. Директор генерирует годовые и квартальные предложения, которые игрок может принять, изменить или отклонить; без директора доступно полностью ручное управление. Начальный мир содержит компанию игрока и четыре AI-компании. Для всех компаний работают детерминированные планы AI, единый расчёт спроса и конкурентное распределение продаж. Квартальный отчёт показывает результаты игрока, конкурентов и доли рынка. Room сохраняет полное состояние игрока и AI-компаний, randomState, сессию планирования, review proposals и историю отчётов; экран новой игры показывает сохранённые слоты с действиями продолжения и удаления. Завершение квартала сохраняет новое состояние, обновлённую сессию и отчёт одной Room-транзакцией. Добавлен базовый слой производства: собственные заводы/линии, строительство с задержкой, расширение и временное контрактное производство. Квартальный движок учитывает источники мощности, переменную наценку внешней сборки и постоянные расходы. Проекты разработки моделей теперь имеют сроки, бюджет, риск качества, поквартальное финансирование из R&D и отдельный запуск готовой модели в портфель. AI-конкуренты самостоятельно выбирают незакрытые сегменты, финансируют R&D и запускают завершённые модели; они также инвестируют в линии, заводы и контрактные мощности, используют банковское финансирование для продуктивного расширения и досрочно погашают дорогие займы при достаточной ликвидности. В PR #18 добавлена базовая система кредитования: три банка, динамический кредитный рейтинг/лимит/ставка, фиксированные договоры с квартальной амортизацией и досрочное погашение. Экран «Финансы» показывает ликвидность, кредитный профиль, предложения и действующие обязательства. В PR #19 экран «Рынок» показывает макроэкономические условия, пять сегментов, сравнение игрока с AI-конкурентами и модельные предложения; история долей рынка строится по последним восьми квартальным отчётам. Компоненты, поставщики и полная промышленная цепочка пока не моделируются.
- Основная интеграционная ветка разработки: `dev`. Stacked feature-цепочка продолжается Draft PR #24 → #25 → [#26](https://github.com/Jaroslav-89/AutomotiveTycoon/pull/26) (Market Research) → [#27](https://github.com/Jaroslav-89/AutomotiveTycoon/pull/27) (profile-driven AI) → [#28](https://github.com/Jaroslav-89/AutomotiveTycoon/pull/28) (AI Product Development) → [#29](https://github.com/Jaroslav-89/AutomotiveTycoon/pull/29) (AI Factory Investment) → [#30](https://github.com/Jaroslav-89/AutomotiveTycoon/pull/30) (AI Financial Management). PR #30 stacked на PR #29; вся цепочка остаётся Draft и не слита.
- Проектная спецификация и план первой игровой версии ведутся в `docs/`.
- GitHub Actions workflow проверяет unit tests, компиляцию androidTest и debug APK build. Multi-year regression baseline прошёл [Android CI #157](https://github.com/Jaroslav-89/AutomotiveTycoon/actions/runs/53220687962) и [#158](https://github.com/Jaroslav-89/AutomotiveTycoon/actions/runs/53221322710). Parity branch прошла [Android CI #164 SUCCESS](https://github.com/Jaroslav-89/AutomotiveTycoon/actions/runs/53222792570): все 158 unit tests, компиляция androidTest и debug APK; corrected 10-year baseline опубликован в PR #21.
- Базовый конкурентный цикл уже работает для игрока и четырёх AI-компаний: подготовка решений → общий расчёт рынка/продаж → отчёт с долями → следующий квартал. Room save slots и атомарное сохранение квартального результата реализованы в PR #15; миграции будущих версий схемы и проверка восстановления после force-stop остаются hardening-задачами. Базовые заводы и контракты добавлены в stacked Draft PR #16; проекты разработки моделей с разным сроком/риском и фактическими R&D-траншами — в stacked Draft PR #17. Кредитование и базовый финансовый экран добавлены в stacked Draft PR #18. Draft PR #20 содержит 10-летнюю сценарную матрицу; Draft PR #21 исправляет два перенесённых параметра экономики по pinned reference commit. CI #164 SUCCESS: 158 unit tests, компиляция androidTest и debug APK. Post-correction матрица показывает отрицательную cumulative operating profit для всех профилей при 40% загрузки, но это не итоговая оценка стратегий. Draft PR #22 добавляет 24 сценария (6 профилей × 4 уровня загрузки) и рассчитывает статическую цену безубыточности на фактическом объёме продаж; Android CI #165 SUCCESS: все сценарии прошли, а `testDebugUnitTest`, компиляция androidTest и `assembleDebug` завершились успешно. При 80% загрузки Mass Market и Family прибыльны, Niche близок к безубыточности; SUV/Sport/Premium остаются убыточными. Draft PR #23 содержит 30 сценариев price sensitivity (6 профилей × 5 цен × 40 кварталов). CI #166 выявил supply constraint в первом проходе (80% выпуска полностью продавалось). Исправленная матрица на 100% мощности и ценах 100/120/140/160/200% прошла CI #168 SUCCESS. При 140% непроданные запасы появились у пяти профилей; PREMIUM впервые закончил период с запасом на 160%. CI #169 выявил слишком ранний порог в новом assertion: PREMIUM ещё продаёт весь выпуск при 140%. Порог исправлен на 160% в commit `cff0ce8`; CI #170 SUCCESS подтвердил исправленные assertions, unit tests, компиляцию androidTest и сборку debug APK. Прибыль нельзя трактовать отдельно от запасов и ликвидности: это не поиск оптимальной цены. Следующая экономическая задача — matched comparison с pinned reference с согласованным учетом запасов/COGS, конкурентов, AI и рыночных циклов. [Draft PR #24](https://github.com/Jaroslav-89/AutomotiveTycoon/pull/24) (`feature/reference-offer-attractiveness-parity`) начинает формульную сверку привлекательности предложений с pinned prototype на старте игры: CI #175 нашёл compile error после выноса Money extension; общая конвертация исправлена в commits `0ba3af3`/`077230f`, CI #177 SUCCESS подтвердил оба parity tests, unit tests, компиляцию androidTest и сборку debug APK. Multi-year parity остаётся отдельной задачей.
- Подробная карта первоначальных идей, статуса реализации и критериев первого играбельного релиза: [ROADMAP_TO_PLAYABLE_GAME.md](docs/ROADMAP_TO_PLAYABLE_GAME.md).

См. [PROJECT_STATE.md](docs/PROJECT_STATE.md), чтобы узнать, что уже сделано и что является следующим шагом.

## Основные документы

- [Концепция и игровой дизайн](docs/GAME_DESIGN.md)
- [UX/UI спецификация](docs/UX_UI_SPEC.md)
- [Техническая архитектура](docs/TECHNICAL_ARCHITECTURE.md)
- [Архитектурные решения (ADR)](docs/ARCHITECTURE_DECISIONS.md)
- [План переноса экономической модели](docs/ECONOMIC_MODEL_MIGRATION.md)
- [Сверка с pinned reference model](docs/REFERENCE_MODEL_PARITY.md)
- [Состояние и план проекта](docs/PROJECT_STATE.md)
- [Процесс разработки](docs/DEVELOPMENT_WORKFLOW.md)
- [Промт для продолжения разработки в новом чате](docs/NEXT_CHAT_PROMPT.md)
- [План параллельной player-first разработки и промты workstreams](docs/PARALLEL_DEVELOPMENT_PLAN.md)

## Принципы проекта

1. **Экономическая причинность.** Продажи, лояльность, финансовые результаты и банкротства должны быть следствием решений, рыночных условий и ограничений.
2. **Пошаговое управление.** Игровое время движется только после подтверждения решений игрока.
3. **Детерминированное воспроизведение.** Случайные события зависят от seed и состояния мира, чтобы результаты можно было тестировать и воспроизводить.
4. **Постепенное усложнение.** Новые системы подключаются поэтапно и не требуют полного переписывания уже работающих подсистем.
5. **Адаптивный интерфейс.** Поддерживаются портретная и альбомная ориентации; компоновка меняется в зависимости от доступного пространства.
6. **Сохранение прогресса.** Состояние мира, очередь решений и история отчётов должны переживать закрытие приложения и обновления схемы сохранения.

## Технологии

- Kotlin
- Android
- Jetpack Compose + Material 3
- Navigation Compose
- MVVM + Lifecycle ViewModel + Coroutines/Flow
- Koin (DI)
- Room 2.8.5 + KSP для игровых сохранений; Preferences DataStore для пользовательских настроек пока не подключён
- Gradle Kotlin DSL
- JUnit, Coroutines Test и AndroidX UI tests

Точные версии инструментов и библиотек задаются в Gradle Version Catalog: `gradle/libs.versions.toml`.

## Быстрый старт

Откройте проект в Android Studio и дождитесь синхронизации Gradle. Для локальной проверки используйте Gradle Wrapper:

```bash
./gradlew --no-daemon testDebugUnitTest compileDebugAndroidTestKotlin assembleDebug
```

## Разработка

Работа ведётся через feature-ветки от `dev`. Изменения открываются Draft Pull Request в `dev`; зависимые задачи могут использовать stacked PR. Не выполнять слияние без отдельного согласования. Подробности — в [DEVELOPMENT_WORKFLOW.md](docs/DEVELOPMENT_WORKFLOW.md).


## Дорожная карта до играбельной версии

Сводка первоначальных идей, реально реализованных систем, оставшихся блокеров и критериев первого playable release находится в [ROADMAP_TO_PLAYABLE_GAME.md](docs/ROADMAP_TO_PLAYABLE_GAME.md). Этот документ следует читать вместе с [PROJECT_STATE.md](docs/PROJECT_STATE.md) перед продолжением разработки в новом чате.


## Matched reference comparison (Draft PR #25)

Draft PR #25, branch feature/matched-reference-scenarios stacked over PR #24, adds a controlled Q1 fixture with an explicit post-planning market and player/competitor orders. It normalizes two MASS_MARKET / ECONOMY offers to the pinned reference brand formulas and records production, sales, inventory, COGS, operating profit and cash flow separately. This is not yet a direct pinned SimulationEngine Q1 result: the prototype runner accepts no external world/order inputs and years=1 executes four quarters. See docs/REFERENCE_MODEL_PARITY.md section 17.


## Matched reference Q1 (Draft PR #25)

Draft PR #25 adds a controlled Q1 market/competitor fixture. A companion test-only reference adapter is available in [Mathematical Model Draft PR #11](https://github.com/Jaroslav-89/AutomotiveTycoonMathematicalModel/pull/11). The fixture matches offer scores and affordability, with a one-buyer allocation rounding difference (reference truncation vs game largest remainder). It also reconciles production cash spend, COGS, inventory carrying value, operating profit and cash flow separately. The reference adapter is a pure-stage test harness, not a one-quarter execution of the full private-state SimulationEngine. Details and limits are in docs/REFERENCE_MODEL_PARITY.md section 17.


## Market Research forecast (Draft PR #26)

Экран «Рынок» получает предварительный прогноз спроса, продаж, выпуска, запасов и выручки по сегментам на основе текущих рыночных условий и планируемых решений. Уровни Market Research меняют ширину диапазона неопределённости; прогноз не влияет на фактическое разрешение квартала. Реализация и границы описаны в Draft [PR #26](https://github.com/Jaroslav-89/AutomotiveTycoon/pull/26) и `docs/GAME_DESIGN.md`.


## AI competitor strategies (Draft PR #27)

AI-конкуренты используют StrategicProfile для ценовой позиции, запаса, маркетинга и Market Research. Затем они могут самостоятельно разрабатывать модели, инвестировать в производственные линии/заводы и выбирать банковское финансирование для окупаемого расширения. Денежные средства имеют приоритет перед кредитом; дорогой долг может быть досрочно закрыт при сохранении ликвидности. Политики детерминированы и используют общее состояние до рыночного сюрприза. Детали — в docs/GAME_DESIGN.md и Draft PR #27–#30.


## AI product development (Draft PR #28)

AI-конкуренты теперь могут самостоятельно запускать R&D-программы для выхода в новые сегменты: выбирают перспективный незакрытый сегмент с учётом спроса и конкурентных предложений, задают профильную цену, качество, срок и риск. Разработка оплачивается поквартально в пределах 2% текущих денежных средств компании; при недостатке доступных средств проект приостанавливается. После завершения AI автоматически выводит новую модель на рынок. Экран «Рынок» показывает R&D-расходы конкурентов и прогресс разработки. Детали — в Draft [PR #28](https://github.com/Jaroslav-89/AutomotiveTycoon/pull/28).


## AI competitor financing (Draft PR #30)

AI-конкуренты не берут кредиты просто потому, что банк предлагает лимит. Сначала используется собственная ликвидность; заем разрешён только для расширения принадлежащей компании линии или строительства завода, если прогнозируемая маржа способна обслуживать платежи. Краткосрочное контрактное производство и текущие операционные убытки банковским долгом не финансируются. Дорогой кредит можно досрочно закрыть, если ожидаемая экономия процентов выше комиссии и после выплаты сохраняется операционный резерв. Экран «Рынок» показывает долг, рейтинг, активные договоры и фактические потоки по займам конкурентов.


## Player-first development strategy

Главный приоритет следующих этапов — возможности игрока: управление собственным производством, рост небольшой компании через сценарии старта/лицензии/партнёрства, инженерия и жизненный цикл автомобилей, собственная гоночная команда, затем корпоративные финансы и управленческая аналитика. AI остаётся средством конкурентной среды, а не главным направлением разработки.

Параллельные workstreams, правила интеграции и готовые промты описаны в docs/PARALLEL_DEVELOPMENT_PLAN.md. Общая интеграционная ветка — feature/player-first-integration; sibling Draft PR направляются в неё. Shared GameState, quarter resolver, Room persistence, основную навигацию и глобальную аналитику интегрирует координирующий чат.
