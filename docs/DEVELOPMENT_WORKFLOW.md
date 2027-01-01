# Development Workflow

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

На 2027-01-02 текущая feature-цепочка заканчивается на `feature/room-persistence` (Draft PR #15), stacked поверх `feature/ai-competitor-market` (Draft PR #14), затем PR #13 и `feature/quarter-resolution-engine`. PR #1–#15 остаются открытыми Draft и не слиты. PR #15 направлен в parent branch PR #14.

`main` и `dev` пока содержат исходный scaffold commit; не считать реализацию интегрированной в `dev` только потому, что существует stacked-цепочка. Следующую зависимую работу вести от актуальной родительской feature-ветки. Не выполнять merge автоматически.

RoomGameRepository является production adapter; InMemoryGameRepository оставлен для unit tests. Room сохраняет полный GameState (включая AI-компании/randomState), planning session/review, YTD spending и report history. Quarter commit должен атомарно сохранять новое состояние, updated session и QuarterReport одной Room transaction. Schema v1 — первая durable schema; destructive migrations запрещены, будущие версии требуют явных migration и migration tests.

## 10.2. Передача контекста в новый чат

Перед началом следующей задачи:

1. Прочитать `README.md`, `docs/PROJECT_STATE.md`, `docs/ROADMAP_TO_PLAYABLE_GAME.md` и этот workflow.
2. Повторно проверить GitHub branches, PR #1–#14, head/base SHA и завершённые CI runs.
3. Проверить исходный код родительской ветки; не полагаться только на текст предыдущего чата.
4. Следующий рекомендуемый feature slice — product development: реальные проекты новых моделей, варианты длительности/стоимости/риска, прогресс по кварталам и вывод в портфель.
5. Затем реализовать dynamic loans и расширенные экраны рынка/финансов; после этого расширять поставщиков, компоненты и экономику эксплуатации заводов.
6. Сохранять единый command contract и validator/executor для player/director/AI; pending предложения не должны исполняться.
7. После задачи обновить состояние, дорожную карту и затронутые технические/UI документы; PR оставить Draft, merge не выполнять без прямого запроса пользователя.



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
- Current limitations (one player-controlled company plus AI competitors, abstract capacity per company, approximate overhead, Room schema v1 without future migration set, basic price/output-only AI) must remain visible in docs and report warnings.
## Room persistence test requirements

- GameState snapshot round-trip preserves all AI companies, brands, products/inventory, market segments, directors/appointments, saveId and exact randomState.
- Planning-session round-trip preserves pending/accepted/edited/declined proposal responses, approved decisions, source/audit metadata and YTD spending.
- QuarterReport round-trip preserves player product/segment details, competitor aggregates and market-share reconciliation.
- Slot tests cover create/list/load/delete/active-slot fallback and no cross-slot leakage.
- Instrumented Room tests cover durable reopen, atomic quarter commit and duplicate-commit rejection; emulator execution is required before claiming process-death recovery.
## Production assets test requirements

- Every company in a new world has an operational factory and at least one active line; initial capacity/costs remain equivalent to the previous quota-based baseline.
- Closed facilities and inactive lines contribute no capacity or fixed operating cost; a facility under construction contributes zero until its final construction quarter closes.
- An active contract contributes capacity and recurring quarterly fee only inside its effective period; its variable production cost uses the configured multiplier.
- Resolver processes cheaper capacity sources first, caps output by requested units, available source capacity and remaining cash, and reports own/contracted capacity/output separately.
- Building a factory or adding a line deducts the correct investment and rejects insufficient cash or assets owned by another company.
- When the first factory is built in a legacy save, convert the old company quota into an operational legacy facility/line so no existing capacity disappears.
- GameState and QuarterReport snapshot round trips preserve production assets and source breakdown; legacy JSON without production fields must still decode using the quota fallback.