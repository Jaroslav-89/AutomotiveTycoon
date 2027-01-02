# Technical Architecture

## 1. Цели архитектуры

Архитектура должна отделять экономические расчёты от Android UI, поддерживать сохранение и восстановление мира, детерминированное прохождение кварталов и постепенное добавление игровых систем.

Основной поток данных:

`Compose UI → Presentation/ViewModel → Game Application → Domain/Economy Engine → Game State + Events + Reports → Persistence`

UI не вызывает внутренние формулы экономики и не изменяет состояние мира напрямую.

## 2. Текущая основа

Репозиторий начинается с Android-приложения на Kotlin и Jetpack Compose. На старте не нужно немедленно дробить проект на большое количество Gradle-модулей. Сначала выделяем логические пакеты и стабильные границы; физическое разделение на Gradle modules выполняется, когда появляется реальная необходимость.

Предлагаемая структура внутри приложения:

- `domain/model` — типы игрового мира и значения;
- `domain/economy` — расчёты рынка, спроса, производства и финансов;
- `domain/systems` — продуктовые, брендовые, финансовые, кадровые и другие игровые системы;
- `application` — сценарии, команды игрока, квартальный цикл и координация систем;
- `data/save` — сериализация, хранилище и миграции сохранений;
- `presentation` — ViewModel и модели отображения;
- `ui` — Compose-экраны, навигация, компоненты и тема.

Когда экономика и UI станут достаточно крупными, domain/economy и domain/model можно выделить в отдельный Kotlin/JVM Gradle-модуль без Android-зависимостей.

## 3. Игровое состояние

Главный агрегат — `GameState`. Он должен содержать как минимум:
- идентификатор сохранения, версию схемы и seed;
- календарь: год, квартал и фазу хода;
- макроэкономическое состояние;
- компании игрока и AI-компаний;
- сегменты рынка и состояние конкуренции;
- бренды, продукты, проекты и производственные активы;
- финансы, долги и договорные обязательства;
- управляющих и организационную структуру;
- активные события, решения и журнал истории.

По мере появления систем состояние расширяется через отдельные типы и идентификаторы. Не хранить одну и ту же сущность в нескольких независимых местах.

Деньги и другие величины, требующие точной арифметики, должны использовать типы с явными единицами/валютой. Избегать неограниченного использования безразмерных `Double` для финансовых расчётов. Для денежных значений определить согласованное представление и правила округления.

## 4. Квартальный API

Вместо единственного вызова, который симулирует много лет целиком, игровой движок предоставляет переход состояния на один квартал.

Концептуальный интерфейс:

```kotlin
fun advanceQuarter(
    state: GameState,
    orders: QuarterOrders
): QuarterResolution
```

`QuarterOrders` — подтверждённые решения игрока на текущий квартал. Они валидируются до выполнения.

`QuarterResolution` содержит:
- новое состояние мира;
- события квартала;
- финансовый отчёт;
- рыночные и операционные показатели;
- предупреждения и объяснения результата.

Функция должна быть детерминированной: одинаковые входные состояние, заказы и случайное состояние дают одинаковый результат. Не читать системное время, сетевые данные или случайные значения без контролируемого источника внутри экономического движка.

## 5. Команды игрока

Команды отражают намерение игрока и проходят слой валидации. Примеры:
- установить цену продукта;
- задать маркетинговый бюджет;
- изменить производственный план;
- запустить проект разработки;
- изменить длительность и ресурсы проекта;
- провести исследование;
- построить или расширить завод;
- заключить контрактное производство;
- взять кредит;
- назначить директора;
- купить актив/компанию или принять инвестиции.

Команды не должны содержать уже рассчитанные финансовые эффекты. Они описывают решения, а экономика вычисляет их последствия.

Нужно различать черновые решения в UI и подтверждённые заказы квартала. Пользователь должен иметь возможность изменить черновой план до завершения квартала.

## 6. Фазы игрового хода

Рекомендуемая машина состояний:
- `PLANNING` — игрок изучает ситуацию и меняет план;
- `RESOLVING` — выполняется расчёт квартала;
- `REPORT` — показываются результаты и журнал событий.

Переход из `PLANNING` в `RESOLVING` разрешается только после валидации и явного подтверждения. После успешного расчёта фиксируется новый `GameState`, формируется отчёт и открывается `REPORT`. Переход к следующему кварталу переводит игру в `PLANNING`.

На первой версии можно выполнять расчёт локально и синхронно, если он укладывается в приемлемое время. Долгие операции должны иметь возможность перейти на фоновой worker без изменения доменного контракта.

## 7. Детерминизм и случайность

Каждая новая игра получает seed. Случайность должна быть контролируемой и воспроизводимой. Предпочтительно хранить явное состояние генератора или получать независимые deterministic sub-seeds от seed мира, квартала и подсистемы. Это предотвращает изменение результатов старых систем при добавлении случайных вызовов в новую систему.

AI-компании используют только информацию, доступную им в текущем состоянии и через их модель исследований/прогнозов. Будущие случайные события не должны раскрываться ИИ заранее.

## 8. Сохранения

Сохранение должно включать полный игровой state, текущую фазу, черновые или подтверждённые заказы, seed/состояние случайности и историю последних отчётов.

Требования:
- сериализация и десериализация отделены от UI;
- у сохранения есть версия схемы;
- миграции выполняются последовательно от старой схемы к новой;
- запись атомарна или защищена от частично записанного файла;
- пользователь может восстановить предыдущий доступный autosave при повреждении последнего;
- формат сохранения покрыт тестами round-trip и миграций.

Автосохранение — после успешного расчёта квартала и после других значимых изменений, определённых продуктовой логикой. Нельзя считать сохранение успешным до подтверждения записи.

## 9. Системы и границы ответственности

Экономический движок координирует порядок применения подсистем. Каждая система отвечает за собственную область:
- MacroEconomy;
- MarketDemand;
- Competitors/AI;
- BrandsAndReputation;
- ProductLifecycle;
- Engineering/R&D;
- Production/Supply;
- Finance/Debt;
- Management;
- CorporateStructure;
- Motorsport.

Не все системы нужны в первой версии. Новая система добавляется вместе с типами состояния, командами, отчётами и тестами. Межсистемные эффекты передаются через явно определённые результаты/события, а не через скрытое изменение глобального состояния.

Порядок квартального расчёта фиксируется и документируется: макроэкономика и события → решения компаний → спрос/ценообразование → производство/поставки → продажи/запасы → финансовые потоки → брендовые эффекты/лояльность → отчёт и переход состояния. Окончательный порядок уточняется по мере интеграции экономической модели и должен соответствовать причинности.

## 10. Android UI

Compose UI подписывается на состояние через ViewModel и отображает UI state. ViewModel отправляет команды в application layer и обрабатывает результаты. UI не хранит авторитетное игровое состояние.

Навигация должна учитывать ширину и ориентацию устройства. Использовать adaptive layouts: bottom navigation на телефоне в портрете, navigation rail или боковую панель в альбомной ориентации и на больших экранах.

Смена конфигурации не должна сбрасывать план игрока или вводимые значения. Для устойчивого состояния использовать ViewModel и сохранение минимального UI state через SavedStateHandle; игровые данные остаются в игровом хранилище.

## 11. Перенос экономической модели

Существующий репозиторий [AutomotiveTycoonMathematicalModel](https://github.com/Jaroslav-89/AutomotiveTycoonMathematicalModel) — источник формул, исследований, результатов экспериментов и проверенных стратегических зависимостей.

Переносить функциональность постепенно:
1. описать публичный контракт и единицы измерения существующей модели;
2. зафиксировать тестовые сценарии и ожидаемые результаты;
3. выделить независимые доменные типы;
4. адаптировать расчёты к переходу на один квартал;
5. сравнить результаты новой реализации с эталонными сценариями;
6. подключать UI только после появления стабильного application API.

Не переносить лабораторные CSV-эксперименты, Android UI прототипа или технические ограничения старого проекта в игровой runtime без проверки необходимости.

## 12. Тестирование

- Unit tests для доменных типов, формул и валидации команд.
- Determinism tests: одинаковый state + orders + random state дают одинаковый результат.
- Golden/scenario tests для сравнения с эталонными сценариями экономической модели.
- Property tests для инвариантов: деньги, производство, долги, идентификаторы, фазы.
- Save/load round-trip и миграции версий.
- ViewModel tests для сценариев планирования и завершения квартала.
- Compose UI tests для навигации, адаптивности, ключевых форм и отчётов.

## 13. Нефункциональные требования

- Экономический движок остаётся независимым от Android framework.
- Нет сетевой зависимости для расчёта локального квартала.
- Сохранения не зависят от конкретного размера экрана.
- Все длительные расчёты допускают отмену/индикацию выполнения.
- Логи и диагностические данные не должны раскрывать личные пользовательские данные.
- Изменения модели сохранения сопровождаются миграциями и документацией.


## 14. Реализованный адаптивный UI-shell

Первая Compose-оболочка размещена в `ui/shell/AutomotiveTycoonApp.kt`. Она использует Material 3 `Scaffold` и выбирает нижнюю навигацию при ширине окна меньше 600 dp либо `NavigationRail` при ширине от 600 dp. Выбранный раздел хранится через `rememberSaveable`.

Этот UI state не заменяет `GameState` и не содержит экономики. Экраны пока отображают пустые состояния, финансовые значения не подменяются моковыми числами. Доменные данные, ViewModel и игровые команды будут подключены отдельными задачами.


## 15. Реализованная первая версия доменной основы

Реализация находится в `app/src/main/java/com/jaroapps/automotivetycoon/domain/model`.

- `Money` использует `Long` в минимальных единицах валюты; любые операции над разными валютами запрещены до явного FX-конвертера. Арифметика проверяет переполнение через exact operations.
- `CurrencyCode` пока включает USD, EUR, GBP и JPY. JPY имеет один минимальный учётный unit на одну основную единицу; остальные перечисленные валюты — 100.
- `GameCalendar` инкапсулирует валидацию календаря и переход кварталов.
- `CompanyId` и `BrandId` — типизированные строковые идентификаторы.
- `Company` хранит деньги компании отдельно от будущего состояния акционеров.
- `Brand` хранит клиентское восприятие и лояльность отдельно от юридической структуры владения.
- `MarketState` содержит макроэкономические индексы и состояние каждого из пяти базовых сегментов.
- `GameStateValidator` проверяет ссылочную целостность компаний и брендов, компанию игрока и единообразие валюты мира.

Эта структура пока не сериализуется и не является публичным игровым API. При добавлении новых агрегатов нужно определить их идентификаторы и отношения до подключения экономических расчётов. Unit tests проверяют точную арифметику, переполнение, валютные ограничения, переход календаря и основные инварианты GameState.


## 16. Перенос существующей экономической модели

Подробная карта соответствия и этапы переноса описаны в [ECONOMIC_MODEL_MIGRATION.md](ECONOMIC_MODEL_MIGRATION.md).

Исходный прототип закреплён на snapshot commit `fbab5fd0707ba4cb573ff11b1a3005f37b82be22` репозитория AutomotiveTycoonMathematicalModel (ветка `feature/management-era-diagnostics`, открытый Draft PR #6).

Повторно используемые чистые формулы уже разделены по файлам:
- `MarketEconomy.kt` — affordability, income preference, obsolescence, specialization;
- `BrandEconomy.kt` — awareness, reputation, satisfaction, segment loyalty;
- `ManagementEconomy.kt` — director traits/archetypes, management multipliers и slow market regime.

Но `SimulationEngine.run(config)` остаётся длинным запуском всей симуляции: mutable `CompanyState`, активное событие, циклы рынка и генератор случайных чисел создаются и хранятся внутри одного вызова. Существующий engine нельзя использовать как возобновляемый квартальный API без выделения и сохранения всего скрытого состояния.

Новый engine будет переносить функции по частям и сравнивать результаты с эталонными сценариями старой модели. Прототип хранит финансовые величины в `Double`, новая игра — в `Money` на целых минимальных единицах; переход выполняется через явный адаптер и правила округления. Случайное состояние новой игры должно быть сериализуемым и воспроизводимым после закрытия приложения.


## 17. VehicleModel и квартальный план игрока

В домене добавлена `VehicleModel`, принадлежащая бренду через `brandId`; компания владеет продуктом через свой набор `productIds`. Это позволяет одной компании иметь несколько брендов и несколько моделей под каждым брендом без дублирования владельца в продуктовой сущности.

Первая модель содержит:
- сегмент назначения;
- текущую листовую цену и базовую себестоимость единицы;
- нормализованный индекс качества;
- статус ACTIVE/DISCONTINUED;
- складской остаток;
- возраст модели и номер поколения.

Завод, производственная линия и R&D-проект остаются отдельными сущностями и не смешиваются с продуктовой карточкой.

Модель и валидатор заказов покрыты unit tests; CI run #8 успешно выполнил `testDebugUnitTest` и `assembleDebug` для текущего кода.

`QuarterOrders` представляет частичный план игрока на один квартал:
- `productOrders`: цена и целевой объём выпуска по `ProductId`;
- `marketingBudgetsByBrand`: маркетинговый бюджет по `BrandId`;
- `marketResearchLevel`: NONE/BASIC/ADVANCED/PREMIUM.

Отсутствующая запись по продукту или бренду означает, что игрок не меняет соответствующую часть текущего плана. Цена должна быть положительной и в валюте мира; выпуск и маркетинговый бюджет не могут быть отрицательными. Команды доступны только при `GamePhase.PLANNING`, для активной компании игрока и принадлежащих ей активных продуктов/брендов.

Указанный выпуск — целевой управленческий план, не гарантированный объём фактического производства. Resolver ограничивает его суммой operational production-line capacity и действующих manufacturing contracts, а также ликвидностью. Доступность компонентов и поставщиков остаётся будущей подсистемой.

`MarketResearchLevel` повторяет коэффициенты forecast accuracy и базовые номинальные расходы reference-прототипа. Исследование сужает неопределённость прогноза, но не изменяет фактические рыночные параметры и не раскрывает будущие события. Расход переводится в `Money` с валютой игрового мира.


## 18. Feature-first Clean Architecture по образцу DailyBrain

В качестве референса принят [DailyBrain, ветка feature/rock-paper-scissors](https://github.com/Jaroslav-89/DailyBrain/tree/feature/rock-paper-scissors), snapshot commit `7f5b84264bb94de8f8c1bec5bf5f2ab126cce546`. Переносится архитектурный подход и совместимый стек, а не реализация механики сетевой игры.

### 18.1. Структура пакетов

```text
app/
  app/
    AutomotiveTycoonApplication.kt
    di/
  navigation/
  core/
    domain/model/
    ui/components/
    database/              # Room при реализации сохранений
    datastore/             # DataStore для настроек
  feature/
    headquarters/
      domain/
      data/
      presentation/
    market/
      domain/
      data/
      presentation/
    products/
      domain/
      data/
      presentation/
    operations/
      domain/
      data/
      presentation/
    finance/
      domain/
      data/
      presentation/
    quarter/
      domain/model/
      domain/usecase/
      data/
      presentation/
  ui/
    shell/
    theme/
```

Не каждый feature обязан сразу иметь все три слоя. Пока у раздела нет бизнес-логики или собственного источника данных, достаточно presentation; пустые domain/data пакеты не создаются формально.

### 18.2. Направление зависимостей

`Compose Screen → ViewModel → UseCase → Domain Repository interface ← Data Repository implementation → Room/other data source`

- Presentation отображает состояние и передаёт намерения игрока.
- ViewModel координирует состояние UI и вызывает use cases.
- UseCase представляет отдельное бизнес-действие или сценарий.
- Domain содержит модели, правила, валидацию и интерфейсы репозиториев.
- Data содержит реализации репозиториев, DAO, сериализацию и маппинг.
- Koin собирает граф зависимостей на уровне приложения.

Не создавать искусственный use case для каждого геттера или простого преобразования. Смысл use case — отдельная пользовательская операция или бизнес-сценарий.

### 18.3. Presentation contracts

Каждый сложный экран предоставляет неизменяемый `UiState` и ViewModel со `StateFlow<UiState>`. Compose использует lifecycle-aware collection. ViewModel не содержит авторитетное игровое состояние и не рассчитывает экономику; эти операции выполняются domain/application слоем.

Навигационный back stack принадлежит Navigation Compose, а не локальному enum-state в корневом Composable.

### 18.4. Технологический стек

- Kotlin и Jetpack Compose Material 3.
- Navigation Compose.
- Lifecycle ViewModel и lifecycle-aware Flow collection.
- Kotlin Coroutines / Flow / StateFlow.
- Koin Android + Koin Compose.
- Room + KSP для сохранений/истории — добавляются вместе с persistence.
- Preferences DataStore для пользовательских настроек — добавляется при реализации settings.
- JUnit, kotlinx-coroutines-test и AndroidX UI tests.

Firebase не включается в первую single-player версию: игровой цикл должен полностью работать без сети.

### 18.5. Изоляция домена

`core/domain` и `feature/*/domain` не импортируют Android framework, Compose, Navigation, Koin, Room или Firebase. Денежная арифметика, валидация и детерминированная экономика остаются в чистом Kotlin.

Пока используется один Gradle-модуль `:app`. Отдельный Kotlin/JVM-модуль для simulation engine рассматривается после стабилизации квартального API, а не заранее.

### 18.6. Первый этап миграции

- Общие игровые модели перемещены в `core/domain/model`.
- `QuarterOrders`, `MarketResearchLevel` и валидация вынесены в `feature/quarter/domain/model`.
- Добавлены Koin Application bootstrap и DI module.
- Навигация использует Navigation Compose и пять feature destinations.
- Штаб-квартира использует ViewModel + StateFlow и lifecycle-aware collection.
- Сохранена адаптивная нижняя/боковая навигация. Главная панель использует вертикальную прокрутку, чтобы не обрезать содержимое на коротких экранах.

RoomGameRepository уже является production adapter для игровых сохранений; Preferences DataStore остаётся отдельной будущей подсистемой пользовательских настроек.


## 14. Директора и управленческие предложения

Директор — доменная сущность с типизированным DirectorId, архетипом и нормализованными характеристиками: анализ рынка, операционная дисциплина, финансовая дисциплина, адаптивность, продуктовое видение, склонность к риску и коммерческий навык. Начальные значения семи архетипов согласованы с reference-прототипом; пользовательская вариация характеристик должна генерироваться детерминированно от seed мира.

Company.directorId является nullable-ссылкой. null означает явный режим полностью ручного управления. В GameState хранится каталог директоров и проверяется целостность ссылок; один директор не может одновременно быть назначен нескольким компаниям. Отсутствие директора не должно давать скрытый экономический штраф.

Предложение моделируется отдельно от подтверждённого решения через типизированный контракт ManagementProposal<TDecision>. В нём фиксируются автор-директор, год, период (годовой или квартальный), исходные рекомендации и результат рассмотрения:
- PENDING — черновик, который ещё нельзя исполнять;
- ACCEPTED_UNCHANGED — к исполнению допускается исходная рекомендация;
- EDITED — к исполнению допускается сохранённая редакция игрока;
- DECLINED — рекомендация отклонена и не создаёт команд.

Годовой и квартальный payload остаются типизированными на уровне соответствующего feature: например, годовая стратегия будет отдельным AnnualManagementPlan, а квартальные предложения будут использовать контракт квартальных заказов. Утверждённое решение проходит ту же валидацию, что и вручную созданный план. Сам генератор рекомендаций и интеграция с игровым циклом добавляются отдельной задачей; доменная модель не считает рекомендацию автоматически применённой.

Генератор использует только текущее известное состояние и доступную компании информацию. Характеристики влияют на содержание рекомендаций и оценку компромиссов, а не на скрытые прямые множители денег/прибыли.


## 15. Создание новой игры и текущее хранилище

Сценарий создания мира находится в feature/newgame:
- NewGameConfig — валидированный набор пользовательских параметров и seed;
- NewGameFactory — чистая детерминированная фабрика GameState;
- CreateNewGameUseCase — сценарий создания и публикации состояния в репозитории;
- GameRepository — доменный интерфейс текущего сохранения;
- InMemoryGameRepository — временный data adapter на StateFlow.

Фабрика создаёт компанию, бренд, одну VehicleModel и начальное состояние пяти сегментов рынка. Все идентификаторы формируются из seed, поэтому одинаковая конфигурация даёт одинаковый начальный GameState. Seed создаётся при подтверждении формы и сохраняется в состоянии мира.

HeadquartersViewModel подписывается на GameRepository.currentGame и преобразует доменное состояние в UiState. Compose не читает GameRepository и не вызывает NewGameFactory напрямую.

InMemoryGameRepository существует только для проверки сквозного потока создания мира. Полный процесс закрытия/запуска приложения пока не сохраняет прогресс. Перед появлением этой гарантии необходимо подключить Room, сериализовать полный GameState, директоров, управленческие предложения, текущие планы и состояние случайности, а затем покрыть round-trip и миграции тестами.


## Management planning and director succession contracts

The game layer uses its own contracts rather than importing the mathematical-model runner. `AnnualManagementPlan` and `ManagementSpending` live in `feature/quarter/domain/model`, next to `QuarterOrders`, because they coordinate annual budgets with product/brand quarter orders. The shared core `ManagementProposal<TDecision>` remains generic and does not depend on feature types.

`ApprovedManagementPlan` binds a target `GameCalendar`, an annual plan, quarter orders and separate approval metadata for annual and quarterly decisions. Manual, player-approved director and AI sources produce the same `ExecutableManagementOrders` shape. `ManagementPlanApprovalFactory` accepts only reviewed proposals whose executable decisions exactly match the approved payload. The plan validator calls `QuarterOrdersValidator`, checks base-currency amounts, year-to-date plus current-quarter budgets, available cash and the desired minimum cash reserve.

The validator receives year-to-date spending from the caller. It does not derive actual spending by subtracting cash balances, because cash also changes through revenue, production, debt and other financial events. The future `QuarterResolution`/report must supply audited expense totals. R&D and capital investment exist as annual budget envelopes only until engineering projects and factory assets have real execution contracts.

`DirectorAppointment` is part of the core GameState aggregate. `DirectorAppointmentPolicy.scheduleForNextQuarter` records a pending change without mutating Company.directorId. The future quarter-start workflow calls `applyAtQuarterStart` after the calendar moves and before decisions are formed. Applied appointments remain in GameState history. GameStateValidator checks director/company references, chronology, duplicate company-quarter appointments and effective/status consistency.

The initial factory creates deterministic IDs for the full seven-director roster. Only the selected archetype is assigned to the player's company; no selection means `Company.managementMode == MANUAL`. Changing to null at a later quarter uses the same appointment path.


## Director proposal generation

`DirectorManagementProposalGenerator` is a pure Kotlin domain policy in `feature/quarter/domain/model`. It reuses `ManagementProposal<TDecision>`, `AnnualManagementPlan`, `ManagementSpending`, `QuarterOrders` and the existing plan validator; it does not introduce a second command model.

- `annualProposal(state)` is valid only in PLANNING/Q1. `quarterlyProposal(state, annualPlan, yearToDateSpending)` is valid in any PLANNING quarter and requires the annual plan for the current year.
- Both methods return null when the player company has no assigned director. An active company and a valid director reference are required.
- The annual focus score is a deterministic weighted sum of normalized segment reach, preference, affordability, brand loyalty, portfolio quality/fit and price ease; director traits adjust the corresponding weights.
- The annual discretionary envelope is calculated in basis points from cash, risk tolerance and financial discipline. Four trait-derived category weights are normalized; all money splits and remainders are computed using integer minor units with overflow-checked arithmetic.
- Quarterly marketing and research budgets use remaining annual envelopes divided by the number of quarters still in the year. Research level is capped by director market insight, the annual maximum, remaining annual research budget and cash above the minimum reserve. Marketing is distributed deterministically across sorted brand IDs.
- Proposal IDs are stable for company/director/year/quarter. Results always start as PENDING; there is no hidden approval or execution path.

The generator includes current model prices and conservative production targets within 75% of the abstract company-wide quarterly quota. Player edits are validated before approval. The proposal and review UI are wired to the planning repository; the planning repository remains in-memory.


## Management planning review flow

The player-facing planning workflow is feature-owned by `feature/quarter`:

- `ManagementPlanningSession` aggregates the current `GameCalendar`, game save ID, annual review, quarterly review and year-to-date actual spending. The game save ID prevents a newly-created world with the same calendar date from inheriting the previous world's planning state.
- `ManagementDecisionReview<T>` keeps the proposal payload and approved player decision separate. A director-sourced decision must equal `proposal.decisionsForExecutionOrNull()`; a manual replacement may retain only a declined proposal for audit.
- `ManagementPlanningRepository` is the persistence port. `InMemoryManagementPlanningRepository` is the current adapter and is deliberately temporary; it is not a durable save system.
- `InitializeManagementPlanningSessionUseCase` creates the annual proposal in Q1, carries the approved annual plan across quarters of the same save/year, resets quarterly decisions at a new period and generates the next quarterly proposal only after the annual plan is approved.
- `ReviewManagementProposalUseCase` owns accept/edit/decline/manual-save operations. Before storing quarterly decisions it uses `QuarterOrdersValidator` and `ManagementPlanExecutor`; invalid orders are not saved as approved decisions.
- `ManagementPlanningViewModel` observes both game and planning repositories. The Compose screen is connected to the navigation section `management` and to a shortcut from Headquarters.

The UI edits annual budget envelopes/strategic focus and quarterly model prices/production targets, marketing budgets by brand and research level. `ManagementPlanExecutor` validates and prepares commands; `QuarterResolutionEngine` consumes only the approved result and returns a new immutable GameState plus report.


## Quarter resolution and report

The first runtime implementation is feature/quarter/domain/model/QuarterResolutionEngine.kt. It is a pure Kotlin transformation:

GameState + ApprovedManagementPlan + yearToDateSpending -> QuarterResolution(nextState, report, validation).

The resolver supports a player company plus active AI competitors. The player supplies an explicitly approved plan; each AI company creates a deterministic plan through AiCompetitorManagementPolicy. Every plan is passed to ManagementPlanExecutor with an explicit companyId scope so the common QuarterOrders/ManagementPlanValidator rules validate company ownership, currency and cash constraints. All policies are generated from the same pre-surprise GameState. After that, one shared market transition distributes segment demand across all active product offers and settles each company separately. Pending/declined player proposals still cannot be resolved.

The transition order is:
1. Validate the approved plan and current phase.
2. Advance the random stream from GameState.randomState; evolve macro conditions, input costs, segment preferences and buyer pool after planning.
3. Apply submitted model prices and increment model age.
4. Calculate segment demand using buyer budget and each live segment's priceSensitivity; distribute demand among active offers using price, quality, brand and age.
5. Constrain requested production by the abstract company-wide quota and cash remaining after fixed overhead, marketing, research and interest.
6. Sell at most the lesser of demand and available inventory + production; carry unsold vehicles forward.
7. Update inventory book value using weighted-average cost, record cash-paid production separately from COGS, calculate operating costs/profit/cash flow, update brand metrics and produce the report.

All monetary values remain Money in integer minor units. Floating-point market factors are quantized at documented money-rounding boundaries; proportional COGS allocation uses integer/BigInteger arithmetic. The resolver returns a new state with phase REPORT and an advanced randomState; it does not mutate the input state.

Storage is modelled as a cash operating expense. Inventory obsolescence is a non-cash write-down: it reduces closing inventory book value and operating profit, but is deliberately excluded from net cash flow. Report invariants reconcile product-level write-downs with the aggregate report total and reconcile profit and cash-flow formulas independently.

QuarterReport contains opening/closing cash, revenue, operating profit, net cash flow, production cash spend, COGS, base fixed costs, marketing, research, interest, storage/obsolescence, capacity/requested/actual production, sales, ending inventory, product breakdown, segment breakdown and explicit model limitations. A report history port and in-memory adapter prevent duplicate records for one saveId/period.

AdvanceQuarterUseCase requires both approved annual and quarterly decisions, resolves the period once, posts the new GameState and increments year-to-date actual management spend. ContinueToNextQuarterUseCase requires a report, advances the calendar, changes phase to PLANNING, applies director appointments effective at the new quarter boundary, validates GameState and initializes the next planning session.

Current adapters are in-memory and the multi-repository write is not a Room transaction. Each company still uses one abstract production pool and approximate fixed-overhead formula. Draft PR #27 replaces the first price/output-only AI policy with a deterministic StrategicProfile-led planner: segment-relative target pricing, demand/inventory-based output, brand marketing budgets and profile-selected Market Research. Draft PR #28 adds deterministic AI R&D project selection, cash-limited quarterly financing, automatic launch of completed VehicleDevelopmentProjects, competitor R&D report fields and Market screen pipeline analytics. AI capex/factory expansion, contract expansion and lending remain unimplemented. Factories/lines, contract manufacturing, suppliers/components, payroll, dealer network, warranty, taxes, financing covenants, active events and seasonal curves remain future systems. A bankrupt player company cannot advance into another planning quarter.

## Текущее состояние реализации и архитектурные ограничения (2027-01-02)

### Реализованный квартальный контракт

Текущий runtime transition:

`GameState + ApprovedManagementPlan + yearToDateSpending → QuarterResolution(nextState, QuarterReport, validation)`

- Resolver находится в `feature/quarter/domain/model/QuarterResolutionEngine.kt` и остаётся pure Kotlin/immutable.
- Исполнитель принимает только утверждённые решения, повторно использует `ManagementPlanExecutor` и не принимает pending/declined director proposals.
- `QuarterRandom` продолжает детерминированную последовательность из `GameState.randomState`.
- Результат переводит игру в REPORT; отдельный use case требует сохранённый отчёт и переводит календарь в следующий квартал.
- Для одного saveId/периода есть защита от повторной записи отчёта.

### Реальные границы текущего состояния

- `QuarterResolutionEngine` поддерживает игрока и несколько активных AI-компаний. AI policies обязаны использовать общий QuarterOrders contract и validator/executor с companyId scope. Нельзя разрешать AI менять чужие продукты/бренды или обходить валютные/денежные проверки.
- `Company.productionCapacityUnitsPerQuarter` сохранено только как legacy fallback для старых payload. Новые миры используют `FactoryFacility` и `ProductionLine`, а внешняя мощность представлена `ContractManufacturingAgreement`.
- `AnnualManagementPlan` задаёт R&D envelope. `VehicleDevelopmentProject` получает из него поквартальные транши; `QuarterResolutionEngine` проверяет остаток YTD лимита и cash после обязательных расходов, обновляет progress/status и включает фактический R&D spend в P&L, cash flow и `actualManagementSpending`.
- Денежный цикл разделяет оплату полного производства и COGS проданных единиц. Inventory write-down — неденежный расход; он не изменяет net cash flow.
- RoomGameRepository сохраняет game state, planning session и report history в одном save-slot row. Обновление результата квартала выполняется одной Room transaction; active slot и список сохранений наблюдаются через DAO Flow.

### Следующие архитектурные вертикали

1. Выполнить многолетнюю сверку квартального resolver с reference model и покрыть кризис, ценовую войну, кредитную нагрузку, расширение и product lifecycle.
2. Расширить Market Analytics: объяснение факторов сегментного спроса, сравнение forecast vs actual, историческая accuracy и price/revenue series, awareness/loyalty trends.
3. Развивать AI management policy вместе с реальными подсистемами маркетинга, R&D, инвестиций и кредитных решений.
4. Расширить credit domain: частичное погашение, refinancing, arrears/default, credit history, covenant rules и AI lending; базовая выдача и quarterly servicing реализуются в Draft PR #18.
5. Расширить product development до инженерных стадий, прототипов, workforce, shared platforms, технических компетенций и жизненного цикла поколений.
6. Расширить production domain до компонентов, поставщиков, логистики, загрузки линий, обслуживания, payroll и амортизации.
7. Выпускать явные Room migrations и migration tests при изменении Room entity/schema; development projects, R&D report spend, loan contracts, principal repayment и market analytics summary не добавляют новых Room columns и не меняют Room schema v1.

Подробные продуктовые критерии MVP: [ROADMAP_TO_PLAYABLE_GAME.md](ROADMAP_TO_PLAYABLE_GAME.md).


## Конкурентное разрешение квартала — первая реализация

- `QuarterOrdersValidator.validate(state, orders, companyId)` проверяет, что все заказы принадлежат именно указанной компании. Значение по умолчанию остаётся `playerCompanyId` для обратной совместимости.
- `ManagementPlanValidator` и `ManagementPlanExecutor` получили тот же scope компании. AI не использует альтернативный или ослабленный контракт.
- `AiCompetitorManagementPolicy` — pure deterministic policy; она не получает доступ к рынку после surprise и формирует утверждённый AI plan для конкретной компании.
- `QuarterResolutionEngine` строит единый пул предложений, единожды развивает рынок и распределяет спрос между всеми продуктами в сегменте. Затем каждый активный владелец отдельно получает ограничение мощности/денег, производство, продажи, себестоимость, денежный поток, обновление запасов и бренда.
- Отчёт не смешивает P&L игрока с экономикой конкурентов: подробные строки игрока сохраняются отдельно, конкуренты представлены агрегатами и долями рынка.
- Текущий AI остаётся deterministic и company-scoped: четыре стартовые компании используют профильную ценовую позицию, спросо-/stock-driven выпуск, маркетинг, Market Research (Draft PR #27) и R&D/автозапуск новых моделей (Draft PR #28). AI capex/линии, контрактная экспансия, suppliers/components и AI loans ещё не реализованы.

## Room save-slot persistence

Room 2.8.5 + KSP подключены в app layer; domain package не зависит от Room или kotlinx.serialization. GamePersistenceCodec переводит доменные сущности в отдельные сериализуемые snapshot DTO и обратно, после чего GameStateValidator повторно проверяет восстановленный мир.

- Таблица game_saves хранит один слот: идентификатор, отображаемое имя компании, даты создания/обновления, текущий период и JSON payload полного GameState, planning session и QuarterReport history.
- Таблица active_save содержит единственный указатель на выбранный слот. Удаление активного слота переводит указатель на другой существующий слот либо очищает его.
- GameState snapshot включает игроков и AI-компании, бренды, продукты/запасы, макроэкономику/сегменты, директора/назначения, календарь и randomState.
- Planning snapshot сохраняет proposal payload + response, утверждённые решения, source metadata и YTD management spending.
- Report snapshot сохраняет подробный player P&L, результаты моделей/сегментов и конкурентные доли.
- RoomGameRepository — singleton adapter, реализующий четыре repository ports; все ViewModels/UseCases получают один и тот же экземпляр.
- commitResolvedQuarter() проверяет активный save, фазу/период исходного состояния, актуальную planning session и отсутствие существующего отчёта. GameState REPORT, updated session и append-only report history записываются одним RoomDatabase.withTransaction.
- save/load/delete/rename работают с независимыми слотами; StateFlow публикует активный мир, сессию, историю и список доступных сохранений.

Текущая схема — version 1 и является первым durable storage, поэтому миграции со старого приложения нет. Не включать destructive migration: при дальнейшем изменении entity/schema требуется явная Room Migration и migration test. Текущая реализация держит snapshots/историю внутри одного save-slot row; для раннего MVP это упрощает атомарность, но если объём истории станет значительным, её можно вынести в отдельную report table с FK и транзакционным commit.
### Восстановление active save и согласованность сессии

При смене active slot или восстановлении после запуска repository декодирует GameState, planning session и report history в локальные значения до публикации. Сначала обновляются StateFlow зависимых данных (planning session/report history), а GameState публикуется последним как сигнал готовности активного игрового мира. Если decoding любого payload завершается ошибкой, активный GameState не публикуется, а ошибка остаётся в `persistenceError`.

При сохранении существующего слота planning session сохраняется только если совпадают `worldSeed`, календарный период и фаза. Переход на следующий квартал очищает предыдущую сессию до инициализации новой. История отчётов сохраняется при переходе между кварталами того же мира. Отдельный file-backed instrumented test закрывает repository/database и повторно открывает тот же SQLite-файл, проверяя, что save slot переживает закрытие connection.
## Production asset domain and quarter resolution

Production assets находятся в `core/domain/model` и являются частью агрегата `GameState`:

- `FactoryFacility` описывает площадку, компанию-владельца, состояние `UNDER_CONSTRUCTION/OPERATIONAL/CLOSED` и число оставшихся кварталов строительства.
- `ProductionLine` относится к конкретному facility и содержит мощность в авто/квартал, коэффициент переменной себестоимости в basis points, фиксированные расходы и статус ACTIVE/CLOSED.
- `ContractManufacturingAgreement` задаёт компанию, внешнего производителя, мощность, наценку переменной себестоимости, квартальную плату и включительный период действия.
- `GameState.productionCapacityFor(companyId, period)` возвращает детерминированный список активных источников мощности, суммарную owned/contracted capacity и fixed operating costs. Старые миры без facility records используют прежнюю company quota как LEGACY_CAPACITY.
- `NewGameFactory` создаёт по одному действующему заводу и линии игроку и каждой AI-компании; line capacity и fixed cost соответствуют прежним стартовым значениям квоты.
- `BuildFactoryUseCase`, `AddProductionLineUseCase` и `SignManufacturingContractUseCase` разрешают вложения только для собственной активной компании в фазе PLANNING, проверяют cash/currency и сохраняют обновлённый GameState.
- При первом строительстве в старом save legacy quota преобразуется в синтетические operational facility/line до добавления нового проекта; прежняя мощность не пропадает.
- `QuarterResolutionEngine` строит профили мощности для каждой компании и использует источники в порядке их unit cost multiplier (дешевле — раньше). Производство ограничено request, остатком capacity и доступными деньгами после обязательных расходов. Договорная quarterly fee учитывается только в активных периодах; contract variable premium применяется к unit production cost.
- На закрытии квартала construction countdown уменьшается; после последнего периода объект переходит в OPERATIONAL и доступен в следующей planning phase.
- `QuarterReport` и `CompetitorQuarterResult` сохраняют owned/contracted capacity и units produced by owned/contractor sources отдельно. Snapshot DTO имеют defaults, чтобы старые отчёты и состояния без этих полей продолжали декодироваться.
- UI раздела Operations показывает заводы, номинальную/доступную мощность, активные постоянные расходы линий и контракты; пользователь может начать строительство, расширить действующий завод или заключить краткосрочный контракт.

Текущая реализация намеренно упрощена: мощность общая для компании, без assignment конкретных моделей к линиям; нет компонентов, поставщиков, логистики, downtime, workforce, depreciation или maintenance. Пресеты затрат/ёмкости пока фиксированы в UI. Покупка активов уменьшает cash сразу, но пока не интегрирована с годовым director capex envelope.
## Product development domain and quarterly R&D

`VehicleDevelopmentProject` входит в `GameState` и ссылается на player company и brand. Хранит спецификацию будущего `VehicleModel` (modelName, segment, listPrice, unitProductionCost, targetQualityIndex), выбранные Duration/Risk, totalBudget, amountPaid, quartersCompleted, status, resolvedQualityIndex и launchedProductId.

`VehicleDevelopmentProjectFactory` вычисляет бюджет из базового бюджета duration, сегментного коэффициента и risk multiplier. FAST=2Q/7m, STANDARD=4Q/6m, ECONOMICAL=6Q/5m; сегментный коэффициент и валютный minor unit учитываются целочисленной арифметикой BigInteger. Price positioning от 80% до 140% reference segment price; UI предлагает 90/100/110/120%.

Risk presets: CONSERVATIVE — budget ×1.25, 5% chance quality shortfall −0.025; BALANCED — ×1.0, 15% / −0.055; AGGRESSIVE — ×0.85, 35% / −0.110. Риск roll потребляется из `QuarterRandom` только на заключительном квартале проекта; результат сохраняется в `resolvedQualityIndex`.

`StartVehicleDevelopmentProjectUseCase` требует фазу PLANNING, активную player company, принадлежащий ей brand, уникальное имя/ID, согласованную валюту, актуальную ManagementPlanningSession и approved annual R&D budget. Активные проекты резервируют следующий транш в расчёте бюджета запуска новых проектов.

`QuarterResolutionEngine.settleCompany` сортирует проекты игрока по ID. Каждый IN_PROGRESS/PAUSED проект получает один транш, только если `cashAvailableForProduction` после маркетинга, market research, процентов и fixed costs, а также остаток годового R&D envelope достаточны. В противном случае проект становится PAUSED без списания; следующий квартал повторно проверяет условия. Оплаченный транш увеличивает `amountPaid` и `quartersCompleted`; последний завершает проект и разрешает риск.

R&D фактические расходы — отдельное поле `QuarterReport.researchAndDevelopmentSpend`; оно входит в `actualManagementSpending`, YTD, operating profit и net cash flow. `QuarterReportSnapshot` имеет nullable default `null`, который при decode старых reports fallback-ит на `actualManagementSpending.researchAndDevelopment`.

`LaunchVehicleDevelopmentProjectUseCase` разрешает запуск только в PLANNING для COMPLETED project компании игрока. Он создаёт ACTIVE `VehicleModel`, добавляет ProductId в Company и переводит проект в LAUNCHED. Pending quarterly director proposal пересоздаётся с новой моделью, оставаясь PENDING. Если квартальные заказы уже approved, use case блокирует launch до следующего периода, не меняя утверждённый приказ.

`GameStateSnapshot` serializes development projects with `vehicleDevelopmentProjects = emptyList()` default for old JSON payloads; Room entity/schema v1 не меняется. UI Products показывает модельный портфель, список проектов/прогресс/транши/качество/статус, оценку бюджета и запуск completed model.

Ограничения: нет инженерных этапов, prototypes, engineering staff, shared platforms, IP reuse, product-line assignment или детального lifecycle generation/refresh. AI product-development projects reuse the shared VehicleDevelopmentProject lifecycle in Draft PR #28, but do not yet model engineering staff, platform technology reuse or a different lifecycle/refresh policy. Segment cost multipliers/duration/risk presets — стартовый балансировочный набор.

## Dynamic lending domain and quarterly servicing (Draft PR #18)

Основные контракты находятся в `core/domain/model/BusinessLoans.kt`:

- `LoanBank` — три банковских профиля с spread, exposure ratio, term, minimum credit score и early-repayment fee.
- `CreditAssessment` — score 300–850, rating, debt-to-asset ratio и collateral proxy.
- `LoanOfferGenerator` — pure calculation поверх текущего GameState. В оценку входят cash, inventory book value, фактическая capacity из `productionCapacityFor`, aggregate debt и macro volatility. Offer rate складывается из текущей macro annual rate, cycle premium, bank spread и score risk premium. Доступный principal ограничен bank exposure и уже существующим aggregate debt.
- `LoanContract` — фиксирует bank, original/outstanding principal, annual rate, term, paid installments, origination period и early payoff fee. `paymentDue` использует equal-principal amortization, округляя платежи в minor units; проценты начисляются на opening outstanding principal. Первый due period — следующий квартал после origination.

Application layer:
- `AcceptLoanOfferUseCase` повторно генерирует текущие offers и проверяет PLANNING, активность player company, валюту, минимальный principal и максимальный лимит перед сохранением договора, cash и debt.
- `RepayLoanEarlyUseCase` полностью закрывает только договор игрока в PLANNING; списывает outstanding principal и bank fee, уменьшает aggregate debt и помечает договор PAID_OFF.
- Partial repayment и refinancing пока не поддерживаются.

Quarter resolution:
- Для каждого активного договора resolver получает due payment; контрактный процент заменяет macro-rate calculation на соответствующую часть долга, чтобы не было двойного начисления.
- Legacy debt без LoanContract продолжает обслуживаться по старому macro interest formula, что сохраняет поведение старых saves.
- Principal repayment списывается из cash flow и уменьшает `Company.debt`, но не входит в operating expense/profit. Interest расход уменьшает operating profit и net cash flow.
- `QuarterReport.loanPrincipalRepaid` — отдельное поле. Старые reports декодируют его как zero; экран квартального отчёта показывает основную сумму отдельно от процентов.
- GameStateSnapshot serializes loan contracts with `loanContracts = emptyList()` default; QuarterReportSnapshot добавляет nullable principal repayment. Room schema v1 остаётся без изменений.

Presentation:
- `LoansViewModel` агрегирует реальный cash/debt, credit score/rating, текущие предложения и активные договоры.
- FinanceScreen позволяет выбрать 25/50/75/100% от предложенного лимита, оформить кредит и увидеть ближайший платёж/сумму досрочного закрытия; полное досрочное погашение требует подтверждения.

Ограничения первого среза: credit score и залоговая база — упрощённые пресеты, нет credit history, arrears/default, refinancing, covenants, collateral enforcement и AI borrowing. Требуются многолетние прогоны, особенно при падении выручки и одновременных кредитных платежах.


## Market analytics aggregation and presentation (Draft PR #19)

Новая feature vertical находится в `feature/market-analytics`. Экран читает два реактивных источника: `GameRepository.currentGame` и `QuarterReportRepository.reports`; RoomGameRepository уже реализует оба интерфейса и публикует отчёты активного save slot.

`MarketAnalyticsFactory.create(state, reportHistory)` — pure Kotlin aggregation:
- Фильтрует report history по `state.saveId`, сортирует по year/quarter и ограничивает последними восемью записями.
- Current conditions берёт из `GameState.market`: macro cycle, purchasing power, input cost, annual interest rate, volatility; по каждому сегменту — потенциальные покупатели, средний бюджет, preference и price sensitivity.
- Realized metrics берёт только из последнего завершённого `QuarterReport`: market demand, total industry sales, player sales, affordability, player share per segment.
- Сводит player company и `CompetitorQuarterResult` в единый market comparison без смешивания detailed P&L игрока с AI summaries: units produced/sold, revenue, total and segment shares, status.
- Каталог предложений строится из GameState products/brands/companies и включает segment, current list price, quality, inventory, brand awareness и reputation.
- Исторические точки содержат доли компаний, player/industry units sold и период. Модель не изменяет GameState и не потребляет random state. Текущий Market Research forecast — derived planning estimate, использующий текущие условия и явные плановые orders; он не является синтетическим историческим результатом.

`MarketViewModel` combines current GameState and persisted report flow; Compose screen показывает macro snapshot, пять segment cards, competitor ranking, model offers with segment filter, eight-quarter share chart and per-quarter details. При отсутствии QuarterReport отображается явное empty state; продажи и market share остаются нулевыми фактическими значениями, не подменяются прогнозом.

Новые Room entities/columns и migrations не требуются: analytics — производное представление из существующего GameState и QuarterReport JSON history. `MarketAnalyticsFactoryTest` проверяет fresh-world defaults, aggregation после quarter resolution, segment/total share totals, saveId filtering и chronological eight-quarter window.

Ограничения baseline Market Analytics сохраняются для historical prices/revenue, awareness/loyalty trajectories и insight explanations. Draft PR #26 добавляет отдельный planning-phase demand forecast; его uncertainty bands пока эвристические, будущие рыночные события не прогнозируются, а статистическая точность на исторических результатах не рассчитывается.


## Market Research forecast domain (Draft PR #26)

`MarketResearchForecastFactory` is a derived planning query, not a state transition. It consumes `GameState` and the optional `ManagementPlanningSession`; selects approved player orders, a still-pending director proposal or a portfolio baseline; asks the existing deterministic AI policy for current competitor orders; then composes the existing affordability, offer-attractiveness and integer-allocation helpers. It outputs an immutable `MarketForecastSnapshot` with segment-level central estimates and uncertainty ranges.

`MarketAnalyticsSnapshot` now includes the optional forecast. `MarketViewModel` combines the game, report history and `ManagementPlanningRepository.currentSession`; Compose renders the read-only section on the Market screen. DI reuses the already registered planning repository. There are no new persistence entities or Room schema migrations.

Research precision affects only the displayed interval. The factory does not mutate `GameState`, advance the market, consume `QuarterRandom`, or call quarter settlement. Known simplifications: current macro/competitor assumptions are held fixed; production is capacity-limited but not cash-limited; uncertainty widths are design heuristics and require future empirical validation. Unit tests cover expected-value invariance across research levels, plan-driven production/sales/inventory and planning-phase availability.


## Profile-driven AI competitor policy (Draft PR #27)

`AiCompetitorManagementPolicy` builds an immutable `ApprovedManagementPlan` from the common pre-surprise `GameState`. Its private strategy table is keyed by the already-persisted `Company.strategicProfile`; no new saved fields are introduced.

The planner first computes profile-anchored prices with a ±1.5% quarter step, then builds a priced snapshot and reuses the quarter engine's affordability, offer-attractiveness, and weighted-allocation helpers to estimate each active model's demand. Desired supply equals expected demand plus a profile stock buffer and a research-accuracy uncertainty buffer, less current inventory. Company capacity caps the total request and weighted allocation distributes constrained production across products.

A profile chooses a preferred research tier, inventory buffer and marketing cash share. Research is reduced when it exceeds 1.2% of current cash; total marketing + research commitments are capped at 2% of current cash. Marketing is apportioned by expected demand across the company's brands. Annual spending ceilings are set to the exact quarterly commitments, and the normal company-scoped ManagementPlanExecutor validates the result.

The policy does not access `QuarterRandom`, future market surprises or the market after the shared shock. Existing quarter settlement applies the resulting marketing and research costs and updates brand state. No persistence schema change or separate AI-only settlement path is required.


## AI vehicle development policy and settlement (Draft PR #28)

`AiVehicleDevelopmentPolicy` reads only the common pre-surprise `GameState`. It allows one unlaunched project per AI company, caps the active model portfolio at three, and selects an uncovered market segment using current buyer potential/preferences, active offer count and a `StrategicProfile`-specific fit score. The existing `VehicleDevelopmentProjectFactory` provides the same duration/risk/segment budget model as player R&D. The strategy also selects a segment-relative price position and target quality.

The policy proposes a project only when its first installment is no greater than 2% of current company cash. The AI management policy places an annual R&D envelope of four times that quarter's cash-based limit into its `ApprovedManagementPlan`; the resolver independently passes the current-quarter amount (2% opening cash) to the same `settleCompany` R&D loop. This is a simple cash-based commitment ceiling, not a fully tracked AI annual/YTD discretionary ledger. Mandatory costs and current cash are checked again during settlement; insufficient cash pauses the project without losing progress.

When an AI project completes, the shared settlement converts it directly to `LAUNCHED`, creates a normal `VehicleModel`, and appends its ID to the owning `Company.productIds`. The current quarter's market allocation already happened, so the new offer is visible for demand allocation from the next quarter. Player projects still transition to `COMPLETED` and retain the existing explicit player launch use case.

`CompetitorQuarterResult` now records R&D spend. Its snapshot field is optional and decodes old quarter-report JSON as zero, so Room schema version remains unchanged. Market analytics expose live AI development projects separately from active offers and show R&D spend per competitor without disclosing full AI P&L. No matched-fixture behavior changes: when `matchedInputs` is used, AI development proposals are intentionally suppressed to preserve Q1/Q4 reference fixtures.


## AI factory investment policy and quarter settlement (Draft PR #29)

`AiFactoryInvestmentPolicy` is a deterministic PLANNING-only policy scoped to non-player active companies. It consumes `AiCompetitorManagementPolicy.projectedProductionNeed`, which shares profile pricing, affordability, weighted demand allocation, research-dependent stock buffer and opening inventory with the normal AI order path. It observes the pre-surprise `GameState` and does not draw from `QuarterRandom`.

The policy emits at most one typed `AiFactoryInvestmentDecision` per company and quarter:

- `ExpandLine`: an existing operational facility receives a new `ProductionLine` (1,200 units/quarter, 9,500 bps unit cost, $12m capex and $250k recurring quarterly fixed cost).
- `SignContract`: an existing `ContractManufacturingAgreement` is created for the current and next quarter (3,000 units/quarter, 12,500 bps unit cost, $1.5m signing fee and $200k quarterly fee).
- `BuildFactory`: a real `FactoryFacility` plus `ProductionLine` enters `UNDER_CONSTRUCTION` for two quarter resolutions ($35m capex, then 2,500 units/quarter and $600k recurring fixed cost after activation).

The quarter engine computes decisions before AI plans. Immediate line and contract capacity is supplied to the AI order builder; a building factory contributes no current capacity. The engine merges committed assets into a temporary `capacityState`, so the shared production settlement, source ordering, fixed costs and capacity accounting apply without a parallel AI production path. Asset records are persisted into the next immutable GameState; facilities progress through the existing `afterQuarterResolution` lifecycle.

Upfront capex is subtracted before production cash is allocated and appears in cash flow and `ManagementSpending.capitalInvestment`; it is excluded from operating profit. Competitor results add `capitalInvestmentSpend`, encoded as an optional QuarterReport snapshot field that decodes as zero for older saved reports. No GameState or Room schema migration is required.

Liquidity guardrails retain at least the greater of 15% cash or four quarters of baseline/factory fixed costs plus a $5m buffer, then separately reserve incremental recurring costs. A line adds four quarters of line fixed costs to the reserve, a new plant adds four quarters of factory fixed costs, and a short contract reserves two quarterly fees. The first implementation caps each AI to three non-closed factory assets and one active construction project; contracts do not stack while an active contract exists.

Regression-only price sweeps and matched-reference fixtures explicitly suppress AI product development, factory commitments and AI financial decisions. Normal gameplay `QuarterResolutionEngine.resolve()` enables all three autonomous systems.


## AI financial management policy and loan settlement (Draft PR #30)

AiFinancialManagementPolicy is a deterministic PLANNING-only policy scoped to active non-player companies. It consumes the same pre-surprise state as AI product/capacity management, and it does not draw from QuarterRandom. It reuses LoanOfferGenerator, LoanOffer and LoanContract; there is no parallel AI loan entity.

Decision order:

1. Ask AiFactoryInvestmentPolicy whether current cash already supports a productive investment. Borrowing is never selected merely because an offer exists.
2. If cash is insufficient, enumerate existing bank offers and use a monotonic search over the allowed amount to find the smallest draw that makes the identical cash-reserve investment decision succeed. Only ExpandLine and BuildFactory are eligible; SignContract is intentionally excluded.
3. For each eligible loan, compute its first scheduled payment and estimate incremental contribution using AiCompetitorManagementPolicy.projectedContributionForAdditionalCapacity. The amount must cover 1.25× the next payment plus the new source's recurring fixed cost. The policy also reserves the construction-bridge payment for a new plant and sorts eligible offers by estimated full-term interest cost.
4. When no investment is selected or credit-backed investment qualifies, evaluate one early repayment. It is allowed only if estimated future interest saved exceeds the contract fee and cash after payoff still covers the normal investment liquidity reserve plus all other payments due.

The quarter resolver builds AiFinancialManagementPlan before market shocks. For a new loan it creates an ordinary LoanContract, adds principal to cash and aggregate debt in the planning snapshot, and passes the proceeds explicitly into settlement. The new contract has no payment in its origination quarter because the existing paymentDue schedule starts next quarter. For an early repayment it provisionally updates planning cash/debt and marks the contract paid off in the planning snapshot; settlement receives the original active contract plus an explicit early-repayment instruction, skips that contract's scheduled payment and closes it with closeByEarlyRepayment().

Settlement reconciles:

- loanProceeds as a positive cash-flow item;
- scheduled plus early loanPrincipalRepaid as a cash/debt reduction, not operating expense;
- contractual interest and early closure fee inside interestExpense;
- closingDebt = opening debt + new proceeds - principal repaid for the company.

The competitor report adds optional loanProceeds, loanPrincipalRepaid, interestExpense and closingDebt. QuarterReport snapshot fields decode old report JSON to zero, so neither GameState nor the Room schema changes. Market analytics derive current debt, credit score/rating and active-loan count from the live state, while quarterly origination/repayment/interest values come from the latest persisted report.

Normal gameplay enables financial management; matched-reference and price-only regression paths disable it alongside AI product and factory decisions to preserve controlled/fixed-roster experiments.


## Player-first parallel feature integration contract (2027-01-02)

The next implementation stage is split into independent feature-owned workstreams. This is a repository workflow decision, not a change to runtime architecture: every feature still follows feature-first Clean Architecture and depends on shared domain contracts through application ports/use cases.

Integration branch topology: feature/player-first-integration is the shared parent. Workstream branches are siblings created from its current head and open Draft PRs back into it. The umbrella branch remains based on feature/ai-competitor-financing / PR #30 until the user authorizes a broader merge. main/dev are not valid workstream bases while they remain at the scaffold commit.

Feature-owned packages: W1 operations/production; W2 newgame/growth; W3 products/engineering; W4 motorsport; W5 finance/corporate; W6 management/reports.

The coordinating integration stream exclusively owns cross-feature contracts: core GameState and shared Company/Brand/VehicleModel aggregates; quarter resolver/report/orders/management contracts; Room repository/schema/DAO/snapshots; global navigation and DI; global MarketAnalytics and common regression fixtures. Child branches must not edit those files. They implement isolated domain policies, factories, use cases, presentation components and unit tests in their owned packages, then document required shared wiring in a unique docs/workstreams/<slug>.md integration note.

Do not create a second GameState, settlement engine, report ledger, money account or persistence store to avoid a shared-kernel edit. Feature domains remain platform-independent; Room and Compose stay at data/presentation boundaries. Any schema change needs an explicit non-destructive Room migration and migration test.

Shared documentation is consolidated by the coordinator after a workstream is integrated. Full process and copy-ready prompts: docs/PARALLEL_DEVELOPMENT_PLAN.md.
