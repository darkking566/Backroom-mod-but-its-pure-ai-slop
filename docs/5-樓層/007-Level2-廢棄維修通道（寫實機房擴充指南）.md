# Level 2 廢棄維修通道（Abandoned Utility Halls）— 寫實機房擴充步驟指南

> **用途**：這份文件是一份「可直接交給全新對話執行」的 Level 2 寫實度升級施工書。
> **為什麼需要這份升級？** 目前 Level 2 的主通道、熱區／冷區／毒氣區、15 種結構變體（`PIPE_HALL`、`TWIN_RUN`、`BOILER_LOOP`、`TRUNK`、`SUMP`、`CATWALK_HALL` 等）、20 種通道 POI、Zero Boiler（零號鍋爐）與 EL3A 窄軌鐵道已經很完整，但「開門進去的小房間」仍有明顯公式化空缺：
> - `STORAGE`（儲藏室）只在靠牆亂數塞箱子、鐵桶與雜物；
> - `MACHINES`（機房）每 3 格整齊重複擺放一整排完全相同的 `MACHINE_CABINET` + `MACHINE_PANEL`；
> - `L_ROOM`（L 形角室）幾乎是空的。
>
> 本企劃分 **4 個階段** 補齊 **6 種全新寫實維修／泵閥／後勤房間（每種 3 變體）** ＋ **翻新原本 3 種公式化舊房（各升 3 變體，同時保留空房／虛空／EL3A／MACCHINA／Zero Boiler）** ＋ **門外編號銘牌、分區管廊聲景與克制微異常聯動**。

---

## 一、開工前必讀與紅線（新對話第一步先檢查）

在動任何程式碼或貼圖之前，請先完整閱讀：
1. [CLAUDE.md](../../CLAUDE.md) 與 [tasks/todo.md](../../tasks/todo.md)
2. 現有 Level 2 總覽：[docs/5-樓層/007-Level2-廢棄維修通道.md](./007-Level2-廢棄維修通道.md)
3. 參考前例：
   - Level 3 指南：[docs/5-樓層/008-Level3-發電站（寫實機房擴充指南）.md](./008-Level3-發電站（寫實機房擴充指南）.md)
   - Level 4 完工紀錄：[docs/5-樓層/009-Level4-廢棄辦公室.md](./009-Level4-廢棄辦公室.md)

### 絕對不能踩的專案與 Level 2 專屬紅線

| 紅線項目 | 具體規定與 Level 2 專屬原因 |
| :--- | :--- |
| **不動無關檔案與未完成模組** | 絕對不要碰 `level7/*`、`level8/*`、`core/gravity/*`，也不要擅自 `git commit` / `git push`。 |
| **ServerState 追蹤** | 在實體房間內實作「玩家可互動狀態、開關門／閥門／置物櫃、冷卻計時或微異常觸發」時，涉及伺服器可變狀態（除 `Level2Layout` 的確定性種子外）一律使用 `ServerState.track`，禁止用無持久化或散落的靜態/執行個體欄位。 |
| **模型座標限 `[0..16]`** | Minecraft 方塊模型 JSON 的 `elements[].from/to` 絕對必須落在 `[0, 16]` 之內（高家具拆成上下兩顆方塊配對，例如雙格更衣櫃、兩格高管閥架），否則 Fabric 1.21+ 會載入失敗或面片裁切。 |
| **雙套貼圖 + labPBR** | 每個新增或修改方塊都必須同時具備 **基礎包（base）** 與 **寫實包（realistic）** 貼圖：平面方塊 `128x128`、道具方塊 `64x64`，且寫實包需含 `_n.png`（法線）與 `_s.png`（高光／粗糙度／自發光）並避開純白全反光死角。 |
| **千萬不能亂跑 `tools/make_level2.py`** | 如 [007-Level2-廢棄維修通道.md](./007-Level2-廢棄維修通道.md) 記錄，重跑舊版 `tools/make_level2.py` 會覆蓋 `tools/make_level2_polish.py` 產生的隨機牆地旋轉貼圖！**所有本企劃新方塊貼圖一律寫進獨立新腳本**（例如 `tools/make_level2_utility_phase1.py`、`tools/make_level2_utility_phase2.py` 等），絕不重跑舊 `make_level2.py`。 |
| **絕對保留 `Zero Boiler` 與 `EMPTY -> Level 64`** | 1. 不可佔用或破壞 `Level2Boiler.at(seed, rx, rz)` 所在的零號鍋爐區域。<br>2. **不可消除或改變 `RoomKind.EMPTY` 的 RNG 抽選結果**：`Level2Heat.isResidentialAnomalyRoom` 依賴稀有的純 `EMPTY` 空房作為通往 **Level 64** 的隱藏出口！ |
| **絕對保留出口、標誌與特殊房** | 不可覆蓋或阻擋 `EL3A`（與窄軌鐵道）、`MACCHINA`、`VOID`、`17` 種有門出口、`8` 種無門出口（含 `Level 38` 摺疊區、`Level 158` 遠離段、`Level 101/126/902`）、`Level2ExitSigns`（綠紅安全出口燈）與牆面紅色 `1` / `3` / `4` 噴漆數字，也不可與 `Level2PoiPlan` 的 `20` 個通道 POI 相撞。 |
| **4 格淨高限制與門口淨空** | Level 2 房間地板為 `FLOOR_Y = 32`、天花板為 `CEILING_Y = 37`，室內實際淨高只有 **`h = 1..4`**（`y = 33..36`，共 4 格，比 Level 3 的 6 格矮），吊管與機台嚴禁往下壓到走路頭高（保持 `h = 1..2` 通道淨空）。所有門位（`plan.doorways`）內側至少留出 `3×2` 迴轉淨空（門扇處 `dx=0, dz=0` 週邊絕不可擺障礙物）。 |
| **光影暗房底部可見度** | Level 2 在 Complementary Unbound 光影下極暗。所有不點燈的 `lit = false` 或 Variant 2 停機廢棄房，至少要在門口或牆角保留 1 顆極暗的防爆燈（`CAGED_BULB`／`EMERGENCY_LIGHT`）或 labPBR 微發光指示燈（設備 LED／壓力表夜光刻度），禁止全黑伸手不見五指。 |
| **純 JUnit 與 Atlas 規則** | 所有新規劃與微異常純邏輯測試（如 `Level2UtilityRoomsTest`）只寫純 JUnit 5，**不可呼叫 `MinecraftClient` 或觸發 `Bootstrap.initialize()`**；跑過 `./gradlew runGametest` 截圖後，**必須執行 `./gradlew test -Plevels=atlas -PwriteAtlas`** 更新圖集；翻譯必須同時維護 `en_us.json` 與 `zh_tw.json`，掉落物由 `tools/make_level_block_drops.py` 生成。 |

---

## 二、Level 2 現況架構對照與擴充接點

開工前請先對照以下已存在的核心類別與常數，擴充時直接沿用同一套命名與分層結構：

| 層級 / 檔案 | 關鍵結構與現有數值 | 本企劃擴充方式 |
| :--- | :--- | :--- |
| **規劃器** | `src/main/java/dev/noclip/backrooms/level2/Level2Plan.java` | 新增 `RoomKind` 與獨立鹽值（Salt）分佈。 |
|  | `N = 16`, `CELL = 5`, `SIZE = 80`（80×80 區域網格） | 原有鹽值：`PLAN=201`, `EDGE=202`, `HALLS=212`, `DEEP=213`, `LATE=214`, `FOLD=215`。 |
|  | 建構順序：`Level2Boiler.at` → `placeRooms(random)` → `placeHalls(halls)` → `carveMaze(random)` → `addLoops(random)` → `openEdges` → `openHalls` → `placeRoomDoors(random)` → 區域／出口／摺疊／深井 | **關鍵接點**：建議新增 `UTILITY_PHASE1_SALT = 217` 與 `UTILITY_PHASE2_SALT = 219`，在 `placeHalls(halls)` 之後、`carveMaze(random)` 之前插入，並使用獨立的 `Random` 實例。這樣 `carveMaze` 會自然繞開新房間、`placeRoomDoors` 自動幫門位裝鋼門，而且完全不污染 `placeRooms(random)` 裡 `EL3A`、`MACCHINA`、`EMPTY`、`VOID` 的亂數序列！ |
| **格子佈局器** | `src/main/java/dev/noclip/backrooms/level2/Level2Layout.java` | 在 `tile(seed, x, z)` 依照房間座標 `(lx = x - room.x0(), lz = z - room.z0())`、`room.w * CELL`、`room.h * CELL`、`variant = roomVariant(seed, room)`（0/1/2）與避門淨空判定，將每格對應到具體 `TileKind` 與朝向。 |
|  | 舊房間邏輯：`STORAGE` 只在四邊塞 `CRATE/DRUM/SCRAP/TOOLBOX/CABLE_REEL/LUMBER_STACK`；`MACHINES` 只在 `(lz - room.z0()) % 3 == 2` 擺同款 `CABINET`；`L_ROOM` 幾乎無細部家具。 | Phase 1 & 2 新增 6 種新 `RoomKind` 的格子規則；Phase 3 把 `STORAGE`、`MACHINES`、`L_ROOM` 也改造成三種主題變體（保留 `EMPTY` 不動）。 |
| **方塊生塊器** | `src/main/java/dev/noclip/backrooms/level2/Level2ChunkGenerator.java` | `FLOOR_Y = 32`, `CEILING_Y = 37`, `TOP = 36`, `HEIGHT = 48`（室內淨高 `h = y - FLOOR_Y`，範圍 `1..4`）。 |
|  | 注意 `Level2PoiPlan.at(seed, x, z)` 在 `h <= 3` 先行判定，其次才進入 `switch (tile.kind())`。 | 在 `switch (tile.kind())` 補入新家具方塊放置（如雙層水泵機座、高壓總閥台、壓力表頭、維修工作台、點檢更衣櫃上下格、蒸汽分汽缸等），並依 `h = 1..4` 嚴格控制門扇側與天花板懸吊管高度。 |
| **方塊與圖鑑** | `src/main/java/dev/noclip/backrooms/level2/Level2Blocks.java` | 現有 115 顆已註冊方塊。每階段約新增 12～15 顆方塊（全部走現有 `BlockRegistry`／掉落／翻譯／雙貼圖腳本規範）。 |
| **音效** | `src/main/java/dev/noclip/backrooms/level2/Level2Sounds.java` | 已有 **27 個 CC0 音效事件**（`MACHINE`, `STEAM`, `STEAM_BLAST`, `GAS_LEAK`, `DRIP`, `PIPE_KNOCK`, `CIRCUIT_DOWN`, `LOCKED`, `HUM`, `VALVE_TURN`, `TERMINAL`, `PAPER`, `CRATE_OPEN`, `METAL_LATCH`, `SCRAP_RUMMAGE`, `ELECTRIC_SHOCK`, `DRUM_FILL`, `ROPE_PULL`, `SPATIAL_LOOP` 等）。Phase 4 直接復用這些現成優質音效，不必再外找檔案！ |
| **互動與 Gametest** | `Level2PoiEvents.java` / `Level2Boiler.java` / `Level2ClientTest.java` | `Level2ClientTest` 已支援 `-Plevels=2` 與 `TestFilter.section(...)`。可擴充 `utility` section 測試組。 |

---

## 三、四階段詳細實施步驟

---

### Phase 1：管線調度與泵閥核心三件組（Booster Pump / Valve Control / Water Treatment）

**目標**：讓 Level 2 終於有真正像「大樓／地下大型機電與給水幹管中樞」的核心機房，不再只有走廊上的管線裝飾。

#### 1.1 新增 3 種 `RoomKind` 與各自 3 個主題變體

| RoomKind | 建議尺度（Cell） | 變體 0（正常／巡檢中） | 變體 1（帶壓運作／局部維修） | 變體 2（停水排空／老舊鏽蝕） |
| :--- | :---: | :--- | :--- | :--- |
| **`BOOSTER_PUMP_ROOM`**<br>加壓泵浦室 | `2×2`（10×10 格） | **並聯雙泵主機組**：兩台綠色重型離心泵並排在水泥防震基座上，中間有迴轉檢修通道，牆邊配啟動控制箱與壓力表。 | **單泵大修圍欄組**：一號泵外圍拉起黃黑警示鏈＋防油托盤與可攜式工作燈，二號泵旁堆放備用葉輪與法蘭墊片。 | **停機排水舊泵室**：地板帶淺積水／鏽斑貼花，一台泵外殼開啟露出馬達線圈，牆角保留極暗應急指示燈確保光影可見度。 |
| **`VALVE_CONTROL_ROOM`**<br>總閥調度與值班室 | `2×1` 或 `2×2` | **管網調度值班間**：正面是大型管網流向圖背板（含發光訊號點與各分區閥位標記），下方配對講機控制桌、閥位記錄夾與轉椅。 | **管閥切換作業區**：牆壁貼滿管路對照藍圖，桌面攤開扳手組與緊急閉鎖牌（Lockout-Tagout 紅吊牌），一側設高壓手輪閥組。 | **廢棄封存調度台**：調度桌面板破損熄滅僅剩 1 顆橘色故障燈閃爍，手輪閥被鐵鍊鎖死，地板散落舊巡檢單。 |
| **`WATER_TREATMENT_ROOM`**<br>軟水過濾與藥劑間 | `2×2` | **樹脂濾罐與藥桶列**：三座立式加壓濾水罐沿內側排開，旁有高密度藍色加藥桶、取樣水槽與水質試紙架。 | **管路沖洗化驗站**：濾罐旁增設金屬取樣管與水質記錄檯，地板有微濕水漬與橡膠防水踏墊。 | **滲漏鹽垢舊水房**：罐體底部覆滿白色水垢／鏽漬，濾罐蓋微開、旁堆空鹽袋，門口保留低亮度壁燈。 |

#### 1.2 Phase 1 新增方塊清單（約 14 顆）
1. **建築與通用標識**：
   - `utility_room_sign`（門外牆面工業銘牌方塊：支援動態編號與中文／英文房號顯示，如 `PUMP-02`、`VALVE-A`、`WTP-01`）
   - `concrete_plinth`（帶倒角黃黑邊條的機台防震水泥基座）
   - `floor_drain_grate`（鑄鐵集水地漏格柵，含凹槽法線）
2. **加壓泵房**：
   - `booster_pump_body`（離心加壓泵主體，含法蘭入口／側向蝸殼與葉輪軸蓋）
   - `pump_motor_housing`（散熱鰭片工業馬達尾座，Variant 2 可設為半拆露線圈態）
   - `pump_starter_cabinet`（帶紅／綠運行鈕與電流表的落地啟動櫃）
3. **總閥調度室**：
   - `pipe_schematic_board`（含區段訊號 LED 的大型管網流程背板，Phase 4 可與熱／冷／毒氣區聯動）
   - `valve_control_console`（斜面板對講機／閥控調度桌）
   - `handwheel_manifold`（雙聯紅色鑄鐵手輪高壓閥組，右鍵可切換開／關並觸發 `VALVE_TURN` + `STEAM`）
   - `lockout_valve_tag`（懸掛紅色「禁止啟用」安全鎖牌的鎖閉閥）
4. **水處理與藥劑間**：
   - `filtration_tank_lower` / `filtration_tank_upper`（兩格高工業壓力濾罐，總高限 `h=1..3` 以免撞到 `h=4` 吊管）
   - `chemical_dosing_drum`（帶透明液位計刻度條的藍色加藥桶）
   - `sampling_sink`（不鏽鋼水質採樣槽與雙龍頭）

#### 1.3 規劃整合與交互
- 在 `Level2Plan` 新增 `UTILITY_PHASE1_SALT = 217`，在 `placeHalls` 後置入 `BOOSTER_PUMP_ROOM`、`VALVE_CONTROL_ROOM`、`WATER_TREATMENT_ROOM`（每 80×80 區域依機率安全放置 2～4 間，避開 `Level2Boiler.at`、已佔用格、`EL3A` 與出口通道）。
- `handwheel_manifold` 右鍵轉動切換開度，觸發 `Level2Sounds.VALVE_TURN` 與微弱蒸氣粒子；`valve_control_console` 右鍵播 `Level2Sounds.TERMINAL` 並回報當前區段水壓／溫度／氣體狀態（提示玩家是否接近熱區或毒氣區）。
- `utility_room_sign` 在 `placeRoomDoors` 後統一掛到每一間新房門口外側 `h=2`（不佔走道淨空）。

---

### Phase 2：維修班後勤與蒸汽分配三件組（Maintenance Shop / Crew Booth / Steam Manifold）

**目標**：補上「這裡真的曾有輪班維修工人在待命、吃便當、領工具、巡檢蒸汽分汽缸」的人味與生活痕跡。

#### 2.1 新增 3 種 `RoomKind` 與各自 3 個主題變體

| RoomKind | 建議尺度（Cell） | 變體 0（整潔值班態） | 變體 1（剛離席／作業中） | 變體 2（撤離停班／封閉） |
| :--- | :---: | :--- | :--- | :--- |
| **`MAINTENANCE_SHOP`**<br>機電維修工坊 | `2×2` | **標準鉗工工作站**：重型鋼木工作台配虎鉗、牆面洞洞板掛滿板手／螺絲起子、一側排整齊零件抽屜櫃與焊接面罩架。 | **焊接搶修現場**：工作台上放著半截切開的法蘭管與砂輪機，旁擺乙炔／氮氣雙瓶推車與電纜盤。 | **凌亂廢棄修理間**：抽屜半開、工作台歪斜堆滿鏽蝕管件，僅角落防爆燈維持極暗照明。 |
| **`CREW_BOOTH`**<br>維修班值勤休息室 | `1×2` 或 `2×1` | **雙人輪班值日亭**：靠牆有雙格員工鐵皮更衣櫃（上下格聯動）、值班打卡鐘／巡檢白板、折疊木桌與保溫水壺。 | **夜班交接中**：小桌放著半杯冷掉的咖啡杯與打開的《管廊巡檢日報》，安全帽掛在牆鉤上，風扇低速運轉。 | **停用值班室**：更衣櫃門半敞（裡頭空無一物或只剩舊工衣）、桌椅積灰、打卡鐘螢幕黑屏。 |
| **`STEAM_MANIFOLD_ROOM`**<br>蒸汽分汽缸與疏水站 | `2×2` | **主分汽缸集管室**：中央架設粗大包覆鋁皮的保溫分汽缸（Steam Header），上方分出 3 支不同方向蒸汽支管、下方接疏水閥與冷凝水回收槽。 | **洩壓排汽點檢室**：主閥旁接出測試壓力表與熱電偶接頭，地面設防燙格柵走道與「高溫管線勿近」警示牌。 | **結露滴水老管室**：保溫鋁皮多處剝落露出石棉／鏽管，牆角凝結水滴不斷落入集水盤，配低輝度紅色報警燈。 |

#### 2.2 Phase 2 新增方塊清單（約 14 顆）
1. **維修工坊**：
   - `heavy_workbench`（鋼架實木鉗工工作台，含台虎鉗立體模型，右鍵可打開手寫維修紀錄或響起工具碰撞聲）
   - `pegboard_tool_rack`（洞洞板懸掛扳手／鉗子／測電筆牆面面板）
   - `parts_drawer_cabinet`（多抽屜小零件鐵櫃）
   - `gas_cylinder_rack`（雙瓶工業氣瓶固定架與壓力調壓閥）
2. **維修班值勤室**：
   - `crew_locker_lower` / `crew_locker_upper`（雙格工業藍灰鐵皮更衣櫃：**必須實作上下同步開關門與狀態連動**，與 Level 4 雙格文件櫃／儲物櫃做法一致，右鍵開門播 `Level2Sounds.METAL_LATCH`）
   - `punch_clock_wall`（機械打卡鐘＋插卡架）
   - `inspection_log_desk`（值班鋼桌＋巡檢登記簿／手電筒，右鍵讀出不同班次巡檢殘頁）
   - `crew_coffee_table`（帶保溫壺與搪瓷杯的小茶桌）
3. **蒸汽分汽缸室**：
   - `steam_header_tank`（橫向圓筒形包鋁保溫主分汽缸方塊，支援兩端封頭與中間段拼接）
   - `steam_trap_unit`（鑄鐵熱動力式蒸汽疏水閥組）
   - `condensate_tank`（不鏽鋼冷凝水回收箱，帶液位視鏡）
   - `hot_surface_sign`（黃底黑字三角燙傷警示牌）
   - `insulated_pipe_elbow`（鋁皮保溫蒸汽管彎頭，方便組出立體歧管而不穿牆／不擋 `h=1..2` 走道）

#### 2.3 規劃整合
- 在 `Level2Plan` 新增 `UTILITY_PHASE2_SALT = 219`，在 Phase 1 房間之後、`carveMaze` 之前放入 `MAINTENANCE_SHOP`、`CREW_BOOTH`、`STEAM_MANIFOLD_ROOM`（維持走道與出口連通，與 `UTILITY_PHASE1` 一樣確保不與既有特殊區衝突）。
- `crew_locker_lower` / `crew_locker_upper` 使用 `ServerState.track` 與同步破壞／狀態更新保護。

---

### Phase 3：改造原本 3 種公式化舊房 ＋ 門外細節拋光

**目標**：消滅現存世界裡最出戲的三個舊房間模板（`STORAGE`、`MACHINES`、`L_ROOM`），同時**完全不動** `EMPTY`（留給 Level 64 異常）、`VOID`、`EL3A` 與 `MACCHINA`。

#### 3.1 將 3 種舊房升級為各 3 種寫實變體

1. **`STORAGE`（舊儲藏室 → 分區物資庫，3 變體）**
   - 原本缺陷：只在靠牆隨機灑箱子與桶，像雜物隨便塞。
   - **Variant 0 — 重型管材與零件架庫**：使用中央背靠背貨架＋端部棧板（`LUMBER_STACK`、`CABLE_REEL`）構成「U 字動線＋中島通道」，貨架底層放 `CRATE`、上層放 `TOOLBOX` 與小箱。
   - **Variant 1 — 危化品與潤滑油桶區**：規劃明顯黃線防漏區，整齊排列 `DRUM` 與 Phase 1 的 `chemical_dosing_drum`、配 `floor_drain_grate` 地漏與 `hot_surface_sign`／警示貼。
   - **Variant 2 — 清空撤離庫房**：只剩一個倒塌的棧板、幾個開蓋空木箱（`CRATE`）、堆疊廢金屬 `SCRAP` 與微弱懸吊燈。
   - *要求*：保留原本互動拾取／翻找功能（`CRATE_OPEN`、`SCRAP_RUMMAGE`、`DRUM_FILL`）不受破壞！

2. **`MACHINES`（舊機房 → 實戰變配電／控制機房，3 變體）**
   - 原本缺陷：每 3 格無腦複印一整排一模一樣的 `CABINET`。
   - **Variant 0 — 雙列對向配電盤室（Hot-Aisle / Cold-Aisle）**：兩排機櫃正面相對（中間保留 2 格操作走道），尾端接 `pump_starter_cabinet` 或顯示總表，地面鋪絕緣橡膠走道墊。
   - **Variant 1 — 局部檢修機房**：一側機櫃保留正常配電盤，對側中段改為「敞開檢修面板＋臨時接地棒＋工作台車（含 `TOOLBOX` 與線軸 `CABLE_REEL`）」。
   - **Variant 2 — 跳脫斷電配電室**：半數 `MACHINE_PANEL` 使用暗態／故障紅燈，配電盤旁掛「LOTO 閉鎖牌」，地板偶見掉落手電筒與焦痕（複用現有 `ELECTRIC_SHOCK`／`CIRCUIT_DOWN` 氛圍）。

3. **`L_ROOM`（舊 L 形轉角間 → 功能性轉角勤務間，3 變體）**
   - 原本缺陷：結構是 L 形轉角房間，但內部幾乎沒主題，進門看一眼就想走。
   - **Variant 0 — 轉角水泵巡檢交會點**：短臂放儀表板＋消防水管捲盤，長臂放維修椅、雜物桶與貼牆管架。
   - **Variant 1 — 轉角工具暫存彎**：把長臂做成單側洞洞板維修長桌，短臂當成手推車與電纜盤停車格。
   - **Variant 2 — 廢棄轉角管道井前室**：轉角內凹處塞滿立管（含手輪閥與疏水閥），地上擺集水盤與潮濕腳印／鏽漬。

#### 3.2 門外細節與房門拋光
- **所有 9 種房間（新 6 種 + 翻新 3 種）全部補齊門外 `utility_room_sign`**：依距離最近的門自動決定朝向與房號字樣（例如 `STOR-04`、`ELEC-12`、`CORN-03`、`PUMP-01`、`VALVE-02`、`WTP-03`、`SHOP-05`、`CREW-01`、`STEAM-02`）。
- 檢查原本 `Level2ChunkGenerator` 內對門扇周邊的處理，確保翻新後 **沒有任何家具頂住鋼門** 或擋住 `Level2ExitSigns` 標牌。

---

### Phase 4：分區管廊聲景、克制微異常聯動與全量雙模式 QA

**目標**：讓房間不只是靜態佈景，而是真正與 Level 2 的 **熱區／冷區／毒氣區／EL3A／Zero Boiler** 世界機制產生呼吸感，並完成硬核驗證與截圖審查。

#### 4.1 分區管廊聲景（直接復用 `Level2Sounds` 現有 27 個音效，不隨便加龐大音檔）
建立 `Level2UtilityEvents.java`（依房型、氣候區、與 `ServerState.track` 冷卻控頻，維持後室安靜壓迫的克制基調）：
- **在 `BOOSTER_PUMP_ROOM`（Variant 0/1）附近**：低頻馬達共振 `HUM` + 偶發流水／加壓管敲擊 `PIPE_KNOCK`（極低音量、長冷卻）。
- **在 `STEAM_MANIFOLD_ROOM`**：間歇蒸汽疏水聲 `STEAM` + 金屬熱脹冷縮輕響。
- **在 `WATER_TREATMENT_ROOM`**：緩慢滴水 `DRIP` 與過濾微響。
- **在 `MAINTENANCE_SHOP` / `CREW_BOOTH`**：幾乎靜止，只有極低機率聽到遠處管內敲擊或電磁繼電器輕響，突出反差感。

#### 4.2 四個確定性、可單測、克制的微異常與跨空間聯動
全數實作為純邏輯可測方法（類似 Level 4 的 4 個純異常函式），用 `ServerState.track` 限制觸發間隔，不驚悚跳臉（No cheap jumpscares）：
1. **`tryPhantomPipeKnock`（管道回聲錯位）**：玩家獨自待在 `BOOSTER_PUMP_ROOM` 或 `L_ROOM` 時，背後剛走過的閉鎖閥方向極輕微傳來 3 下規律金屬敲擊（`PIPE_KNOCK`），檢查時卻沒有任何人。
2. **`tryPhantomValveHiss`（自動復位微洩壓）**：在 `STEAM_MANIFOLD_ROOM` 或 `VALVE_CONTROL_ROOM`，當玩家轉動手輪閥後遠離 12 格再回頭（或經過短暫冷卻），另一側沒人碰過的管閥短促嘶氣（`STEAM`）半秒，壓力表微跳。
3. **`tryPhantomCrewLocker`（值勤櫃異響）**：在 `CREW_BOOTH` 關閉已打開的 `crew_locker` 並背對離開門口時，背後隨機傳來一次輕微門鎖搭扣聲（`METAL_LATCH`）；回頭看時櫃門已重新虛掩。
4. **`tryGaugeNeedleJump`（遠端壓力讀數同步）**：操作 `VALVE_CONTROL_ROOM` 的 `pipe_schematic_board` / `valve_control_console` 時，會依照當前區域真實的 `Level2Heat` 氣候（高溫熱區／深寒低溫／毒氣洩漏半徑）與最近 `EL3A`／Level 3 出口方位顯示管網遙測文字（純 HUD／訊息條提示，給玩家真實探索線索，絕不爆雷出座標數字直接破關）。

#### 4.3 全量測試與 1080p 雙模式視覺 QA（絕對收尾標準）
1. **純 JUnit 邏輯測試 `Level2UtilityRoomsTest.java`**：
   - 覆蓋所有 **9 種房型 × 3 種變體 = 27 種組合**；
   - 驗證每個區域的 `RoomKind` 生成覆蓋率、所有 `plan.doorways` 內外側淨空無阻塞、高度 `h=1..4` 不越界、`Level2Boiler.at` 零入侵、`EMPTY`（Level 64 出口候選房）與 `EL3A`／`MACCHINA`／`VOID`／17 門出口／8 無門出口與 `20` 個 POI 皆完好無損；
   - 驗證 4 個微異常純函式的冷卻、門檻與確定性觸發邏輯。
2. **模型／貼圖／翻譯／掉落物檢查**：
   - 執行 `tools/make_level_block_drops.py`；
   - 核對所有新方塊 `en_us.json` & `zh_tw.json` 翻譯齊全；
   - 檢查所有方塊 JSON `elements` 在 `[0, 16]`；
   - 執行 `./gradlew test -Plevels=atlas -PwriteAtlas` 與完整 Level 2 單測 `./gradlew test --tests "dev.noclip.backrooms.level2.*"`。
3. **1080p 雙模式真機／Gametest 視覺驗收**：
   - 在 `Level2ClientTest.java` 加入 `utility`（或細分 `utility_p1`、`utility_p2`、`utility_p3`、`utility_p4`）測試區段，對新增房間與翻新舊房拍攝 **無光影（Vanilla）** 與 **Complementary Unbound（`-Pshaders`）** 兩套 **1080p 全解析度（`-Pfullres`）** 截圖，用讀圖工具實際眼睛檢查：
     - 貼圖有無破圖、紫黑格、Z-fighting、貼圖比例失真或金屬過曝死白；
     - 光影下暗變體（Variant 2）地板與通道輪廓是否仍清楚可辨；
     - 4 格淨高下吊管、濾罐與機台是否壓迫到不能正常通行；
     - 門口 `utility_room_sign` 與原本 `Level2ExitSigns`／紅漆數字是否清楚且不重疊。
4. **收尾更新文件**：完成後回寫 [docs/5-樓層/007-Level2-廢棄維修通道.md](./007-Level2-廢棄維修通道.md) 與 [tasks/todo.md](../../tasks/todo.md)。

---

## 四、每階段通用 9 步 SOP 與驗證指令速查表

每個階段（Phase 1 → 2 → 3 → 4）請務必**單獨執行並過關再進下一階段**，每階段統一跑這套流程：

1. **先讀檔案再寫扣**：讀 `Level2Plan.java`、`Level2Layout.java`、`Level2ChunkGenerator.java`、`Level2Blocks.java` 相關行區段，確認行號與既有常數。
2. **設計與寫入新方塊 + 模型 + 掉落物**：註冊方塊、寫 Blockstate / Model JSON（嚴格 `[0..16]`）、執行 `python tools/make_level_block_drops.py`、補雙語翻譯。
3. **寫獨立階段貼圖腳本（禁止跑舊 `make_level2.py`）**：例如 `tools/make_level2_utility_phase1.py`，同時輸出 `base` + `realistic`（含 `_n.png` / `_s.png`）。
4. **寫佈局與生塊邏輯**：更新 `Level2Plan`、`Level2Layout`、`Level2ChunkGenerator`（嚴守 `h=1..4`、門位 `3×2` 淨空與特殊區閃避）。
5. **（Phase 1/2/4 適用）補互動與伺服器狀態**：用 `ServerState.track` 實作開關閥／雙格櫃同步／遙測或微異常，音效全從 `Level2Sounds` 取用。
6. **撰寫／擴充純 JUnit 測試**：更新 `Level2UtilityRoomsTest.java`（不觸及 Minecraft 客戶端），驗證佈局確定性、零阻塞、特殊區保留。
7. **跑純測試與 Atlas 圖集更新**：
   ```powershell
   ./gradlew test --tests "dev.noclip.backrooms.level2.*" -Plevels=2
   ./gradlew test -Plevels=atlas -PwriteAtlas
   ```
   *(註：若有架構／方塊登錄共用測試，一併跑 `ArchitectureTest` / `LevelBlocksTest` 相關過濾檢查，確認無任何 regressions。)*
8. **跑 1080p 雙模式視覺 QA（Vanilla + Complementary Unbound）**：
   ```powershell
   # 1) 原版光影 1080p 截圖
   ./gradlew runGametest -Plevels=2 -Psections=utility -Pfullres

   # 2) Complementary Unbound 光影 1080p 截圖
   ./gradlew runGametest -Plevels=2 -Psections=utility -Pfullres -Pshaders
   ```
   *(跑完若有修改資源或只為產圖，記得再次確認 Atlas：`./gradlew test -Plevels=atlas -PwriteAtlas`。)*
   並用讀圖工具實際檢視產出的截圖，確認沒問題才算該階段過關。
9. **階段回報**：向使用者條列本階段新增／修改了哪些房間與變體、測試結果、雙模式截圖觀察到的視覺結論（若有修復也一併說明），再進入下一階段。

---

## 五、可直接複製貼給新對話的開場指令範本

你開一個新對話時，可以直接把下面整段 **Phase 1 指令** 複製貼上去；跑完一個階段驗收通過後，再貼下一階段的簡短接續指令即可。

### 貼給新對話的「Phase 1 開場指令」

```text
請先完整閱讀以下三份檔案再開始動手：
1. CLAUDE.md
2. tasks/todo.md
3. docs/5-樓層/007-Level2-廢棄維修通道（寫實機房擴充指南）.md

讀完後，請嚴格按照指南中「Phase 1：管線調度與泵閥核心三件組」與「每階段通用 9 步 SOP」執行 Phase 1（BOOSTER_PUMP_ROOM、VALVE_CONTROL_ROOM、WATER_TREATMENT_ROOM 各 3 變體 + utility_room_sign 與對應方塊、雙套貼圖＋labPBR、掉落物、中英翻譯、純 JUnit 測試、Atlas 更新、以及 1080p Vanilla + Shaders 雙模式 runGametest 截圖檢查）。

特別提醒 Level 2 專屬紅線：
- 絕對不可執行舊的 tools/make_level2.py（會蓋掉 make_level2_polish.py 的牆地隨機旋轉）；本階段貼圖請寫進獨立新腳本 tools/make_level2_utility_phase1.py。
- 新房間用獨立 UTILITY_PHASE1_SALT = 217 在 placeHalls 之後、carveMaze 之前插入，不可影響 Level2Boiler.at、EMPTY（Level 64 出口）、EL3A/MACCHINA/VOID、所有出口與 20 個 POI。
- 嚴守室內 4 格淨高（h=1..4）、門口 3x2 淨空、模型座標 [0..16]、ServerState.track，並絕對不可碰 level7/*、level8/*、core/gravity/*。

在沒有完成所有單元測試與雙模式 1080p 截圖肉眼確認前，請不要跳到 Phase 2，也不要 git commit。完成 Phase 1 後用大白話向我匯報成果與截圖結果。
```

### 後續 Phase 2 / 3 / 4 的接續指令（同一個新對話內使用）

- **進 Phase 2**：
  > `Phase 1 沒問題，請按照 docs/5-樓層/007-Level2-廢棄維修通道（寫實機房擴充指南）.md 進入 Phase 2（維修班後勤與蒸汽分配三件組：MAINTENANCE_SHOP、CREW_BOOTH、STEAM_MANIFOLD_ROOM），一樣嚴守 Level 2 紅線與完整 9 步 SOP（獨立貼圖腳本 + 雙格更衣櫃同步狀態 + 測試 + Atlas + 雙模式 1080p 截圖檢查）。`

- **進 Phase 3**：
  > `Phase 2 沒問題，請按照指南進入 Phase 3（改造原本 STORAGE、MACHINES、L_ROOM 各升級為 3 種寫實變體，並為 9 種房間補齊門外 utility_room_sign 與門口細節拋光），請特別確認原本 STORAGE 翻找與 MACHINES 既有氛圍未被破壞、EMPTY 與出口標牌完好，並跑完測試與雙模式 1080p 截圖檢查。`

- **進 Phase 4**：
  > `Phase 3 沒問題，請按照指南進入 Phase 4（建立 Level2UtilityEvents 復用 Level2Sounds 分區管廊聲景、4 個克制微異常純邏輯聯動、補齊 Level2UtilityRoomsTest 全 27 種組合與不入侵驗證、做完最終全量雙模式 1080p 視覺 QA，並更新 docs/5-樓層/007-Level2-廢棄維修通道.md 與 tasks/todo.md）。`
