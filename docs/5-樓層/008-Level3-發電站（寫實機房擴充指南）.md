# Level 3：發電站（寫實機房擴充指南）

> **用途說明**：這份指南專供新的對話接手實作 **Level 3「發電站（Electrical Station）」四階段寫實空間擴充**。整體做法完全沿用 Level 4 四階段辦公室擴充已驗證過的工作流程與品質門檻（9 種機能大廳 × 3 獨立變體、雙模式 labPBR 材質、掉落物與翻譯對齊、雙模式 1080p 實機檢驗）。
>
> 主設計書基準：[008-Level3-發電站.md](008-Level3-%E7%99%BC%E9%9B%BB%E7%AB%99.md) ｜ 興趣點企劃：[008-Level3-發電站（興趣點）.md](008-Level3-%E7%99%BC%E9%9B%BB%E7%AB%99%EF%BC%88%E8%88%88%E8%B6%A3%E9%BB%9E%EF%BC%89.md)

---

## 一、開工前必讀與紅線（Hard Rules & 踩雷避坑）

開工前請務必先讀專案根目錄的 `CLAUDE.md` 與 `tasks/todo.md`，並嚴格遵守以下紅線：

1. **禁止擅自修改平行開發範圍與 Git 提交**：
   - 未經明確要求，**絕對禁止**執行 `git commit`、`git push`。
   - **絕對不要碰**同時存在於工作區的外部平行檔案：`src/main/java/dev/noclip/backrooms/level7/`、`level8/`、`core/gravity/`，以及對應測試 `level8/` 與 `gravity/` 測試。
2. **動態狀態 Map／Set 必須託管給 `ServerState.track(...)`**：
   - 任何方塊冷卻時間表或玩家狀態追蹤表，**必須**寫成 `ServerState.track(new HashMap<>())`，否則會被 `ArchitectureGuardTest` 擋下。
3. **Minecraft 26.2 模型烘焙與貼圖防呆**：
   - 所有 JSON 方塊模型（`models/block/level3/*.json`）中的每個 element `from`／`to` 座標**必須嚴格落在 `[0.0 .. 16.0]` 範圍內**，不可超出（否則會噴 `Unable to bake model: Cannot compute translucency out of bounds`）。
   - 生成貼圖時，同時寫入預設包 `src/main/resources/assets/noclip_backrooms/textures/block/level3/` 與寫實包 `src/main/resources/resourcepacks/realistic/assets/noclip_backrooms/textures/block/level3/`（`128×128` 整格建材面、`64×64` 設備道具，全部附帶 labPBR `_n.png` 與 `_s.png`）。
   - 產出後立即用 Python 掃描所有 `models/block/level3/*.json`，確認 `MISSING_TEX == []` 與 `OOB_ELEMENTS == []`。
4. **純單元測試禁止觸發 Minecraft 註冊表**：
   - 寫純數學佈局／變體計算（如 `variant(...)`、房間數量統計、`nearGap` 判斷）時，請放在純邏輯類別 `Level3Halls` 或獨立的 `Level3StationRooms`，**不要**把無啟動測試要呼叫的輔助方法放進會初始化 `BlockStateProperties` 的方塊類別（如 `Level3StationBlocks`），否則 JUnit 會丟出 `ExceptionInInitializerError`。
5. **Complementary 光影與小房間防黑坑**：
   - 棄置／故障變體（`variant == 2`）**不能**整間零光源，至少保留一盞 `DIM_STATION_LIGHT`、`CAGE_BULB` 或具 labPBR 自發光通道（`_s.png` alpha `< 255`）的儀表／緊急燈，確保開光影實測依然可辨識空間輪廓。
6. **保留既有通路與危險機制相容性**：
   - 改造 `Level3Plan` 時不得破壞既有 4 大陣營據點（`GAMMA`、`BASE`、`BNTG_STORAGE`、`BLUE_SALVATION`、`SCYLLA_COLONY`）與出口（`ELEVATOR`、`CAR`、`BASE_GAMMA_DOOR`）的隨機種子序列，請用獨立的新鹽值 `SALT` 抽新增大廳！

---

## 二、現況對照與架構接點（Level 3 Code Map）

| 檔案 | 角色與目前內容 | 擴充接點 |
|---|---|---|
| `src/main/java/dev/noclip/backrooms/level3/Level3Plan.java` | `N = 16, CELL = 6, SIZE = 96`，`PLAN = 301`。`HallKind` 現有 `GENERATOR`, `BOILER`, `ASSEMBLY`, `SANCTUM`, `CAR`, `BASE`, `BNTG_STORAGE`, `BLUE_SALVATION`, `SCYLLA_COLONY`, `GAMMA`。`placeHalls` 以 `free(i - 1, j - 1, w + 2, h + 2)` 預留大廳並保留 `GammaPlan.in(...)`。 | 擴充 `HallKind` 加入 6 種新機能大廳；在 `placeHalls` 最末段建立獨立的 `STATION_PHASE1_SALT = 317`／`STATION_PHASE2_SALT = 319` 隨機數器放置新大廳，不干擾既有據點與出口抽取。 |
| `src/main/java/dev/noclip/backrooms/level3/Level3Halls.java` | 現有 `HEIGHT = 6`，含 `Thing` enum、`Piece(Thing, dir, part)` 與 `at(seed, hall, u, v, h, x, z, gap)`；`GENERATOR`/`BOILER`/`ASSEMBLY` 目前各自只有 1 套固定佈局。 | 加入 `variant(long seed, int rx, int rz, Hall hall)` 回傳 `0..2`；可將新機能房邏輯抽成 `Level3StationRooms.java`，並在 Phase 3 將舊三大廳升級為 3 變體。 |
| `src/main/java/dev/noclip/backrooms/level3/Level3Layout.java` | 計算 `hallTile`、`nearGap(seed, hall, x, z)`（保護入口 2 格淨空）、`finish`（4 種牆飾）、`light`（電路與燈具）、`sign`（路標／熱點警告）。 | 走廊壁掛細節須判斷 `clearance >= 3` 與 `!nearGap(...)`；大廳入口門外側上方（`h == 3`）可掛 `STATION_ROOM_SIGN`。 |
| `src/main/java/dev/noclip/backrooms/level3/Level3ChunkGenerator.java` | 將 `Level3Halls.Thing` 對應為實際 `BlockState`，目前有 `FLOOR_Y`、走道 `wall(h)`、`passage(h)`、`hall(h)`、`hallWall(h)`（`h = Level3Halls.HEIGHT + 1` 為天花板）。 | 擴充地板材質分派、新方塊 `switch` 對應、`CONTROL_ROOM` 防爆觀測玻璃牆（`hallWall` 對應）與門牌放置。 |
| `src/main/java/dev/noclip/backrooms/level3/Level3Blocks.java` | 目前註冊 63 個方塊。 | 新增各階段發電站專用方塊，互動方塊實作獨立放在 `Level3StationBlocks.java`。 |
| `src/main/java/dev/noclip/backrooms/level3/Level3Sounds.java` & `Level3Events.java` | 已有 `SPARK`, `SHOCK`, `HUM`, `OVERLOAD`, `SLUDGE`, `LOCKPICK`, `GATE_OPEN`, `SHATTER`, `PARANOIA`, `ELEVATOR`, `CRACKLE`。 | Phase 4 建立 `Level3StationEvents.java` 並接入 `Level3Events` 的每玩家 tick。 |
| `src/test/.../level3/Level3LayoutTest.java` & `src/gametest/.../level3/Level3ClientTest.java` | 已有連通性、Gamma 基地、出口、鐵柵門、斷線／黑泥／過載／窺視感／聖所驅離實機測試（支援 `-Plevels=3 -Psections=halls`）。 | 新增 `Level3StationRoomsTest.java` 驗證全部大廳 × 3 變體與門前淨空；在 `Level3ClientTest` 擴充雙模式 1080p 拍照與互動斷言。 |

---

## 三、四階段詳細實施步驟

### 第一階段（Phase 1）：核心電力機房三件組＋工業門牌

目標：讓 Level 3 真正像「發電站中樞」，一次補齊調度控制、高壓變電與冷卻水泵 3 種核心空間，各 3 變體。

#### 1. 空間規劃（每個皆避開 `gap`／`nearGap`，建議尺寸 `2×2` 或 `3×2` 單元，淨高 `HEIGHT = 6`）
- **`CONTROL_ROOM`（中央調度控制室）**：
  - 地板改為深灰防靜電格柵地板（`station_control_floor`）；其中一面非主要通道的 `hallWall` 改為防爆鋼絲玻璃觀察窗（`station_wire_glass`）望向相鄰走道或相鄰發電間，牆面頂端掛工業門牌 `control`。
  - **變體 0（正常值班）**：弧形／L 型類比儀表操作台（`station_control_desk`，`left`/`mid`/`right`）、牆面綠燈發光電網監控板（`station_grid_board`，`style=0`）、旋轉操作椅、壁掛緊急電話（`station_emergency_phone`）。
  - **變體 1（過載警報）**：電網監控板轉為紅橘警示（`style=1`）、部分監視螢幕牆（`station_monitor_wall`）閃紅與桌邊備援工具。
  - **變體 2（棄置斷電）**：監控板與主台暗掉（`style=2`）、碎裂儀表貼圖與翻倒椅、僅靠一盞昏暗護網燈＋少數常亮應急紅燈提供光線。
- **`TRANSFORMER_BAY`（高壓變壓器間）**：
  - 周邊設防靜電金屬格柵地溝（`station_grate_floor`）＋黃黑高壓警戒地坪磚（`station_hazard_floor`）；入口掛 `hv` 門牌。
  - 中央擺放大型高壓變壓器主體（`station_transformer_core`，上下 2 格散熱鰭片＋油枕）與頂端陶瓷絕緣套管（`station_hv_bushing`），頭頂天花板串聯粗銅匯流排（`station_copper_busbar`），外圍包覆黃黑高壓防護鐵網圍欄（`station_hv_fence`）。
  - **變體 0（穩定供電）**：完整圍欄＋匯流排直通配電盤。
  - **變體 1（絕緣老化高危）**：局部絕緣子受損，變壓器旁地上偶爾出現 1 格既有 `LIVE_WIRE`（走位避開 `nearGap`）。
  - **變體 2（停機大修）**：一側高壓圍欄打開、地上多工具箱與檢修留白空間。
- **`PUMP_ROOM`（冷卻循環水泵房）**：
  - 地板混搭金屬排水格柵與警戒邊線；入口掛 `pump` 門牌。
  - 擺設鑄鐵離心水泵機組（`station_centrifugal_pump`）、壁掛／落地式紅色工業手輪閘閥（`station_red_valve`，支援 `OPEN`/`RUNNING` 切換）、工業壓力表盤（`station_pressure_gauge`），上方懸掛 `SLUDGE_PIPE`／水管串聯。
  - **變體 0（正常循環）**：雙泵並聯運轉＋壓力表指針穩定。
  - **變體 1（黑泥滲漏）**：右側管線滲出少量既有 `SLUDGE_PUDDLE`（限靠牆角，不可堵門）。
  - **變體 2（排空檢修）**：主泵斷水檢修、閘閥關閉，保留昏黃應急光源。

#### 2. 本階段新增方塊清單（共 16 個，全數註冊在 `Level3Blocks.java`）
- 建築表面（`128×128`）：`station_control_floor`、`station_grate_floor`、`station_hazard_floor`、`station_wire_glass`（透光防爆絲玻璃 `TransparentBlock`＋`noOcclusion()`）
- 控制室道具（`64×64`）：`station_control_desk`（`FACING`+`SHAPE`）、`station_grid_board`（`FACING`+`PART`+`STYLE` 0..2，具柔和發光）、`station_monitor_wall`（`FACING`+`STYLE`）、`station_emergency_phone`（`FACING`，右鍵播出電流雜訊與位置線索）
- 變壓器與泵房道具（`64×64`）：`station_transformer_core`（`FACING`+`UPPER`）、`station_hv_bushing`（絕緣子頂座）、`station_copper_busbar`（`AXIS` 吊頂銅排）、`station_hv_fence`（高壓鐵絲網牆柵）、`station_centrifugal_pump`（`FACING`+`SHAPE`）、`station_pressure_gauge`（`FACING`）、`station_red_valve`（`FACING`+`OPEN`，右鍵切換閥門開關）、`station_room_sign`（`FACING`+`SIGN_KIND`，首波支援 `control`/`hv`/`pump`/`gen`/`boiler`/`assembly`）

#### 3. Phase 1 驗收門檻
- 完成 `tools/make_level3_station_phase1.py`（預設＋寫實包 labPBR）→ `MISSING_TEX: []`、`OOB_ELEMENTS: []` → 重跑 `make_level_block_drops.py` → 補齊 `en_us.json`／`zh_tw.json` → 跑 `-Plevels=atlas -PwriteAtlas`。
- 新增 `Level3StationRoomsTest.java` 驗證 3 種新房 × 3 變體全部生成且 `nearGap` 永遠淨空。
- 擴充 `Level3ClientTest.java` 加入 3 間房攝影機取景（`pickControlCamera`、`pickTransformerCamera`、`pickPumpCamera`）與互動測試（控制桌／電網板／紅閘閥／緊急電話），分別通過 `-Plevels=3 -Psections=halls -Pfullres` 與 `-Pshaders`，並實際檢視全部 1080p 截圖無穿模或過暗。

---

### 第二階段（Phase 2）：後勤技師三件組

目標：補上人味與後勤維持感，讓探索過程有工具間、更衣櫃與備援電池室可以搜括與互動。

#### 1. 空間規劃（各 3 變體）
- **`WORKSHOP`（機電維修工坊）**：`2×2`，入口掛 `workshop` 門牌。
  - 重型鋼製工作長桌（`station_workbench`，`FACING`+`SHAPE`）、洞洞板掛牆工具架（`station_pegboard_wall`）、多層鋼製工業零件架（`station_parts_rack`，`FACING`+`UPPER`+`STYLE` 0..2）、大型木製電纜捲軸（`station_cable_spool`），角落配橡膠絕緣地墊（`station_rubber_mat`）。
  - **變體差異**：整齊技師班版（可右鍵洞洞板／零件架讀維修備忘）／檢修半途桌面零件散落＋倒地捲軸版／斷電半封鎖備料庫版。
- **`LOCKER_ROOM`（值班技師更衣／休息室）**：`2×2`，入口掛 `lockers` 門牌。
  - 雙層連動鐵製更衣櫃（`station_locker`，`FACING`+`UPPER`+`OPEN`，右鍵上下櫃門同步開關）、中間長條木板凳（`station_locker_bench`）、安全帽掛架（`station_hardhat_rack`）、工業不鏽鋼深水槽（`station_utility_sink`，`RUNNING` 切換）、牆上打卡鐘（`station_timeclock`）與工安布告牌（`station_safety_board`）。
  - **變體差異**：整齊換班室／部分鐵櫃敞開＋工安警告板／漏水潮濕棄置更衣室。
- **`BATTERY_ROOM`（緊急備用電池室）**：`2×2`，入口掛 `battery` 門牌。
  - 耐酸防滑磁磚地坪（`station_acid_tile`）、多層鉛酸蓄電池陣列架（`station_battery_rack`，`FACING`+`UPPER`+`STYLE` 0=綠燈滿電 / 1=橘燈警告 / 2=空架）、牆面工業強力排風扇（`station_exhaust_fan`）、直流總配電箱（`station_dc_panel`，右鍵讀出備援剩餘時數 `9999+ hr` 或負數異常）。
  - **變體差異**：綠燈常備滿電／局部膨脹微滲漏告警／只剩空鐵架的被拆空備電室。

#### 2. 本階段新增方塊清單（共 15 個）
- 建築表面：`station_acid_tile`、`station_rubber_mat`
- 工坊與更衣室：`station_workbench`、`station_pegboard_wall`、`station_parts_rack`、`station_cable_spool`、`station_locker`、`station_locker_bench`、`station_hardhat_rack`、`station_utility_sink`、`station_timeclock`、`station_safety_board`
- 電池室：`station_battery_rack`、`station_dc_panel`、`station_exhaust_fan`（並於 `station_room_sign` 補齊 `workshop`、`lockers`、`battery`）

#### 3. Phase 2 驗收門檻
- 同 Phase 1 流程：`make_level3_station_phase2.py` → `MISSING_TEX: []`/`OOB_ELEMENTS: []` → `make_level_block_drops.py` → 翻譯 → `-Plevels=atlas -PwriteAtlas` → `Level3StationRoomsTest`（擴至 6 新房 × 3 變體）→ `Level3ClientTest` 雙模式 1080p 拍照與右鍵互動（`LOCKER` 上下連動、`UTILITY_SINK`、`TIMECLOCK`、`DC_PANEL`）。

---

### 第三階段（Phase 3）：舊三大廳 3 變體升級 ＋ 走廊工業細節

目標：徹底消除原本 `GENERATOR`／`BOILER`／`ASSEMBLY` 千篇一律的審美疲勞，並強化一般迷宮走道的視覺辨識度。

#### 1. 升級 `Level3Halls.java` 三大舊大廳（各 3 變體，必須維持既有危險測試通過）
- **`GENERATOR`（發電機房 × 3）**：
  - 變體 0：**雙機並聯運轉版**（兩座對稱發電機＋中線銅匯流排／電纜托盤＋兩排完整開關櫃）。
  - 變體 1：**單機大修版**（主發電機＋周邊高壓警示圍欄、工坊工作長桌、大型電纜捲軸，保留少許接地檢查感）。
  - 變體 2：**過載異常殘骸版**（單座核心發電機＋斷裂外露的 `LIVE_WIRE`、閃爍/損壞燈具、地面工業零件散落）。
- **`BOILER`（鍋爐房 × 3）**：
  - 變體 0：**雙爐高壓蒸汽版**（雙鍋爐對角＋對稱壓力表／紅色閘閥＋完整黑泥頂管）。
  - 變體 1：**黑泥管滲漏版**（角落大面積安全可控的 `SLUDGE` 積聚與滴水表現＋黃黑警戒磚圍邊）。
  - 變體 2：**停爐檢修版**（搭配鐵梯／檢修工作長桌／開關手輪＋昏暗護網燈）。
- **`ASSEMBLY`（組裝工廠 × 3）**：
  - 變體 0：**滿載運轉輸送線**（既有 3 排運作輸送帶＋零件箱＋沖壓機＋吊鉤）。
  - 變體 1：**卡料停線異常版**（中段輸送帶中斷堆放多層 `PARTS_CRATE`＋地面檢修滾輪與警示燈）。
  - 變體 2：**空線廢棄廠房**（輸送帶空置＋天花板斷垂 `HOIST_CHAIN`／`HOIST_HOOK` 與少許斷線）。

#### 2. 走廊與牆面工業細節（新增 5 個壁掛方塊，**嚴格限 `clearance >= 3` 且 `!nearGap` 的實牆壁面**，避免窄/矮走道卡頭）
- `station_estop_button`（紅色急停蘑菇鈕：右鍵觸發短促繼電器點擊聲與附近提示）
- `station_extinguisher`（壁掛紅色二氧化碳滅火器）
- `station_convex_mirror`（轉角廣角防撞凸面鏡：細緻高反射 labPBR `_s` 材質）
- `station_breaker_cabinet`（附拉門式牆面配電盤）
- `station_warning_beacon`（走廊高壓橘紅警示閃燈，小亮度 `lightLevel = 4`，不影響既有熱點暗度）

#### 3. 既有文件 Batch 4 可選整合（若希望順手做完）
- 可依 [008-Level3-發電站.md](008-Level3-%E7%99%BC%E9%9B%BB%E7%AB%99.md) 與 [008-Level3-發電站（興趣點）.md](008-Level3-%E7%99%BC%E9%9B%BB%E7%AB%99%EF%BC%88%E8%88%88%E8%B6%A3%E9%BB%9E%EF%BC%89.md) 在鐵柵後方偶爾放置殘破機件／標語牆、紫化大理石局部殘跡、或於工作台／控制桌放入可閱讀日誌（維持迷宮本體不擋路、不毀壞舊 POI 測試）。

#### 4. Phase 3 驗收門檻
- 跑過既有全套 `Level3LayoutTest` 與 `Level3ClientTest` 的舊有段落（`passages`、`halls`、`hazards`、`paranoia`、`exits`），確認發電機過載、黑泥燙傷、斷線觸電、鐵柵門撬鎖全部 100% 相容。
- 雙模式 1080p 截圖檢驗確認 3 種舊大廳新變體與走廊壁掛物件在寬走道正常呈現、窄／矮走道完全不被誤放卡死。

---

### 第四階段（Phase 4）：分區工業聲景、微異常聯動與全量雙模式 QA

目標：把各空間的聲音、環境互動與心理詭異感串起來，做法完全對標 Level 4 Phase 4。

#### 1. 新建 `Level3StationEvents.java`（並由 `Level3Events` 呼叫）
- 所有狀態與冷卻 `Map` 一律使用 `ServerState.track(new HashMap<>())`，僅在玩家非創造／非旁觀模式、且不在 `GAMMA`／`SANCTUM` 安全區時觸發，設全域玩家冷卻（120～180 秒最多一次）。
- **分區工業聲景（低頻環境音）**：
  - 在 `TRANSFORMER_BAY` 聽到更厚重的低頻 60Hz 變壓器嗡鳴（調整 `Level3Sounds.HUM` 音量與較低 `pitch`）。
  - 在 `PUMP_ROOM` 聽到間歇性的管線水壓滴水／低沉震動。
  - 在 `CONTROL_ROOM` 聽到牆邊偶發的繼電器輕響（`Level3Sounds.CRACKLE` / `UI_BUTTON_CLICK`）。
- **四種克制型工業微異常**（各抽成可單元／實機呼叫的 `static BlockPos try*(...)`）：
  1. `tryControlNeedleSpike`：玩家背對控制桌或監控板時，低機率觸發短促負載警訊與警示文字（隨即歸零）。
  2. `tryPhantomValveRelease`：在無人水泵房時，身旁關著的 `station_red_valve` 自己轉響開氣一聲。
  3. `tryPhantomLockerDoor`：在更衣室背後無人角落，一扇關著的 `station_locker`（上下兩格連動）自己啪嗒微開。
  4. `tryTimeclockPunch`：經過牆上 `station_timeclock` 附近時，無人在場卻自動響起一聲清脆「咔嚓」打卡聲。

#### 2. 跨空間互動升級
- **`station_grid_board` & `station_emergency_phone`**：右鍵能讀取本區實際大廳數量，並有線索指向最近 M.E.G. `BASE`／`GAMMA` 或 `SANCTUM` 的羅盤方位與距離。
- **`station_safety_board`**：動態顯示「本電氣區無事故天數：錯誤（負數）」與實際偵測到的附近大廳摘要。
- **`station_timeclock`**：重複點擊第二次印出異常班表時刻（如永遠定格的夜班時間），偶爾伴隨極輕微理智檢定（設冷卻上限）。

#### 3. Phase 4 最終 QA 門檻
- `Level3StationRoomsTest` 擴大驗證 **所有 9 種機能大廳（6 新＋3 舊改造）× 3 變體 = 27 種組合**、純邏輯輔助函式與入口淨空。
- `Level3ClientTest` 對全部 6 間新房＋3 間舊房都補齊雙模式（原版＋Complementary 光影 + labPBR）1080p 截圖，實際透過 `read_file` 檢視確認零烘焙警告、零貼圖錯誤、零畫面死黑。
- 更新 [008-Level3-發電站.md](008-Level3-%E7%99%BC%E9%9B%BB%E7%AB%99.md) 與 `tasks/todo.md`。

---

## 四、每階段通用標準作業程序（SOP 速查表）

每做一個階段都按這 9 步依序走完，不要跳步：

1. **改 Java 方塊與空間程式碼**（`Level3StationBlocks.java`、`Level3Blocks.java`、`Level3Plan.java`、`Level3Halls.java`／`Level3StationRooms.java`、`Level3ChunkGenerator.java`、`Level3Layout.java`）。
2. **撰寫並執行貼圖／模型腳本**：
   ```powershell
   & "$env:USERPROFILE\miniconda3\python.exe" tools/make_level3_station_phase1.py
   ```
3. **驗證模型零缺圖、零超界 `[0..16]`**：
   ```powershell
   py -I -c "import json, pathlib; root=pathlib.Path('src/main/resources/assets/noclip_backrooms'); tex=root/'textures/block/level3'; print('MISSING:', [(p.name,v) for p in (root/'models/block/level3').glob('*.json') for v in json.loads(p.read_text(encoding='utf-8')).get('textures',{}).values() if v.startswith('noclip_backrooms:block/level3/') and not (tex/(v.split('/')[-1]+'.png')).exists()]); print('OOB:', [(p.name,arr) for p in (root/'models/block/level3').glob('*.json') for el in json.loads(p.read_text(encoding='utf-8')).get('elements',[]) for arr in (el.get('from',[]),el.get('to',[])) if any(c<0 or c>16 for c in arr)])"
   ```
4. **產生掉落物戰利品表與補齊雙語翻譯**：
   ```powershell
   py -I tools/make_level_block_drops.py
   ```
   並更新 `src/main/resources/assets/noclip_backrooms/lang/en_us.json` 與 `zh_tw.json`。
5. **重建材質圖集**（有新增方塊／貼圖的階段必跑）：
   ```powershell
   .\gradlew.bat runClientGameTest -Plevels=atlas -PwriteAtlas --no-daemon
   ```
6. **執行單元測試**（先確認所有新房 × 變體與架構守衛通過）：
   ```powershell
   .\gradlew.bat test --tests "dev.noclip.backrooms.level3.*" --tests "dev.noclip.backrooms.ArchitectureGuardTest" --tests "dev.noclip.backrooms.core.LevelBlocksTest" --no-daemon
   ```
7. **原版 1080p 實機檢驗＋日誌檢查＋看圖**：
   ```powershell
   .\gradlew.bat runClientGameTest -Plevels=3 "-Psections=halls,passages" -Pfullres --no-daemon
   ```
   檢查 `build/run/clientGameTest/logs/latest.log` 無 `Unable to bake`／`Missing texture`，把 `build/run/clientGameTest/screenshots/*.png` 複製到 scratch 後親眼看圖修正瑕疵再進下一步。
8. **Complementary 光影 + labPBR 1080p 實機檢驗＋看圖**：
   ```powershell
   .\gradlew.bat runClientGameTest -Plevels=3 -Psections=halls -Pfullres -Pshaders --no-daemon
   ```
   檢查光影下自發光、金屬／法線高光、與暗處可見度。
9. **更新文件與最終驗證**：更新 `docs/5-樓層/008-Level3-發電站.md`、`tasks/todo.md`，最後跑一次範圍測試與 `.\gradlew.bat build --no-daemon`（若當下無外部平行編譯干擾應全部綠燈）。

---

## 五、直接複製貼給新對話的開場指令範本

你只要把對應階段的這段文字直接複製貼到新對話即可開始：

### 啟動第一階段用
> 請先閱讀 `CLAUDE.md`、`tasks/todo.md`、`docs/5-樓層/008-Level3-發電站.md` 以及 `docs/5-樓層/008-Level3-發電站（寫實機房擴充指南）.md`。
> 我們現在要開始進行 **Level 3 寫實機房擴充第一階段**（`CONTROL_ROOM`、`TRANSFORMER_BAY`、`PUMP_ROOM` 各 3 種變體＋工業門牌），請先閱讀指南中的紅線與架構接點，確認所有實作步驟、資產清單、掉落物規則與雙模式 1080p QA 流程後開始規劃並執行第一階段。注意不要碰 `level7/*`、`level8/*`、`core/gravity/*`，也不要 `git commit` 或 `push`。

### 啟動第二／三／四階段用（將 N 改為二、三或四）
> 請先閱讀 `CLAUDE.md`、`tasks/todo.md` 與 `docs/5-樓層/008-Level3-發電站（寫實機房擴充指南）.md`。
> Level 3 前一階段已完成，現在要繼續進行 **第 N 階段**。請依指南規範完成程式碼、貼圖與 labPBR 材質、掉落物表、雙語翻譯、atlas（若有新增方塊）、單元測試與原版＋光影雙模式 1080p 實機截圖目視檢查。不要碰 `level7/*`、`level8/*`、`core/gravity/*`，也不要 `git commit` 或 `push`。
