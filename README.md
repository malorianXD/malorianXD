# Brass Diver

Brass Diver **1.1.1** — мод для **Minecraft Java 1.19.2 / Forge 43.5.2**, добавляющий глубоководного преследователя в латунном костюме, distance-driven анимацию, притягивающую цепь, режиссерский спавн, хоррор-звук, редкую Corrupted-версию **Broken Spear** и крафтовую игроком **Гарпунную винтовку**. В 1.1.1 entity hook летит без random spread, ограничен дальностью `30` блоков и быстро удаляется при промахе; **DOOR_BASH** разрушает только реальное collision/route obstruction на пути к активной живой цели, а director-only **stalking** полностью блокирует атаки до прежних exit rules. **TUNNEL_GRAB** сохраняет extraction через низкие проходы и cooldown `45` тиков; отдельный player Harpoon Gun и остальные механики не изменены. Harpoon Gun использует vanilla `CROSSBOW_HOLD` и узкий client Mixin для сохранения прежней посадки; визуальная и listening-приёмка по-прежнему отдельные runtime-проверки, а не следствие компиляции или smoke-теста.

## Сборка

Требуется **JDK 17**. Gradle wrapper включён в репозиторий; отдельная установка Gradle не нужна.

```bash
./gradlew build --no-daemon
```

Готовый mod JAR появится в `build/libs/`. Для запуска из разработки:

```bash
./gradlew runClient --no-daemon
./gradlew runServer --no-daemon
./gradlew runGameTestServer --no-daemon
```

Для dedicated server перед первым запуском примите EULA в `run/eula.txt`.

## Готовый JAR из CI

Откройте [workflow Build](https://github.com/malorianXD/malorianXD/actions/workflows/build.yml), выберите последний успешный run для ветки `arena/d3408c8f-malorianxd` и скачайте artifact **`brassdiver-jar`** в разделе **Artifacts**. В workflow также выполняется `jar tf` для проверки классов, метаданных, текстур и звукового манифеста. Артефакты Actions хранятся ограниченное время; для постоянной копии соберите JAR локально командой выше.

Поместите JAR в каталог `mods` установки Minecraft с Forge **1.19.2**, версия Forge — **43.5.2 или совместимая из диапазона `[43.5.2,44)`**.

## Игровое содержание

- Обычный ванильный спавн отключён: удалены `biome_modifier` для **Deep Dark** и регистрация `SpawnPlacements`. Автоматическое появление водолазов выполняет только server-side **Director Spawner**; у **Деда на пружинах** отдельный persistent Overworld director. Spawn egg и команды остаются ручными способами проверки.
- **Director Spawner** работает на `TickEvent.LevelTickEvent` в фазе `END` только для `Level.OVERWORLD`. По умолчанию интервал каждой попытки случайный — **12000–24000 тиков (10–20 минут)**, включая неудачную попытку. Шанс: ясный день `5%`, ночь `45%`, дождь `60%` (`75%` ночью), гроза `85%`; на Peaceful спавн отключён.
- После каждого успешного director spawn и каждого убийства игрока любым из двух вариантов включается **server-wide cooldown `18000` тиков (15 минут)**, общий для всех измерений; он настраивается как `serverSpawnCooldownTicks=18000` и не может быть меньше минимума. Повторные callbacks (`LivingDeathEvent` и kill credit) для одной и той же смерти не перезапускают ни retreat, ни cooldown; genuine later kill другим diver обновляет общий cooldown. Перед спавном проверяются живой водолаз в радиусе **120** блоков и все загруженные сущности на уровнях сервера, чтобы директор не создал второго преследователя. Директорский водолаз **не** получает бессрочный `PersistenceRequired`: без цели он silently `discard()` после более чем `3600` тиков, если ближайший игрок отсутствует или находится дальше `64` блоков. На границе ровно `3600` тиков или ровно `64` блока он ещё сохраняется; наличие цели сбрасывает счётчик.
- **Stalking:** директорский водолаз получает `stalkTicks=300`. На дистанции больше `14` блоков он стоит без движения и ambient-звука, следит за игроком и подсвечивает visor. В течение всей фазы наблюдения `canAttack`/`doHurtTarget`, custom attack goals, harpoon, chain, slam, door bash и tunnel hold/throw заблокированы: водолаз не наносит урон и не разрушает блоки. Stalk немедленно заканчивается при дистанции `14` или меньше, прямом crosshair-взгляде игрока в пределах `35` блоков, атаке игрока или истечении `300` тиков; после этого начинается ordinary hunting. Crosshair строится по server body yaw/pitch (`getYRot`/`getXRot`), а не по отдельному head yaw. Ручной summon и spawn egg не включают stalk.
- **No corpse camping:** при смерти игрока от ordinary/Corrupted diver через kill credit или `LivingDeathEvent` цель очищается, проигрывается приглушённый `post_kill_exhale`, и diver на `900` тиков (`45` секунд) переходит в retreat от места смерти. В это время он игнорирует игроков, шум, pressure/attack goals и не может быть re-aggro; loot recovery не блокируется. На tick `900` он silently `discard()` без death sound/drops. Corrupted light/slam cleanup при death и removal сохранён.
- Общие настройки записаны в `config/brassdiver-common.toml`: интервалы и погодные шансы спавна, `serverSpawnCooldownTicks`, `attackDamage=17.0`, шанс Broken Spear, отдельные `maxHealth`/`harpoonDamage` и `corruptedMaxHealth`/`corruptedHarpoonDamage`, `corruptedBreaksPlanks=false` и `enableWallGas=false`. Последняя опция разрешает Corrupted dash ломать planks только при явном `true`; glass, leaves, fences, doors, gates и trapdoors разбиваются при разрешённом `mobGriefing` независимо от неё. Значения по умолчанию: `12000–24000`, cooldown `18000`, attack damage `17.0`, weather `0.05/0.45/0.60/0.75/0.85`, variant `0.15`, здоровье `300` и урон harpoon `7.0`; изменения атрибутов применяются к newly created entities. При незагруженном SPEC используется тот же default-value fallback.
- Точка выбирается у случайного игрока на поверхности в кольце **25–45 блоков**. Скалярное произведение взгляда и направления на точку должно быть `< 0.2`; требуются прочная опора, четыре полностью свободных блока по высоте и отсутствие коллизий для полного хитбокса. Successful director spawn начинается с silent stalk; старый positional hunt sting во время наблюдения не проигрывается.
- В creative-инвентаре **Michael's Spear / Копьё Михаила** (`brass_diver_spawn_egg`) и **Broken Spear** находятся во вкладке **Brass Diver**, а не Miscellaneous. Команды для ручной проверки:

  ```text
  /summon brassdiver:brass_diver ~ ~ ~
  /give @p brassdiver:brass_diver_spawn_egg
  ```

- **CRUSH** — ближний захват с уроном, замедлением и подтягиванием цели. Базовый `ATTACK_DAMAGE` обоих вариантов в 1.0 снижен с `32.0` до **`17.0`** и вынесен в common config; harpoon values не изменены.
- **CHAIN** — объемная цепь с чередующимися на 90° металлическими звеньями и ориентированным 3D-крюком. Попадание наносит полные `7` базового физического урона через обычный `hurt`/броню, **без ограничения `health-1`**, поэтому ослабленную цель можно убить. Цепь рисуется в `BrassDiverRenderer.render` до поворота `yBodyRot` и scale модели: начало — интерполированная катушка правой руки, конец — интерполированная грудь цели на высоте `target.getBbHeight() * 0.65`. Локальная ось `+Z` поворачивается yaw/pitch строго вдоль `endWorld - startWorld`, звенья чередуются вокруг `ZP` на 90°, а наконечник прикреплённого крюка совпадает с chest point. До 60 тиков цепь сильно притягивает цель, с первым Y-импульсом `0.10`. Она рвется на дистанции `36` блоков, после более чем `10` тиков сплошного перекрытия видимости, при ближнем ударе игрока по водолазу или по тайм-ауту. На дистанции `2.8` цепь отцепляется и немедленно запускает **CRUSH**.
- **PRESSURE_BURST** — радиальный выброс давления с уроном, отталкиванием и эффектами.
- **DOOR_BASH** — отдельный heavy right-arm/spool удар по doors, fence gates, trapdoors, glass и glass panes только когда их collision shape пересекает immediate swept path водолаза к **активной живой цели**. Open/passable doors и distant/below-path decoration не разрушаются; блоки за целью или позади водолаза также не подходят. Условие `getTarget() != null && getTarget().isAlive()` проверяется при выборе goal, перед impact и внутри непосредственного `performDoorBash()`; потеря или смерть цели отменяет разрушение. Сохранённый шум по-прежнему можно investigate пешком, но без цели он никогда не разрушает блоки. Разрушение использует `level.destroyBlock(pos, true)`, material break sound и Forge `mobGriefing` check.
- **Pressure reset / wall gas** — ordinary `PRESSURE_BURST` сохраняет свой урон и эффекты. Отдельный wall-pressure reset при `enableWallGas=false` (default) полностью отключён, поэтому intact closed house является shelter. При явном `enableWallGas=true` после более чем `100` blocked ticks в радиусе `5.5` остаются только `CAMPFIRE_COSY_SMOKE`/`ASH` и **Darkness `60` тиков (3 секунды)**; suffocation damage через solid walls и Confusion удалены. Doors, windows и tunnel grabs остаются опасными.
- **TUNNEL_GRAB** — первый priority в `chooseAttack` для игрока на `1.5–4.5` блока, если обычный путь height-blocked блоком на `y+2` или `y+3` над целью либо в узком проходе между водолазом и целью и полный хитбокс водолаза (`1.35 × 3.85`) не помещается. Visibility — один chest-to-chest ray из `this.position().add(0.0D, 1.5D, 0.0D)` в грудь игрока; закрытый ray отклоняет grab. Отдельный broken/open-door flag больше не требуется. После завершения атаки cooldown составляет **`45` тиков**. Сама атака длится `35` тиков: crouch через `body.xRot`, left-arm reach и synced `grabbedTargetId`; затем `20` тиков плавного hold перед visor примерно на `2.2` блока с motion packets и запретом побега, после чего throw назад к входу из укрытия с `8.0F` урона и knockback. Hit tick `10`, hold `20`, throw tick `30`, duration `35` и damage `8.0F` сохранены.
- Entity harpoon uses selection/firing range `30` блоков, chain break distance `36`, initial/post-shot cooldowns `15`/`42` тика и hook speed `2.15F`; visible targets в band `6–30` блоков получают harpoon priority over простым chasing. Диверский hook использует zero spread и прямую trajectory; collision segment обрезается на `30` блоках от позиции водолаза в момент выстрела, а miss удаляется не позднее `20` тиков с очисткой tracked endpoint. Real entity hits, attachment/pulling и отдельный `PlayerHarpoonEntity` сохранены.
- Модель разделена на бедра/колени/стопы и плечи/локти; катушка крепится к `right_elbow/harpoon`. `left_foot` и `right_foot` находятся внутри коленей с offset `y=6` и содержат ботинки локальных `y=0–6` (общие `y=18–24`). Опорная стопа компенсирует сумму углов ноги и колена, а наклон добавляется только выносимой стопе.
- Базовая осанка: корпус `xRot=0.14`, шлем `-0.12`, ноги `-0.09`, колени `0.15`. Высота `root.y` вычисляется по кинематике сегментов `12+6+6`, поэтому видимая подошва опорной ноги остается на `y=24` без произвольного вертикального bob. Наложенные детали имеют `CubeDeformation(0.15F)` или несовпадающие размеры.
- Отдельный `EyesLayer` использует `RenderType.eyes` и `brass_diver_eyes.png`: прозрачны все области атласа, кроме `GLASS`/`GLOW`. Приглушённый холодный бирюзовый цвет и alpha до `140/255` дают сдержанное свечение переднего и боковых иллюминаторов в темноте.
- Фаза шагов и тяжелые footstep-звуки используют фактически пройденное расстояние (`1.65` блока на шаг); движение осталось на скорости `0.275`.
- Все звуки заменены на новый низкий подводный хоррор-набор без прежних латунных ударов и шуршащих хвостов.
- При убийстве игроком обычного водолаза выпадают **2–5 copper ingot** и **1–3 prismarine crystals**.

### Дед на пружинах (Spring-loaded Old Man)

- Отдельный entity `brassdiver:spring_loaded_old_man` и egg `spring_loaded_old_man_spawn_egg` находятся во вкладке **Brass Diver**. Это не variant Michael's Spear и не использует его director, harpoon или stalk timer. Ручной summon/egg проходит тот же `EntityJoinLevelEvent` claim: если `activeEntityUUID` уже занят, duplicate join отменяется.
- Модель hand-built на vanilla `EntityModel`/`ModelPart`, без GeckoLib/AzureLib и переработана по присланному reference: открытый тонкий iron frame с copper/brass/green patina, layered elongated mask с recessed вертикальным orange emissive visor, dense exposed coils на spine/neck/руках/ногах, open spoked gears, большой figure-eight wind-up key на upper back, длинные segmented arms/legs, broad three-toed feet и три отдельно суставных изогнутых пальца на каждой руке. Кисти повёрнуты ладонями к бёдрам, пальцы идут front-to-back и сгибаются внутрь. Плоский key с двумя открытыми отверстиями сидит на коротком валу, соосном задней шестерне. Торс укорочен на 6 модельных единиц, обе части ног суммарно удлинены на те же 6; плечи/голова и линия стоп сохранены. Постоянный forward hunch сохраняется даже в idle. Процедурные анимации `idle_observe`, `walk_tall`, `sprint_tall`, `crawl_folded`, `windup_charge`, `dash_strike`, `leap_strike`, `stunned` переключаются synced state/posture. Ходьба использует distance-based фазу, двухзвенную IK для бёдер/коленей, посадку опорной стопы, подъём swing-стопы, перекат пальцев ног, противофазный мах рук, сгиб локтей и покачивание корпуса. Обычный claw использует `getAttackAnim`; release/windup/dash/leap/stun имеют отдельные progress-позы. Пальцы раскрываются и сжимаются по фазе удара, пружины сжимаются независимо, а key и задняя шестерня вращаются на общем валу без скачка угла при смене state. Добавлены flinch при уроне и совместное складывание суставов при смерти. Standing hitbox остаётся `1.2 × 6.5`, folded — `1.2 × 2.5`; windup crouches к `5.0` блока. Fold и crouch интерполируются, model vertical scale привязан к ground plane.
- Отдельный `SpringLoadedOldManDirector` наследует `SavedData` и хранится в Overworld `DimensionDataStorage`: `activeEntityUUID`, real-tick grace, chance, nightly schedule, sleep bonus и relocation deadline сериализуются в NBT. UUID сохраняется при `UNLOADED_TO_CHUNK`/`UNLOADED_WITH_PLAYER`; только explicit death/discard/dimension removal освобождает его. Grace — **48 000 реальных server ticks** после первого world entry, death или despawn; sleep не перематывает этот счётчик.
- После grace директор один раз за ночь назначает random roll time в **`13500–18000`**. Base chance **35%**; failed roll добавляет **10 percentage points** к следующей ночи до **75%**, success сбрасывает к **35%** (reset относится к броску, даже если подходящей terrain position не нашлось). Sleep во время scheduled check даёт один **+10%** следующей ночи: до разрешения check он пропускает текущий roll, после failed roll два указанных bonus могут суммироваться с cap 75%; повторные игроки не stack-ят sleep bonus. Optional sleep-interrupt sound не включён.
- Initial blind spawn ищется за **45–65** блоков от реального Overworld player: angle from look vector **>100°**, no direct LOS, block light **<4**, прочная опора и **7** свободных блоков plus полный standing AABB. Затем `STATE_OBSERVE` может silently перейти на visible **30–45**-block elevation/light-boundary position. Observe не регистрирует attack target goals, стоит statue-like и face player. После **>10 секунд** вне view/LOS он может silently переместиться на **5–10** блоков ближе только в следующую blind safe position.
- Tension `0–100`: passively **+1/second**, during direct eye contact **<15°** дополнительно **+25/second** (то есть эти две указанные скорости суммируются), а дистанция **≤16** блоков сразу даёт `100`. При `100` проигрываются ratchet/spring-release, visor flash длится **30 тиков (1.5 s)**, затем начинается `STATE_HUNT`.
- Hunt: ordinary claw **9.0** damage; dash requires LOS на **10–22** блоках и имеет **240-tick (12 s)** cooldown. Windup длится **30 тиков**, springs сжимаются, key spin, model/hitbox crouches к `5.0`; затем locked straight dash на **15** блоков. Hit игрока наносит **14.0** damage и strong knockback; wall collision даёт **50-tick (2.5 s) STUNNED**. Leap срабатывает при игроке на **3–7** блоков выше, движется forward до **7** блоков с apex claw strike; высота посадки фиксируется на старте, вертикальное и горизонтальное движение разделены, contact с низким уступом не даёт мгновенный stun, а потолок или **8** последовательных blocked ticks завершают прыжок с восстановлением gravity. Обычный HUNT может преодолеть подъём **1 блок** через Forge step/vault только если поднятый collision box свободен. Fold для overhead/path obstacles высотой **2.5–6.5** блоков проверяет проём на текущем Y и на **Y+1**, не раскрывается перед низким маршрутом или в воздухе, меняет posture/hitbox и даёт **60%** movement speed, metal scrape и CRIT/LAVA sparks. В folded HUNT прямой маршрут к ближайшей свободной позиции рядом с целью разрешён только на земле, в радиусе **24** блоков и при перепаде **≤1 блок** после посample-проверки всего folded AABB и collision-опоры. Поперечные смещения цели перебираются до **1 блок** с шагом `0.25`, поэтому дед сам выравнивает ширину `1.2` в проёме 2 блока даже когда игрок стоит в центре одной колонны, вместо объезда по центрированным path nodes. **Creative и spectator игроки никогда не являются целями**: director их не выбирает, а смена уже преследуемого игрока на creative/spectator немедленно очищает target и прерывает hunt/windup/dash/leap без урона. Пустой OBSERVE каждые **20 тиков** повторно ищет ближайшего валидного игрока в радиусе **100** блоков, поэтому возврат из creative в survival не оставляет деда неподвижным. Без сохранённого UUID 60-second target-loss timer не запускается; director waiting с устаревшим/null UUID может выбрать другого валидного игрока рядом.
- Attributes: health **100.0**, armor **4.0**, knockback resistance **0.5**. Выбран spec alternative для opening: входящий урон во время `STUNNED` умножается на **1.5×**; отдельный glowing-back mechanic не добавляется. При target loss на дистанции **>100** в течение **1200 тиков (60 s)** entity переходит в director waiting **без despawn и без reset director timers**. Relocation назначается через **3600–6000 реальных тиков (3–5 минут)** в blind zone; пока entity unloaded, UUID и deadline сохраняются, а teleport выполняется после его повторной загрузки.
- Зарегистрированы отдельные `tick_ambient` (observation volume/attenuation рассчитаны на **25+** блоков), `ratchet_windup`, `spring_release`, `metal_scrape_crawl`, `step_heavy`, hurt/death events, OGG assets и EN/RU subtitles. Звуковые файлы собраны из локальных mechanical samples мода с отдельными pitch/attenuation; внешних audio/runtime dependencies нет. За убийство игроком выпадают copper ingots и iron nuggets.

### Broken Spear (Corrupted)

- После успешных погодных, дистанционных, view и clearance проверок Director бросает отдельный variant roll: по умолчанию верхние **15%** диапазона `nextFloat()` создают `brassdiver:broken_spear`; обычный `brass_diver` остаётся отдельным типом. Нулевой детерминированный roll совместим со старыми forced-spawn проверками.
- В 0.9 для Broken Spear зарегистрированы отдельные `corrupted_ambient`, `corrupted_step`, `corrupted_hurt`, `corrupted_death` и `corrupted_slam` события с OGG-файлами и английскими/русскими subtitles; ordinary Brass Diver сохраняет прежний набор звуков.
- `/summon brassdiver:broken_spear ~ ~ ~` и `/give @p brassdiver:broken_spear_spawn_egg` создают вариант вручную. Egg использует цвета `0x2A3B32`/`0xC81D1D` и находится во вкладке **Brass Diver**.
- У варианта отдельная текстура с усиленной зелёной медной патиной и ржавыми потёками, треснувший визор и красный `#FF1A1A` `EyesLayer`. Геометрический красный конус полностью удалён: остаются только визор, server tracked `Blocks.LIGHT` уровня `7–9` с cleanup при перемещении/смерти/removal и редкие красные `DustParticleOptions`.
- Шланг из 14 перекрывающихся гофрированных секций крепится к верхнему ранцу/основанию шлема и плавной дугой длиной около `1.8` блока свисает вниз вдоль спины; Y каждой следующей секции увеличивается. Секции ориентированы по касательной, а дым/искры идут из нижнего рваного конца.
- В 0.8 заменена симметричная походка: корпус `body.zRot=0.12`, шлем `-0.08` плюс двухтиковые судороги каждые `60–100` тиков; правая нога делает широкий тяжелый шаг, левая — короткий задержанный волочащийся шаг с просадкой `root.y`. Левая рука в покое имеет `leftArm.xRot≈0.05` и `leftElbow.xRot=-0.35`, а при ходьбе болтается с фазовым запаздыванием `0.85` радиана.
- **Сорванная лебёдка** сохраняет импульс `1.35` по горизонтали. В 0.8.5 вертикальный запрос `0.55` складывается с входящим `deltaMovement.y`, после чего применяется жёсткий потолок `Math.min(newDeltaY, 0.35D)`: повторный pull не поднимает Y выше `0.35`, а горизонтальное притягивание сохраняется. На attach и разрыве цепи остаются 22 `ELECTRIC_SPARK`, discharge sound и fire на `2` секунды; отдельного shock `hurt`, урона `3.0F` и связанного vanilla knockback больше нет. Физический урон самого harpoon и OVERPRESSURE_SLAM не изменены.
- На дистанции `4.5–9.0` блока обычная волна заменяется **OVERPRESSURE_SLAM**: windup `12` тиков, dash со скоростью `1.35` не более `10` тиков, затем slam в радиусе `3.5` с `10.0F` урона, подъёмом `0.45` и Blindness на `60` тиков. Отдельный `breakDashObstacles()` вызывается только в фазе `DASH` и проверяет `getBoundingBox().inflate(0.6D, 0.0D, 0.6D)` каждый тик; движение и `SLAM_DASH_SPEED` не изменяются. Разрушение даёт block/electric-spark particles и уважает `mobGriefing`; planks требуют явного `corruptedBreaksPlanks=true`.
- При любой смерти Corrupted без условия `killed_by_player` гарантированно выпадает один `brassdiver:broken_spool` — **Overloaded Spool / Сорванная катушка**. В 0.8 его иконка перерисована как тёмный латунно-стальной барабан с оборванной цепью; предмет используется в крафте Harpoon Gun.

### Harpoon Gun

- `brassdiver:harpoon_gun` — **Гарпунная винтовка / Harpoon Gun**, прочность `250`, максимальный стак `1`, предмет находится во вкладке **Brass Diver**. Объемная JSON-модель состоит из 33 кубов: тёмное дерево, латунный ствол и ресивер, нижняя катушка с цепью, спусковая скоба и стальной трезубец; атлас — `textures/item/harpoon_gun_atlas.png`. Для GUI, ground/fixed, first- и third-person заданы отдельные `display` трансформации.
- В 0.9.5 удалён custom `HumanoidModel.ArmPose.create(...)`: main-hand gun возвращает vanilla `HumanoidModel.ArmPose.CROSSBOW_HOLD`. Узкий client Mixin перехватывает два private pose-method прохода и применяет сохранённый transform в старой in-pose-pass точке, до attack/crouch/bob/swim; generic post-setup restoration и manual `RenderPlayerEvent.Pre` rotations не используются. First-person sections, другие entities/poses, armor layers и geometry не предназначены для изменения. Совпадение старой посадки, normal/slim hands, shadows и Oculus/Iris ещё требует визуальной runtime-приёмки.
- Шaped-крафт `data/brassdiver/recipes/harpoon_gun.json` использует один `brassdiver:broken_spool`, два copper ingot, три iron ingot и одну `minecraft:chain`.
- ПКМ запускает физический `player_harpoon` со скоростью `1.8`, без гравитации, на дистанцию до `32` блоков. Используются те же объемные звенья и ориентированный 3D-наконечник из `ChainRenderer`, звук лебёдки и перезарядка `40` тиков; выстрел расходует одну единицу прочности.
- Попадание в живое существо наносит `8.0F` базового урона через обычный `hurt` и до 12 тиков сильно притягивает цель к стрелку (первый горизонтальный импульс `1.45`, затем `1.15`). Попадание в solid block фиксирует крюк на грани и до 20 тиков подтягивает уже игрока к точке вне блока; для `ServerPlayer` каждый импульс синхронизируется через `ClientboundSetEntityMotionPacket`, fall distance сбрасывается.

### Diving equipment and impulse sonar

- Полный `brassdiver:air_tank` содержит **14 400 единиц = 12 минут** спокойного подводного дыхания (`1` единица/тик). Два слота нагрудника дают до 24 минут. Спринт тратит **4 единицы/тик**, включая спринт над водой; спокойный таймер на суше не работает. Финальный урон дополнительно списывает `ceil(damage × 20)` единиц (минимум `20`). Удар также работает над водой. Дропы баллонов сохраняют прежние доли, но теперь содержат **12/9/6/3 минуты**.
- `brassdiver:sonar` — отдельный autonomous handheld-предмет с объемной JSON-моделью (**14 кубов/84 грани**), собственным `textures/item/sonar_atlas.png` **64×64** и оригинальным OGG-пингом `sounds/sonar_ping.ogg`: короткий тональный импульс трансдьюсера с затухающими подводными эхо, без дополнительного клапанного слоя. ПКМ работает **без diving chestplate, баллона и расхода воздуха**. Перезарядка — **100 тиков (5 секунд)**.
- Импульс не является радаром: сервер отправляет один снимок фиксированных точек в радиусе **32 блока**, клиент показывает расширяющееся кольцо частиц/геометрии и затухающие метки ровно **40 тиков (2 секунды)**. Entity ID и непрерывное отслеживание не передаются; после импульса метки удаляются. В снимок попадают **все типы entity** — ванильные и модовые, живые и неживые (например, item entity), кроме самого активировавшего игрока и already despawning post-kill diver. Corrupted обозначается красным, остальные сущности — бирюзовым; при переполнении сохраняются 64 ближайшие точки.
- Акустический радиус больше визуального — **48 блоков**. Пинг игнорирует стены и ordinary noise cooldown: живой diver получает **точную фиксированную точку импульса** для investigation, а не непрерывный путь к движущемуся игроку; director post-kill retreat по-прежнему не прерывается. Поэтому sonar одновременно раскрывает противника и раскрывает игрока.
- Кнопка **Tanks / Баллоны** находится слева от панели инвентаря, рядом с областью слотов, и следует за сдвигом панели при открытии книги рецептов.

Крафты находятся в `data/brassdiver/recipes/` и проверяются GameTest:

| Предмет | Ингредиенты shaped-крафта |
|---|---|
| `air_tank` | 4 copper ingot + 1 glass |
| `helmet_spotlight` | 2 copper ingot + 3 glass |
| `diving_helmet` | 7 copper ingot + 1 glass + 1 helmet spotlight |
| `diving_chestplate` | 6 copper ingot + 1 glass + 1 air tank |
| `diving_leggings` | 7 copper ingot + 1 prismarine crystals |
| `diving_boots` | 4 copper ingot + 3 prismarine crystals |
| `harpoon_gun` | 2 copper ingot + 3 iron ingot + 1 chain + 1 broken spool |
| `sonar` | 3 copper ingot + 2 iron ingot + 1 glass + 1 prismarine crystals |

Точный sonar pattern:

```text
" C "
"CPC"
"IGI"
```

`C` — copper ingot, `P` — prismarine crystals, `I` — iron ingot, `G` — glass; пробелы в строках — пустые ячейки. Spawn eggs остаются творческими/командными предметами, а `broken_spool` — дропом Corrupted и ингредиентом Harpoon Gun; для них отдельные крафты не добавлялись.

## Проверки

CI выполняет реальную ForgeGradle-сборку, проверку содержимого JAR, запуск dedicated server, headless-инициализацию клиента (LWJGL/OpenGL и sound engine) и изолированные legacy/armor server GameTests. Workflow сверяет число passed tests с количеством `@GameTest` методов в каждом suite, чтобы ожидаемый total не оставался устаревшим:

1. атрибуты и размеры сущности;
2. урон и slowness от CRUSH;
3. создание физического крюка, физическое попадание, отсутствие старых debuffs, а также world-space endpoints цепи, интерполяцию, влияние `yBodyRot` на катушку и совпадение повёрнутой локальной оси `+Z` с вектором к целям на `+Z`, `+X` и наклонному вектору;
4. летальный исход полного удара цепи по ослабленной цели и отсутствие цепи к мёртвой цели;
5. уменьшение урона цепи бронёй;
6. притягивание цели и отпускание цепи вблизи водолаза;
7. обрыв цепи по тайм-ауту;
8. первый Y-импульс и motion sync при подтягивании;
9. обрыв цепи за пределами `36` блока;
10. прерывание цепи ближним ударом игрока;
11. десять тиков grace period и обрыв при длительном перекрытии линии видимости;
12. немедленный запуск CRUSH после отцепления на `2.8` блока;
13. сохранение attack tick, partialTick и затухание веса во время обычного и прерванного recovery;
14. совпадение фазы шага и footfalls с пройденным расстоянием, отсутствие продвижения без движения;
15. запрет friendly fire между водолазами;
16. видимость через стекло и блокирование обзора камнем;
17. investigation сохранённой позиции шума без ложного aggro через стену;
18. директорские интервалы `12000–24000`, погодные шансы и правило конуса взгляда `< 0.2`;
19. реальный детерминированный спавн за спиной на очищенной поверхности, четырёхблочный clearance, радиус `120` и запрет второго преследователя;
20. урон и weakness от PRESSURE_BURST;
21. запуск CRUSH через настоящий combat goal;
22. загрузка ordinary loot table, диапазоны дропа и условие `killed_by_player`;
23. границы `0%`/`100%` variant roll, отдельный EntityType, egg и spool registration;
24. corrupted chain attach/release без отдельного shock damage/knockback, fire на 2 секунды, горизонтальный impulse `1.35`, потолок Y `0.35`, отсутствие его роста при повторном pull и обрезку входящего Y;
25. Overpressure Slam windup → dash → impact, урон, подъём и Blindness;
26. размещение light `7–9`, перемещение tracked light и cleanup при removal;
27. гарантированный `broken_spool` без игрока и без `killed_by_player`;
28. регистрацию Harpoon Gun, прочность `250`, стак `1`, реальный выстрел и блокировку повторного ПКМ во время cooldown `40`;
29. реальное попадание player harpoon в моба, attachment, урон не выше `8.0F` и сильный синхронизированный pull;
30. захват solid block и движение mock player к точке попадания под действием synced velocity;
31. idle-despawn на реальном `ServerPlayer`: сброс при acquisition target, границы `3600/3601` тиков и `64/64.01` блока, silent removal без игрока; тест isolated в отдельном batch;
32. defaults общего конфига, применение атрибутов к ordinary/Corrupted и регистрация пяти corrupted sound events;
33. entity harpoon range, cooldowns, hook speed и реальный distant shot;
34. selection priority и combat-range reachability для entity harpoon;
35. door-bash destruction только для genuine path obstructions у ordinary/Corrupted, сохранение open doors, below-path glass и unlisted blocks;
36. door-bash `mobGriefing=false`;
37. Corrupted dash glass/leaves/planks/stone filters, plank config default/override и неизменность motion;
38. pressure reset: default wall-gas shelter, opt-in smoke/Darkness `60` без suffocation/Confusion на реальном `ServerPlayer`;
39. tunnel grab detection на `1.5–4.5`, height blockage на `y+2`/`y+3`, отклонение закрытого chest-ray, first-priority selection, synced target ID, cooldown `45`, 20-tick hold, out-of-cover throw damage/knockback и cleanup через настоящий goal;
40. настоящий door-bash goal для живой цели; noise-only и direct invocation без цели не разрушают блоки, а target loss до impact отменяет удар;
41. повторная проверка tunnel opening и chest access до impact, отмена при потере clearance и сохранение intentional hold после hit tick;
42. stalk start, silent ambient interval, proximity/crosshair/300-tick transitions в hunting с deliberately divergent body/head yaw;
43. post-kill retreat для ordinary и Corrupted, блокировка re-aggro, idempotent duplicate kill notifications, distinct-kill server cooldown и silent discard ровно на tick `900`;
44. server-wide director cooldown: активен на tick `17999` и истекает после `18000` тиков;
45. zero-spread missed entity hook: прямая ray, collision segment limited to `30` блоков, removal и очистка endpoint;
46. live free-will ordinary/Corrupted observation с реальным `ServerPlayer`: нет attack goals, projectile, damage, slam, door destruction или tunnel hold/throw до прежних stalk exits.
47. перенос Michael's Spear egg в Brass Diver tab и сохранение Broken Spear/new old-man egg registration;
48. old-man attributes, standing/folded/windup hitboxes, animation names, fold boundaries и выбранный stun damage multiplier;
49. nightly chance cap/reset и NBT round-trip active UUID/real-tick grace/sleep bonus;
50. strict blind view cone, spawn distance/light/clearance constants;
51. close-range tension release и 1.5-second transition в HUNT;
52. dash windup/cooldown, wall-collision stun и 2.5-second recovery;
53. live observe tick с реальным ServerPlayer без aggro/урона;
54. target-loss waiting с сохранённым active UUID и 3–5-minute relocation delay;
55. сохранение active UUID при simulated chunk unload;
56. ignore creative/spectator при выборе цели, немедленный disengage при смене game mode и запрет урона creative игроку;
57. пустой creative OBSERVE без ложного target-loss waiting и повторный захват того же игрока после возврата в survival;
58. живой free-will HUNT с настоящим ServerPlayer, реально сокращающий дистанцию до survival цели;
59. server-safe двухзвенная IK: сгиб колена, swing/planted фазы стоп, точность FK, посадка подошвы на `Y=24` и безопасный clamp недостижимой цели;
60. отдельные normalized progress и animation hooks для release, dash, leap, stun, walk, sprint и crawl;
61. leap на площадку на **3 блока выше**: послетиковая проверка collision, преодоление ближнего уступа, посадка и восстановление gravity/HUNT;
62. живой free-will проход в поднятый на **1 блок** туннель **2×3**: игрок в центре одной колонны, автоматический выбор свободной позиции для ширины `1.2`, fold на маршруте и ноль ticks внутри блоков.

GameTests используют настоящий `ServerLevel`, сущности и projectile tick loop. Headless client smoke **не заменяет ручную приёмку**: надо посмотреть в обычном Forge client новую хромоту и опущенную левую руку, нисходящий шланг и положение дыма, отсутствие конуса, UV и тусклость визора в темноте, объемную модель винтовки в GUI/first/third person, совпадение цепи и крюка с целью, отдельные звенья, player motion sync и cadence анимации. Для сохранённого в 1.0 gun pose отдельно проверить обе third-person руки на normal/slim и left/right: рукоять должна лежать в кулаке, опорная рука — на корпусе, ствол и трезубец — вперёд по взгляду без drift при повороте головы; также проверить first-person, off-hand, attack/crouch/swim/bob, armor layers, shadows и Oculus/Iris. Для новых DOOR_BASH/TUNNEL_GRAB проверить читаемость crouch/reach/throw, path breaking только с живой целью и его отсутствие на одном шуме, extraction через `y+2`/`y+3` openings, motion sync и heavy breathing в обычном client. У Broken Spear проверить подъём примерно на 1.5–2 блока без «космической катапульты», отсутствие урона/knockback именно от discharge и сохранение sparks/звука/пожара. Для 1.0 отдельно проверить в fog неподвижность и visor-glow во время stalk, отсутствие re-aggro и pressure во время post-kill retreat, тихий discard и приглушённый exhale. Также послушать выстрел лебёдки, post-kill exhale и все пять corrupted sounds. Для **Деда на пружинах** отдельно проверить в обычном client силуэт 6.5 блока, hunched posture, exposed springs/gears/key, три claws, orange visor в темноте, folded `2.5`-block и windup `5`-block poses, dash/leap/stun transitions, вход в поднятый туннель 2×3 без застревания на пороге и раскрытия внутри него, blind observation и отсутствие второго UUID после chunk unload; послушать tick_ambient на 25 блоках, ratchet, spring release, scrape и heavy steps. Статические метрики OGG, матричная проверка transform и проверка alpha текстуры не являются listening/visual test.
