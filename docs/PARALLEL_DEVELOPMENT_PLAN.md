# Parallel Player-First Development Plan

Последнее обновление: 2027-01-02

## 1. Главная цель

Automotive Tycoon развивается прежде всего как игра об управлении собственной автомобильной компанией. AI-конкуренты создают рынок и конкуренцию, но не являются главным объектом разработки. Игрок должен иметь несколько жизнеспособных путей от небольшой компании до крупной автомобильной группы. Значимые решения требуют денег, времени, ресурсов и обязательств, несут риск и дают наблюдаемые последствия. Никаких произвольных бонусов за владение активом или абстрактных множителей роста.

## 2. Сверка первоначальных идей

| Изначальная идея | Уже реализовано | Что ещё необходимо |
|---|---|---|
| Быстрый рост небольшой компании благодаря удачным решениям | Базовые цены, выпуск, кредиты, R&D, заводы и контракты | Старт без завода, разные стартовые сценарии, ниша, лицензии, партнёрства и многолетние сценарии роста |
| Собственное и контрактное производство | Заводы, линии, строительство, расширение, временные manufacturing contracts | Назначение моделей на линии, несколько площадок, загрузка, простои, модернизация, содержание, продажа и закрытие активов |
| Комплектующие и поставщики | Не реализовано | Категории компонентов, поставщики, договоры, альтернативные источники, дефицит и влияние на себестоимость/выпуск |
| Разные сроки и компромиссы разработки | FAST/STANDARD/ECONOMICAL, риск качества, R&D-транши, ручной запуск | Инженерные стадии, прототипы, испытания, платформы, силовые установки, общие компоненты, рестайлинг и поколения |
| Лицензии, технологии и партнёрства | Концепция зафиксирована, игровой механики нет | Лицензирование платформ/технологий, royalties, сроки и ограничения прав, совместная разработка и партнёрское производство |
| Директор и полный ручной режим | Базовая система директора и review flow | Предложения по всем направлениям, долгосрочные цели и бюджеты; директор остаётся необязательным |
| Собственная или приобретённая гоночная команда | Не реализовано | Создание/покупка команды, персонал, инфраструктура, гоночная техника, сезоны, спонсоры и отложенные эффекты |
| Кредитование в зависимости от экономики | Три банка, динамические предложения, амортизация и полное досрочное погашение; AI-заимствования в PR #30 | Частичное погашение, рефинансирование, кредитная история, залоги, просрочка и реструктуризация |
| Инвесторы и корпоративный рост | Не реализовано | Частные инвестиции, акции, голоса, дивиденды, IPO, дочерние общества, холдинги, M&A и продажа подразделений |
| Объяснимые последствия решений | Базовые отчёты, рынок и прогноз | План/факт, прибыльность моделей/заводов/проектов, cash runway и объяснение причин |

Текущая базовая реализация в feature/PR не означает интеграцию в dev/main или полноту всей идеи.

## 3. Продуктовые правила

1. Player-first: сначала возможности и решения игрока; AI развивается только как конкурентная среда или отдельная обоснованная задача.
2. Полный manual mode сохраняется. Директор предлагает, игрок принимает/изменяет/отклоняет; без подтверждения ничего не исполняется.
3. Причинность вместо бонусов: лицензия влияет на права и затраты, автоспорт — на бренд и компетенции через результаты и время, завод — на выпуск через мощности и расходы.
4. Разные бизнес-модели имеют компромиссы по капиталу, срокам, марже, контролю и рискам.
5. Время пошаговое; квартал завершается только после подтверждения игроком.
6. Одинаковые GameState, решения и randomState дают одинаковый результат.
7. Вся прогрессия сохраняется в Room; изменения схемы требуют миграций и тестов.
8. Не менять экономические коэффициенты ради красивого сценария; для этого отдельный контролируемый эксперимент.
9. Прогнозы отделены от фактов и не раскрывают неизвестное будущее.
10. Новые системы получают долгосрочные тесты, если их последствия накапливаются.

## 4. Волны разработки

### Волна 1 — инструменты собственного бизнеса

Эти направления можно разрабатывать параллельно в изолированных пакетах. Интегрировать в общий runtime их нужно в обозначенном порядке.

| Код | Workstream | Ветка | Первый вертикальный срез |
|---|---|---|---|
| W1 | Управление производственными активами игрока | feature/player-production-management | Назначение моделей на линии, распределение выпуска, загрузка/простои, модернизация, остановка/консервация, продажа/закрытие активов и реальные расходы |
| W2 | Рост компании, стартовые сценарии и партнёрства | feature/player-growth-paths | Несколько стартовых положений, компания без завода, лицензии и партнёрские способы выпуска |
| W3 | Инженерия и жизненный цикл автомобилей | feature/vehicle-engineering-lifecycle | Стадии проекта, прототипы/испытания, платформы/силовые установки, обновление и завершение поколения |
| W4 | Автоспорт игрока | feature/player-motorsport-management | Создать или приобрести команду, инфраструктура/персонал, гоночный сезон, расходы, спонсорство и отложенное влияние |

Порядок интеграции: W1 → W2 → W3 → W4. Параллельная разработка не запрещена; порядок интеграции учитывает зависимости производственных контрактов, лицензий платформ и эффектов автоспорта.

### Волна 2 — капитал и стратегическое управление

| Код | Workstream | Ветка | Первый вертикальный срез |
|---|---|---|---|
| W5 | Финансы и корпоративное развитие игрока | feature/player-finance-corporate-development | Частичное погашение/refinancing/кредитная история, затем инвесторы, доли, холдинги и сделки |
| W6 | Директор, управление и аналитика | feature/player-management-analytics | Предложения по новым системам, годовые бюджеты, plan-vs-actual, прибыльность направлений и cash runway |

### Дальнейшие расширения

Supply chain и логистика; payroll/обслуживание/амортизация; развитая платформа/IP; разные гоночные дисциплины; реструктуризация/банкротства; M&A/distressed assets; долгосрочный вход/выход конкурентов. Это часть полной концепции, но не один гигантский PR.

## 5. Архитектура параллельной работы

### 5.1 Branch topology

Текущая проверенная исходная точка: feature/ai-competitor-financing, PR #30, head SHA cd619b685ed4b16c28410e2cba8d774f64e73d56.

Общая integration branch: feature/player-first-integration. Она создана от текущей вершины feature/ai-competitor-financing и содержит документационную основу. Её umbrella Draft PR направлен в feature/ai-competitor-financing.

Все workstream branches — sibling branches от актуального SHA feature/player-first-integration. Их Draft PR направляются в feature/player-first-integration, а не друг в друга, не в feature/ai-competitor-financing и не в dev/main.

    feature/ai-competitor-financing (existing PR #30)
    └── feature/player-first-integration (umbrella Draft PR #31)
        ├── feature/player-production-management (W1)
        ├── feature/player-growth-paths (W2)
        ├── feature/vehicle-engineering-lifecycle (W3)
        ├── feature/player-motorsport-management (W4)
        ├── feature/player-finance-corporate-development (W5, Wave 2)
        └── feature/player-management-analytics (W6, Wave 2)

После проверки интегратор включает sibling PR в integration branch по одному, разрешает конфликты после просмотра обеих сторон, запускает полный pipeline и обновляет umbrella PR #31. Это внутреннее объединение в общей feature-ветке. Umbrella PR не сливается в feature/ai-competitor-financing, dev или main без отдельного указания пользователя.

main и dev пока находятся на исходном scaffold commit и не являются базой для новых игровых функций.

### 5.2 Владение файлами

| Workstream | Разрешённая зона |
|---|---|
| W1 | feature/operations/** и feature/production/** |
| W2 | feature/newgame/** и новый feature/growth/** |
| W3 | feature/products/** и новый feature/engineering/** |
| W4 | новый feature/motorsport/** |
| W5 | feature/finance/** и новый feature/corporate/** |
| W6 | новые feature/management/** и feature/reports/**; headquarters/** только после согласования |

Чаты могут создавать свои domain models, pure policies, factories, use cases, ports/repositories, ViewModels, Compose components и unit tests внутри собственной зоны.

**Shared kernel принадлежит только координирующему чату:**
- core/domain/model/GameState.kt, Company.kt, Brand.kt, VehicleModel.kt и другие общие агрегаты;
- feature/quarter shared resolver/report/order/management contracts: QuarterResolutionEngine.kt, QuarterReport.kt, QuarterOrders.kt, ManagementPlans.kt, ManagementPlanningSession.kt, QuarterEconomyMath.kt;
- feature/persistence/**: snapshots/codecs, Room entities, DAO, database, repository и schema migrations;
- app navigation, Koin wiring, application shell;
- global feature/market/domain/model/MarketAnalytics.kt;
- общая фабрика мира, общие regression fixtures, Gradle и CI.

Дочерние чаты не редактируют shared kernel. Если функция требует общих изменений, чат реализует изолированную часть и записывает точный integration note в docs/workstreams/<slug>.md: требуемые поля/события, settlement, report, serialization, migration, navigation и тесты. Координатор применяет wiring. Запрещены дублирующий GameState, второй ledger/resolver или альтернативное хранилище.

### 5.3 Документация

Каждый workstream ведёт уникальный docs/workstreams/<slug>.md с scope, контрактами, тестами, ограничениями и integration note. Это исключает конфликтующие правки общих документов.

README.md, PROJECT_STATE.md, ROADMAP_TO_PLAYABLE_GAME.md, DEVELOPMENT_WORKFLOW.md и NEXT_CHAT_PROMPT.md обновляет координирующий чат после интеграции каждого workstream. Каждый дочерний чат передаёт готовые факты/абзацы и держит собственный workstream doc. Общие GAME_DESIGN/TECHNICAL_ARCHITECTURE/UX_UI_SPEC обновляются при согласовании публичного игрового контракта координирующим чатом.

### 5.4 Контракт передачи

Каждый чат обязан перечитать основные проектные документы и этот план; проверить актуальные branches/PR/CI; создать только собственную ветку; не менять чужую зону; не менять коэффициенты; добавить детерминированные unit tests на normal/boundary/rejection paths; выполнить:

    ./gradlew --no-daemon testDebugUnitTest compileDebugAndroidTestKotlin assembleDebug

Далее открыть Draft PR в feature/player-first-integration, указать base SHA, tested SHA, ограничения и integration note, дождаться завершения CI и изучить реальные logs. Pending не означает success. Текущий CI компилирует androidTest, но не запускает его на эмуляторе.

## 6. Готовые промты для отдельных чатов

Каждый промт ниже предназначен для отдельного нового чата. В каждом нужно проверить актуальный SHA integration branch на момент старта.

### W1 — Player Production Management

Продолжаем разработку Android-игры Automotive Tycoon. Твоя область — только управление производственными активами ИГРОКА.

Репозиторий: https://github.com/Jaroslav-89/AutomotiveTycoon
Создай свою ветку feature/player-production-management от актуального HEAD feature/player-first-integration. Draft PR направляй в feature/player-first-integration.

Прочитай обязательные проектные документы и docs/PARALLEL_DEVELOPMENT_PLAN.md; проверь реальное состояние GitHub.

Цель: развить существующие заводы/линии игрока. Первый вертикальный срез — назначение моделей на линии/площадки, распределение выпуска, загрузка и простои, модернизация, временная остановка/консервация, продажа/закрытие активов и реальные расходы/последствия. Обслуживание, ремонт, персонал, амортизацию и комплектующие вводи поэтапно.

Файловая зона: feature/operations/** и feature/production/**, собственные tests и docs/workstreams/player-production-management.md. Не меняй core GameState/Company/Brand/VehicleModel, quarter resolver/report/order contracts, persistence/Room, navigation/Koin и global MarketAnalytics. Если требуются общие изменения, опиши их в integration note. Не делай второй resolver или денежный ledger. Manual mode должен поддерживаться. Каждый action показывает cost, recurring cost, срок, ограничения и риски.

Создай отдельную branch от актуального integration HEAD, реализуй тесты, открой Draft PR в feature/player-first-integration, не сливай его. Запусти Gradle checks, дождись CI и изучи реальные logs. Сообщи branch/PR/SHA, тесты, ограничения и необходимые shared integrations.

### W2 — Player Growth Paths, Licensing & Partnerships

Продолжаем Automotive Tycoon. Твоя область — пути роста СОБСТВЕННОЙ компании игрока: стартовые сценарии, лицензии, технологии и партнёрства.

Создай feature/player-growth-paths от актуального HEAD feature/player-first-integration; Draft PR направляй туда же. Прочитай обязательные документы и проверь GitHub.

Первый вертикальный срез: start scenarios (стартап без собственного завода, небольшой производитель, региональный производитель), стартовые активы/капитал/обязательства, нишевое позиционирование, лицензии технологий/платформ с royalties/сроками/ограничениями, совместная разработка и партнёрские варианты выпуска. Покажи, как можно расти через контрактное производство и хорошую продуктовую стратегию до строительства собственного завода.

Не создавай фиктивные множители роста и гарантированный успех. Не дублируй существующие manufacturing agreements. Файловая зона: feature/newgame/** и новый feature/growth/**, tests и docs/workstreams/player-growth-paths.md. Не меняй shared GameState/Company/VehicleModel, quarter contracts, Room, navigation/Koin и global MarketAnalytics. Требуемые общие поля/settlement/serialization опиши в integration note. Сохрани ручной режим и review директора.

Создай свою branch, добавь tests, открой Draft PR в feature/player-first-integration, не сливай. Запусти полный Gradle pipeline, дождись CI и изучи logs; укажи SHA и integration requirements.

### W3 — Vehicle Engineering & Product Lifecycle

Продолжаем Automotive Tycoon. Твоя область — инженерия, разработка и жизненный цикл автомобилей ИГРОКА.

Создай feature/vehicle-engineering-lifecycle от актуального HEAD feature/player-first-integration; Draft PR направляй в эту же integration branch. Прочитай обязательные документы и проверь feature/products, VehicleDevelopmentProject и GitHub PR.

Цель: развить FAST/STANDARD/ECONOMICAL в стратегическую engineering program. Проработай стадии: концепция, архитектура, проектирование, прототип, испытания, доработка, подготовка производства и запуск. Спроектируй платформы, силовые установки/двигатели, трансмиссии и общие компоненты так, чтобы несколько моделей могли использовать общую архитектуру, разделяя экономию и ограничения. Добавь модернизацию, рестайлинг, поколения, старение и завершение производства. Выбери первый тестируемый вертикальный срез; не реализуй всё сразу.

Файловая зона: feature/products/** и новый feature/engineering/**, tests и docs/workstreams/vehicle-engineering-lifecycle.md. Не меняй core VehicleModel/VehicleDevelopmentProject/GameState, quarter resolver/report/order, Room snapshots, navigation/Koin и MarketAnalytics. Не создавай второй product model или независимую R&D кассу. Сохрани связь затрат/сроков/риска и ручной запуск готовой модели. Shared changes опиши в integration note.

Отдельная branch, tests, Draft PR в feature/player-first-integration, no merge. Дождись реального CI и logs; сообщи tested SHA и ограничения.

### W4 — Motorsport Management

Продолжаем Automotive Tycoon. Твоя область — гоночная команда ИГРОКА, включая создание или приобретение готового коллектива.

Создай feature/player-motorsport-management от актуального HEAD feature/player-first-integration; Draft PR направляй туда же. Изучи обязательные документы, Brand/Company и финансовые/квартальные ограничения; проверь GitHub.

Первый vertical slice: выбрать дисциплину/серию, создать команду с нуля или купить существующую; при покупке учесть персонал, инфраструктуру, оборудование, контракты и обязательства; задать расходы на команду/машину/сезон; добавить календарь, детерминированные результаты, спонсорские контракты и призовые. Результаты должны постепенно влиять на узнаваемость/репутацию бренда и инженерные компетенции через понятные показатели, охват, соответствие бренду и время. Не выдавай мгновенный бонус продаж за факт владения командой.

Файловая зона: новый feature/motorsport/**, tests и docs/workstreams/player-motorsport-management.md. Не меняй GameState, Brand, Company, QuarterResolutionEngine, QuarterReport, QuarterOrders, Room, navigation/Koin и MarketAnalytics. Создай integration note с данными, cash flows и brand/engineering effects. Сделай ограниченный slice, а не симулятор всех гоночных дисциплин. Все действия требуют решения игрока.

Своя branch, Draft PR в integration branch, no merge. Gradle checks, реальный CI/logs и точный tested SHA обязательны.

### W5 — Player Finance & Corporate Development (Wave 2)

Это направление Wave 2: перед началом проверь, что общие API W1–W4 согласованы на feature/player-first-integration. Создай feature/player-finance-corporate-development от её актуального HEAD; Draft PR направляй туда же.

Область: частичное погашение, refinancing, credit history, collateral/covenants, arrears/default/restructuring; затем частные инвесторы, акции, доли/голоса/дивиденды/IPO, дочерние компании, холдинги, M&A и продажа подразделений/IP. Разделяй debt и equity, активы компании и личное состояние акционеров, права голоса и экономические права. Условия сделок должны определять cash/debt effects и ownership rights.

Файловая зона: feature/finance/** и новый feature/corporate/**, tests и docs/workstreams/player-finance-corporate-development.md. Не меняй shared Company/GameState/QuarterResolutionEngine/QuarterReport/QuarterOrders/Room/navigation/DI — только integration note. Не создавай альтернативную бухгалтерию. Реализуй последовательно: сначала кредитные договоры и solvency stress; затем equity; затем группы/M&A.

Проверь current code/PR и интеграционные заметки, создай отдельную ветку, Draft PR, Gradle checks и дождись CI logs. Не сливай PR.

### W6 — Management, Director & Explainable Analytics (Wave 2)

Это Wave 2 после согласования W1–W4. Создай feature/player-management-analytics от актуального HEAD feature/player-first-integration; Draft PR направляй туда же.

Цель: расширить директора на все направления бизнеса. Годовые/квартальные предложения по продуктам, R&D, заводам, финансам, лицензиям/партнёрствам и автоспорту. Игрок принимает, меняет или отклоняет; ручной режим остаётся полноценным. Директор не исполняет решения сам и не видит будущие события.

Второй слой: plan-vs-actual, прибыльность моделей/заводов/проектов/автоспорта/инвестиций, cash runway, leverage и причины отклонений. Не дублируй MarketAnalytics/QuarterReport и различай actual/forecast.

Файловая зона: новые feature/management/** и feature/reports/**; headquarters только после согласования. Не меняй shared quarter models/resolver, GameState/Company/Brand, Room, global MarketAnalytics, navigation/Koin. Нужные расширения опиши в docs/workstreams/player-management-analytics.md.

Согласуй read model и decision contracts, реализуй ограниченный вертикальный срез и deterministic tests, создай branch/Draft PR, выполни Gradle checks и проверь реальный CI. No merge.

## 6. Порядок интеграции

Интегратор — единственный владелец integration branch. Он проверяет diff каждого sibling PR, file scope, tests и exact tested SHA; затем включает в integration branch по одному в порядке W1 → W2 → W3 → W4 → W5 → W6. После каждого включения подключает shared GameState/quarter settlement/report/persistence/navigation contracts и запускает полный pipeline. После каждого интегрированного направления обновляет общие документы и handoff. Umbrella PR #31 не сливать дальше без прямого указания пользователя.

## 7. Definition of Ready for integration

Workstream готов к включению, когда: player-facing scope реализован; domain — чистый Kotlin; действия имеют стоимость/срок/ограничения/риск/альтернативы; manual mode работает; тесты проверяют нормальный, граничный и отказной случаи; persistence integration описана; shared changes вынесены в integration note; полный CI зелёный на exact SHA; ограничения и будущие шаги задокументированы.