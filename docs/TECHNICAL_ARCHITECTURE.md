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

Указанный выпуск — целевой управленческий план, не гарантированный объём фактического производства. После добавления заводов, контрактного выпуска и цепочки поставок движок будет рассчитывать фактический объём с учётом мощности, доступности компонентов и ликвидности.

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

Room и DataStore остаются следующим инфраструктурным шагом вместе с реальным local save и настройками.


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

The first pass intentionally leaves `QuarterOrders.productOrders` empty. Price and production proposals must be connected to the future demand and factory-capacity calculations rather than guessing quantities without those systems. The generator is not yet wired to a ViewModel/repository, no review UI or proposal persistence exists, and the game still has no QuarterResolution.


## Management planning review flow

The player-facing planning workflow is feature-owned by `feature/quarter`:

- `ManagementPlanningSession` aggregates the current `GameCalendar`, game save ID, annual review, quarterly review and year-to-date actual spending. The game save ID prevents a newly-created world with the same calendar date from inheriting the previous world's planning state.
- `ManagementDecisionReview<T>` keeps the proposal payload and approved player decision separate. A director-sourced decision must equal `proposal.decisionsForExecutionOrNull()`; a manual replacement may retain only a declined proposal for audit.
- `ManagementPlanningRepository` is the persistence port. `InMemoryManagementPlanningRepository` is the current adapter and is deliberately temporary; it is not a durable save system.
- `InitializeManagementPlanningSessionUseCase` creates the annual proposal in Q1, carries the approved annual plan across quarters of the same save/year, resets quarterly decisions at a new period and generates the next quarterly proposal only after the annual plan is approved.
- `ReviewManagementProposalUseCase` owns accept/edit/decline/manual-save operations. Before storing quarterly decisions it uses `QuarterOrdersValidator` and `ManagementPlanExecutor`; invalid orders are not saved as approved decisions.
- `ManagementPlanningViewModel` observes both game and planning repositories. The Compose screen is connected to the navigation section `management` and to a shortcut from Headquarters.

The UI currently edits annual budget envelopes/strategic focus and quarterly marketing budgets by brand/research level. `productOrders` remain unchanged/empty until the demand forecast and factory-capacity model can provide grounded price and production recommendations. The executor still prepares commands only: quarter resolution, money posting, reports and calendar advancement are separate future work.
