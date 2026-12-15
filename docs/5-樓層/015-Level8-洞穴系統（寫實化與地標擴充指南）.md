# Level 8 洞穴系統（Cave System）— 寫實化與地標擴充指南

> **用途**：這份文件是一份「可直接交給全新對話執行」的 Level 8 寫實化與層級內容升級施工書。
> **為什麼需要這份升級？** 目前 Level 8 的系統骨架與機制已經很完整（384 格高五分帶、六方向重力、會洗牌的迷途洞穴、3,406 格第九大道與會褪色的道標、會生活補貨的 NPC 聚落，以及已接上的菌蛛／焦油之手／微光嚮導／無眼魚／巨臂林地與新莫維勒窟生態實體），但「畫面寫實度」與「離開大道後的探險變化」仍有明顯落差：
> - **全層目前只有 8 顆專屬方塊**（`l8_limestone`、`l8_mudstone`、`l8_frost_rock`、`l8_rubble`、`l8_spike`、`l8_waymark`、`l8_cot`、`l8_xenon_marble`＋`l8_still_water`），三大聚落、奇觀與危險地標大多還在用原版鐵磚、去皮杉木、製圖台、煉藥鍋、羊毛、混凝土、陶瓦與地獄疙瘩塊暫代；
> - **三大聚落共用同一個 `15×11×7` 鋼骨長方盒**，連天然洞營地「營火社群」也被關在同款矩形盒內；
> - **離開第九大道後**，一般洞穴只有 3 種剖面（潛水管、滲流峽谷、斷層室），企劃原本規劃好的「石釘林、超窄坑道、垂直攀岩道、碎石滑坡」與「散佈舊據點／斷木橋／小寒潭／次級小蛛巢」尚未補齊；
> - **目前完全沒有 `sounds/level8/` 專屬 CC0 音效**（全由原版劫掠獸／地獄幽靈／深板岩暫代），且 Complementary Unbound 光影下 `l8_waymark` 道標幾乎全黑。
>
> 本企劃分 **4 個階段** 完成：**Phase 1（三大聚落空間重塑 ＋ 家具／物品全面去原版化）→ Phase 2（奇觀與危險地標材質去原版化 ＋ 立體物件升級）→ Phase 3（補齊 4 種大道外洞穴地形 ＋ 散佈隨機小地標變體）→ Phase 4（光影道標修復 ＋ 專屬 CC0 洞穴聲景 ＋ 探洞細節補漏 ＋ 全量雙模式 QA）**。

---

## 一、開工前必讀與紅線（新對話第一步先檢查）

在動任何程式碼或貼圖之前，請先完整閱讀：
1. [CLAUDE.md](../../CLAUDE.md) 與 [tasks/todo.md](../../tasks/todo.md)
2. Level 8 主設計書：[docs/5-樓層/015-Level8-洞穴系統.md](./015-Level8-洞穴系統.md)
3. Level 8 結構與地標清單：[docs/5-樓層/015-Level8-洞穴系統（結構與地標）.md](./015-Level8-洞穴系統（結構與地標）.md)
4. 施工格式參考（前人已完成範本）：[007-Level2-廢棄維修通道（寫實機房擴充指南）.md](./007-Level2-廢棄維修通道（寫實機房擴充指南）.md)、[008-Level3-發電站（寫實機房擴充指南）.md](./008-Level3-發電站（寫實機房擴充指南）.md)

### 絕對不能踩的專案與 Level 8 專屬紅線

| 紅線項目 | 具體規定與 Level 8 專屬原因 |
| :--- | :--- |
| **不動無關檔案與未完成模組** | 絕對不要碰 `level7/*`、`level9/*`、`level10/*` 等其他樓層實作，也不要擅自 `git commit` / `git push`。只有抽出或共用必要元件到 `core/` 且測試要求同步檢查時才可依規範小改。 |
| **ID 前綴強制 `l8_`** | `Level8RichnessGuardTest.everyLevel8IdHasThePrefix()` 會掃描整個 `dev.noclip.backrooms.level8` 套件：所有新註冊的方塊與物品 ID 一律必須以 `l8_` 開頭，不可漏掉。 |
| **單元測試不觸及註冊表（Plan Stand-In 機制）** | `Level8ChunkGenerator.blockAt`、`Level8Outpost`、`Level8Landmarks`、`Level8SideCaves`、`Level8Jungle` 目前在規劃階段使用原版暫代方塊（讓純 JUnit 測試可在不初始化遊戲方塊註冊表的情況下檢查），並在寫入世界時由 **`Level8ChunkGenerator.placed(BlockState, int)`** 換成真正的 `l8_` 方塊（注意：`fillFromNoise`、`getBaseColumn` 與 **`Level8Shuffle` 洗牌改寫** 都有呼叫 `placed`！）。<br>新增大量 `l8_` 方塊時，務必維持 `Level8LayoutTest`、`Level8OutpostTest`、`Level8SideCavesTest`、`Level8LandmarksTest`、`Level8RichnessGuardTest` 不依賴未啟動的註冊表（可用明確且獨立的規劃表／`Palette`／位置感知的 `placed(plan, x, y, z)` 映射處理，並確認 **`Level8Shuffle` 一樣有套用轉換**）。 |
| **雙套貼圖 + labPBR + 模型邊界** | 所有新增方塊必須同時具備：<br>1. **基礎包（base）**：`src/main/resources/assets/noclip_backrooms/textures/block/level8/`<br>2. **寫實包（realistic）**：`src/main/resources/resourcepacks/realistic/assets/noclip_backrooms/textures/block/level8/`（含 `_n.png` 法線與 `_s.png` 高光／粗糙度／自發光）。<br>尺寸：**整格平面方塊 `128x128`、道具方塊與物品 `64x64`**。方塊模型 JSON 的 `elements[].from/to` 絕對必須落在 `[0, 16]`；大型／多格家具使用 `props/MultiPartPropBlock`、`props/BigPropBlock` 與對應 `PropShapes` 碰撞箱，並在 `tools/make_level_block_drops.py` 補上掉落物規則（可帶走家具列入 `KEEP`），同步維護 `en_us.json` 與 `zh_tw.json`。 |
| **貼圖腳本分期獨立** | 保留既有的 `tools/make_level8_b07_assets.py`、`tools/make_level8_b09_waymark.py`、`tools/make_level8_b12_outpost.py` 不被隨意破壞。本企劃新美術一律放進獨立階段腳本（`tools/make_level8_upgrade_p1.py` ～ `p4.py`），每次執行後重跑 `py -I tools/resize_realistic.py` 與 `py -I tools/make_level_block_drops.py`。 |
| **絕對保留六方向重力與接縫不變性** | 1. 任何新增互動、方塊擺放、掉落、攀爬或洞型，都必須考慮「在牆上或洞頂重力區時是否正常」，且 Phase 3／Phase 4 必跑 `-Plevels=gravity`。<br>2. 迷途洞穴改寫絕對不可破壞洞外圍 **`SEAM = 3` 格接口**（`Level8Caves.BODY = 13, SEAM = 3`），隧道接縫必須兩邊完美對齊；**第九大道（`Level8Avenue`）、三大聚落（`Level8Outpost`）、大道旁固定地標（`Level8Landmarks`／`Level8Jungle`／`Level8SideCaves`）與第一個洞**永遠重力朝下（羅特尼斯洞頂局部弱重力pocket除外）且永不洗牌。 |
| **絕對保留已實作的實體生態連動** | Level 8 已接好大量實體生成與事件掛鉤（`Level8Spiders` 蛛群／菌蛛／象形蠍、`Level8Danger` 焦油之手、`Level8Relics` 微光嚮導、`Level8StreamLife` 無眼魚／洞穴蝦／蠑螈、`Level8Movile` 飛蛾幼蟲／受眷鳥、`Level8Woodland` 迷彩爬行者／灌籃崽／旱蝦、`Level8Happenings` 與 `CaveArachnidSwarm`）。翻新聚落與地標時**不可打斷這些生成點、標籤（`l8.spider_glyph` 等）、水道與落腳空間**。 |
| **ServerState 追蹤與單一 Tick 入口** | 所有可變伺服器狀態（泡澡／加熱冷卻、鬆動浮空巨石倒數、NPC 閒聊冷卻、次級蛛巢拍照記錄等）一律使用 `ServerState.track(...)`；絕對不可新增第二個 `END_SERVER_TICK`，所有每 tick 邏輯統一由 `Level8Events` 調度。 |
| **守門測試與架構邊界** | 必須維持 `Level8RichnessGuardTest` 全綠（洞穴每 `16×16` 取樣高低標準差 `> 1.5` 且 `≥ 2` 種地面特徵；房間 `≥ 6` 相異方塊、`≥ 3` 組多格物件、低中高三層皆有物、無懸空）以及 `ArchitectureGuardTest`（`level8` 不可 import 其他 `level*`）。 |
| **Atlas 與開光影截圖規範** | 每次新增或修改貼圖，必跑 `./gradlew test -Plevels=atlas -PwriteAtlas` 檢查單層圖集大小與跨層借圖；跑 `-Plevels=8 -Pshaders` 截圖前務必確認等足區塊載入（沿用 `shootPlace` 的 Iris 等候機制），避免拍到天空漏光。 |

---

## 二、Level 8 現況架構對照與升級接點

| 模組 / 檔案 | 現況與關鍵識別字 | 本企劃升級方向 |
| :--- | :--- | :--- |
| **方塊總表**<br>`Level8Blocks.java` | 現僅註冊 8 顆方塊（`LIMESTONE`, `MUDSTONE`, `FROST_ROCK`, `RUBBLE`, `SPIKE`, `WAYMARK`, `COT`, `XENON_MARBLE`）＋ `STILL_WATER`。 | Phase 1～3 依序擴充聚落家具、帳篷、奇觀與洞穴特殊材質方塊（全數 `l8_` 前綴）。 |
| **物品表**<br>`Level8Items.java` | `CAVING_SUIT`（`l8_caving_suit`）、`HOT_SOUP`（`l8_hot_soup`）、`KAZOO`（`l8_kazoo`），註解明確記錄目前皆借用原版皮革衣／蘑菇湯／山羊角外觀。 | Phase 1 為 3 項補上專屬 64px 貼圖／模型，並補入屍體背包缺失的便攜發熱器 `l8_pocket_heater`。 |
| **三大聚落**<br>`Level8Outpost.java` | `NEST`（空巢）、`HAMMOTZ`（哈莫茲）、`BONFIRE`（營火社群）共用固定 `Hall` 框體（`15×11×7` 鋼柱矩形盒），內部全為去皮杉木、鐵磚、木桶、釀造台、煉藥鍋、製圖台。 | Phase 1 將三者結構分流：空巢分區化、哈莫茲改成岩洞營地、營火社群拆掉方盒改進天然洞廳；全面替換為 `l8_` 寫實家具並保留 `OutpostDoorBlock`、床位與 `NPC` 路徑可達性。 |
| **大道固定地標**<br>`Level8Landmarks.java` | `FACE`（#10 人臉室）、`INSTRUMENTS`（#16 石頭樂器洞）、`PATH`（#12 多維之路）、`corpses()`（#11 整齊屍體）。 | Phase 2 升級石頭樂器浮雕方塊、人臉岩塊立體浮雕、以及多維之路溪床泥岩與細節。 |
| **側洞地標與出口**<br>`Level8SideCaves.java` | 含 `BARRENS`, `MINE`, `CORDON`, `SPIDERS`, `TAR`, `MOVILE`, `WOODLAND`, `TOWN`, `CHURCH`, `HIVE`, `CAMP4`, `POOL`, `OLD_CAMP`, `ROAD` 及 4 個出口凹室；大量使用原版羊毛／混凝土／陶瓦／方解石。 | Phase 1 先替換 `BARRENS`／`CAMP4`／`OLD_CAMP` 的羊毛帳篷；Phase 2 替換全部地標的原版方塊為專屬 `l8_` 材質與立體物件，並豐富小鎮屋內與教堂細節。 |
| **羅特尼斯與神廟**<br>`Level8Jungle.java` | `ROTNIS_JUNGLE` + `Level8Temple`，註解寫明洞頂弱重力未做（僅蝙蝠倒掛）。 | Phase 4 補進安全的洞頂局部弱重力區，維持神廟、蘑菇林與往 Level 2 通風管完整可爬。 |
| **洞穴網路**<br>`Level8Caves.java` | `CELL = 32, BODY = 13, SEAM = 3`；`Type` 只有 `ROCK, TUBE, VADOSE, BREAKDOWN`；`open()` 依兩側重力避開豎井與相反重力。 | Phase 3 擴充迷途洞地形 profile，補齊 `#04 石釘林`、`#05 超窄坑道`、`#06 垂直攀岩（含 l8_climb_hold）`、`#07 碎石滑坡`，並在遠離 `SEAM` 的洞內加入散佈隨機小地標。 |
| **區塊生成與轉換**<br>`Level8ChunkGenerator.java` | `blockAt(seed, x, y, z)` 生成規劃方塊，`placed(plan, y)` 轉成 `l8_`；入口歡迎標牌用 `DARK_OAK_PLANKS`＋隱形光；肉質邊界用 `NETHER_WART_BLOCK`。 | Phase 1 替換歡迎標牌為 `l8_welcome_sign`；Phase 2 替換 `flesh()` 與 `SILT`；同步確保 `placed()` 與 `Level8Shuffle` 完全一致。 |
| **道標與微事件**<br>`Level8WaymarkBlock.java`<br>`Level8Happenings.java` | `WAYMARK` 在 Complementary 光影下難看清；`Happenings` 仍全用原版音效，無 `sounds/level8/`；`CO2` 未熄火把、`BREAKDOWN` 浮空石未崩落。 | Phase 4 修復光影道標、導入專屬 CC0 `Level8Sounds`、實作熄火把／崩落浮空石／翻轉防秒殺與聚落活人細節。 |
| **Gametest 驗收**<br>`Level8ClientTest.java`<br>`Level8CavesClientTest.java` | 支援 `-Plevels=8` 與 `-Psections=...`（及 `-Plevels=gravity`），並包含 `shootPlace` 光影等待與雙模式截圖機制。 | 每階段新增對應 `section`（如 `upgrade_p1`～`upgrade_p4`），跑完原版＋光影 1080p 截圖目檢。 |

---

## 三、四階段詳細實施步驟

---

### Phase 1：三大聚落空間重塑 ＋ 聚落／營地家具與物品全面去原版化

**目標**：先解決最明顯的視覺落差——拆掉三大聚落同一個「鋼骨方盒」模板，讓空巢像前線作戰與檢疫基地、哈莫茲像洞穴探險營、營火社群回到天然岩洞大廳；同時替換所有聚落與營地裡的原版木頭／羊毛帳篷／木桶／釀造台／製圖台，並把玩家拿在手上的 3 個專屬物品＋缺失的發熱器全部補齊專屬外觀。

#### 1.1 三大聚落空間結構重塑（`Level8Outpost.java`）
> **必守不變性**：三個聚落必須維持「大道北牆進入＋重力永遠朝下＋不與通道／道標相撞＋`OutpostDoorBlock` 與 `Level8Camp` 居民站位／床位／補給可達」。

1. **M.E.G.「空巢」前哨站（#13）— 分區化前線指揮與醫療哨**
   - 把原本空曠單室改造成「有隔間與功能分區」的前哨站（仍與大道相接，確保從走道到後牆 `OutpostDoorBlock` 路徑 100% 暢通）：
     - **前段檢疫與接待區**：鋼骨門框、防爆工作燈、戰術接待台與佈告牆（掛蛛巢符號照片提醒）；
     - **中段作戰測繪與通訊區**：多格戰術地圖桌（`l8_map_table`）、軍用無線電桌（`l8_radio_desk`）；
     - **西側醫療隔離小間**：用鋼柵／半牆隔開，擺放 `l8_cot` 行軍床、醫療用品架與暖爐；
     - **東側後勤架與後牆總部門**：堆疊物資箱、燃料桶與正中通往 M.E.G. 總部的 `OutpostDoorBlock`。

2. **哈莫茲主基地（#14）— 洞穴探險與「憑空產物資」實驗基地**
   - 外殼改為「人工鋼架僅支撐出入口與頂部、內壁保留半天然岩壁嵌入感」，消除純方盒感：
     - **領隊桌與探勘看板區**：放領隊桌與洞穴路線草圖；
     - **裁縫工坊角**：縫紉工作桌、橘色防水布捲、吊掛好的備用岩洞工作服；
     - **神祕實驗台與廚房區**：專屬 `l8_lab_bench` 實驗試管儀器檯（保留每 5 分鐘產食物庫存機制）、大型 `l8_soup_cauldron` 湯鍋與排煙導管；
     - **牆面細節**：補掛維多利亞時代創辦人老照片相框 `l8_founder_frame`（右鍵可讀簡短介紹）與探洞繩索／安全帽 `l8_gear_rack`。

3. **營火社群（#15）— 拆掉鋼骨方盒！改建天然地下洞廳營地**
   - **徹底拔掉營火社群的矩形鋼骨盒與平頂**！改為凹凸不平的天然石灰岩洞廳（保留門口防誤入隧道封鎖與走道平接，洞高錯落 6～9 格，地面鋪起伏岩層、碎石與局部擋風木板地墊）：
     - **中央石砌大營火＋鐵架湯鍋**（保留 `FIRES` 隨食物庫存多寡亮／熄的視覺變化，搭配懸吊鍋具）；
     - **天然營地配置**：周圍斜搭布質帳篷（`l8_tent_canvas`＋`l8_tent_frame`）、晾魚與儲水木桶區、**可實際互動的熱水木澡盆 `l8_hot_bath_tub`**（交水取得洗熱水澡資格後，站進去或右鍵木盆會有蒸氣粒子＋洗去寒冷值演出）；
     - **卡拉角落**：保留卡拉的小地毯、玩具木塊／筆記角落，完整保留卡拉尋母與離營／歸來劇情測試。

#### 1.2 Phase 1 新增方塊與物件清單（約 16 顆 `l8_` 方塊＋ 4 樣 `l8_` 物品）
- **通用建材與營地帳篷套件**（同時回頭替換 `BARRENS` 貧瘠區、`CAMP4` 四號營地、`OLD_CAMP` 舊據點的「原版柵欄＋羊毛頂」）：
  - `l8_outpost_floor`（耐磨鋼板防滑地板，含法線溝槽，取代原版平滑石）
  - `l8_steel_strut`（鏽蝕工業工字鋼柱，取代原版鐵磚）
  - `l8_work_lamp`（工業防爆工作吊燈／壁燈，含亮／滅狀態＋labPBR 自發光燈芯）
  - `l8_tent_canvas` / `l8_tent_canvas_dirty`（防潮帆布帳篷斜頂／側簾，有乾淨橘綠款與破舊汙泥款）
  - `l8_tent_frame`（鋁／木交叉營柱與拉繩底座）
  - `l8_tattered_sheet`（貧瘠區專用的骯髒懸掛床單／簾布）
  - `l8_crate_stack`（M.E.G.／哈莫茲編號補給木箱／膠箱，取代部分原版木桶）
- **三大聚落與入口專屬道具方塊**（全部 `64px` 貼圖＋`[0..16]` 精細方塊模型，大件依規定拆 `BigPropBlock`／`MultiPartPropBlock`）：
  - `l8_welcome_sign`（入口水池北岸的大型 M.E.G. 螢光黃綠歡迎看板，取代原本的深橡木板＋隱形光，確保在光影下也能微發光讀字）
  - `l8_radio_desk`（桌面式短波無線電與話筒架，取代原版木桶＋音符盒）
  - `l8_map_table`（帶洞穴等高線藍圖與標記旗的長形戰術地圖桌，取代製圖台）
  - `l8_lab_bench`（擺放燒瓶、試管架與神祕生成樣本罐的哈莫茲實驗桌，取代釀造台）
  - `l8_soup_cauldron`（架在石灶／鐵架上的熱湯大鍋，取代原版煉藥鍋）
  - `l8_hot_bath_tub`（寬口熱水木澡盆，含木箍法線與熱水視面，取代僅聊天欄文字的「憑空洗澡」）
  - `l8_gear_rack`（掛著安全帽、攀岩繩捲與鎬的裝備架）
  - `l8_founder_frame`（掛牆的復古黑白維多利亞洞穴學家相框）
- **專屬物品美術（`Level8Items.java`）**：
  - 為 **`l8_caving_suit`**、**`l8_hot_soup`**、**`l8_kazoo`** 繪製專屬 64px 物品圖（`l8_caving_suit` 並配獨立橘色反光條工作服護甲貼圖，不再沿用染料皮革）；
  - 新增 **`l8_pocket_heater`**（便攜暖爐／發熱器）：依企劃放入 `Level8Relics` 整齊屍體背包掉落物並於哈莫茲裁縫／物資補入，開關或攜帶時短時間抵禦洞穴寒氣，降低睡眠凍死風險。

#### 1.3 Phase 1 腳本與驗證
- 新增 `tools/make_level8_upgrade_p1.py`，輸出所有本階段 `base` + `realistic`（`_n`/`_s`）貼圖與模型 JSON；執行 `resize_realistic.py` 與 `make_level_block_drops.py`。
- 更新 `Level8RichnessGuardTest`（營火社群若改為天然洞室可審視其 `Audit` 與 `propGroups`，或保留房間＋天然頂雙重檢查都過關）與 `Level8OutpostTest`，確保原版所有 `NEST`／`HAMMOTZ`／`BONFIRE`／NPC 補貨／嚮導／卡拉劇情 100% 過關，並於 `-Plevels=8` 拍攝入口水池＋三聚落雙模式 1080p 截圖目檢。

---

### Phase 2：奇觀與危險地標材質去原版化與立體物件升級

**目標**：全面清除 `Level8Landmarks`、`Level8SideCaves`、`Level8ChunkGenerator` 裡殘留的原版混凝土、陶瓦、羊毛、方解石與地獄疙瘩塊，並幫重點奇觀做真正配得上其敘事氛圍的立體幾何與細節。

#### 2.1 洞穴特殊地質與地標專屬材質（128px + labPBR，約 10 顆 `l8_` 方塊）
1. **`l8_tar_surface`**（替換 `TAR` 焦油池的原版黑色混凝土）：極低粗糙度、高光澤鏡面微起伏的黑亮焦油表面（labPBR `_s` 高反射），踩入粘滯與傳送邏輯保持不變。
2. **`l8_asphalt` & `l8_asphalt_line`**（替換 `ROAD` 第九大道終點的原版黑／黃混凝土）：龜裂、滲水漬且覆蓋洞穴石灰粉塵的老化柏油路面，黃色虛線斑駁褪色，與遠端通往 Level 9 的微光銜接更寫實。
3. **`l8_sulfur_mat`**（替換 `MOVILE` 新莫維勒窟的原版黃／白陶瓦）：帶孔洞菌斑與潮濕反光的硫磺甲烷細菌菌毯方塊（含 2 個變體免單調），不影響窟內飛蛾幼蟲／受眷鳥生成。
4. **`l8_moth_cocoon` & `l8_moth_egg_film`**（替換 `HIVE` 蜂巢的原版白／灰羊毛與地毯）：纖維絲狀層疊的乾紙質蛾繭塊，以及帶有半透明黏液反光的卵膜覆蓋層。
5. **`l8_flesh_wall` & `l8_flesh_tendon`**（替換 `Level8ChunkGenerator.flesh` 的原版地獄疙瘩塊）：Fandom 版「肉質邊界」專屬暗紅濕滑肌肉纖維與筋膜紋理（帶 3 個變體，避免 1,600 格邊界出現整片重複地獄磚感）。
6. **`l8_dark_mud` & `l8_cave_basalt`**（替換入口湖底 `SILT` 原版黏土、貧瘠區 `MUD` 與底層玄武岩床）：讓洞底水域與深層岩壁更貼近企劃風格規範第二節設定。
7. **`l8_razor_wire` & `l8_searchlight`**（替換 `CORDON` U.E.C. 封鎖線的蜘蛛網與海燈籠）：真正的捲繞帶刺鐵絲網方塊與高亮度工業聚光探照燈座，強化軍事禁區壓迫感。

#### 2.2 重點奇觀立體物件與內裝升級（約 10 顆 `l8_` 方塊）
1. **石頭樂器洞（#16，`Level8Landmarks`）**：
   - 製作 64px 專屬雕紋方塊取代「普通方解石＋煉藥鍋＋音符盒」：
     - **`l8_stone_violin` / `l8_stone_guitar` / `l8_stone_trombone`**（長在岩壁上、與石灰岩融為一體的天然石化樂器浮雕，右鍵會發出不同音高石質迴響）；
     - **`l8_stone_windchime`**（懸在鐵鍊下的薄片石化鐘乳石風鈴）；
     - **`l8_stone_toilet` & `l8_stone_bongo`**（洞中天然石馬桶與圍成一圈、部分歪倒的石質邦哥鼓，邦哥鼓支援右鍵敲擊音階）。
2. **巨臂林地（#24，`Level8SideCaves`）**：
   - 製作 **`l8_arm_pillar`**（帶清晰皮膚紋理與指節線條的石化手臂柱）、**`l8_arm_hand`**（頂端張開呈五指與掌紋的石化手掌頭，取代方解石十字方塊）、**`l8_blood_moss`**（附著手臂根部與地面、發出微弱血紅色自發光的陰森苔蘚，取代原版下界緋紅菌絲與菇燈），同時保持極光／雷雨與叢林實體生成點位暢通。
3. **人臉岩石室（#10，`Level8Landmarks`）**：
   - 補做 **`l8_face_relief`**（多塊拼接出眼窩、鼻樑與半張嘴的天然人形岩壁浮雕），配合頭頂倒退編號道標，壓迫感遠勝單純「石頭挖洞」。
4. **卡維戈斯特廢棄小鎮（#26）與蒙面教會遺跡（#25）**：
   - **卡維戈斯特**：目前每間石磚小屋裡面只有 1 顆木桶；替換或補齊 **`l8_miner_lamp_post`**（熄掉的礦道吊燈柱）、礦車與礦石篩選架、小屋內的殘破雙層鋪／空桌櫃（維持完全無生命、死寂感與 `TOWN` 室內方塊豐富度）。
   - **蒙面教會遺跡**：替換原版鑿刻石磚祭壇與一般石磚，補入 **`l8_masked_stele`**（蒙面教會象形符號碎碑）與 **`l8_cursed_pedestal`**（擺放詛咒器物的腐蝕石台，維持既有「撿起每秒扣 0.5 理智＋低語」機制）。

#### 2.3 Phase 2 腳本與驗證
- 新增 `tools/make_level8_upgrade_p2.py`，執行 `resize_realistic.py` & `make_level_block_drops.py`。
- 在 `Level8LandmarksTest`、`Level8SideCavesTest`、`Level8RichnessGuardTest` 加入對應新材質與新道具驗證；於 `-Plevels=8` 針對 `danger`（焦油／新莫維勒／U.E.C.／貧瘠區）、`ancient`（巨臂林地／小鎮／教會／蜂巢／道路盡頭）與 `landmarks`（人臉室／石頭樂器洞）拍攝雙模式 1080p 截圖，確認寫實包下材質接縫與光影反射正確、無純白過曝。

---

### Phase 3：補齊大道外 4 種迷途洞穴地形 ＋ 散佈隨機小地標變體

**目標**：徹底解決「離開第九大道後洞穴顯得單調」的問題！在不破壞洞口接縫（`SEAM = 3`）與連通性的前提下，把企劃裡寫好的 4 種洞穴地形全部落實，並在迷途區隨機生出多種小型歷史／危險地標變體，讓探索大道外有真正的風險與回報。

#### 3.1 補齊 `Level8Caves` 的 4 種經典迷途洞穴剖面
在 `Level8Caves.Type` 中（僅套用於**非大道、非第一個洞、非固定地標**的可洗牌迷途洞，並嚴格遵守 `BODY = 13, SEAM = 3` 接縫限制，確保所有相鄰隧道入口水平平整不變成豎井）：

1. **`SPIKE_FOREST`（#04 石釘林）**：
   - 在洞室中段（避開門口緩衝）依確定性雜湊密集從地面／洞頂／側壁長出分岔打結的 `l8_spike` 石釘柱陣，只保留蜿蜒 1.5～2 格寬的安全繞行線；配合既有 `Level8SpikeBlock` 撞擊／掉落傷邏輯，考驗走位。
2. **`SQUEEZE`（#05 超窄坑道，Fandom 核心特色）**：
   - 通道收束為 **1.5 格高（需蹲行）** 與局部 **1 格高（需匍匐／游泳姿態穿行）** 的曲折岩石縫隙，部分岔路走到底封死，偶爾藏著 1 個前人留下的遺落背包／物資箱，或觸發 `Level8Happenings` 裡的「卡死的人」與「多腳東西爬上小腿」。
3. **`VERTICAL_SHAFT`（#06 垂直攀岩岩道）＋ 新方塊 `l8_climb_hold`**：
   - 新增 **`l8_climb_hold`**（加入 `minecraft:climbable` 標籤，看起來像天然凹凸岩石抓點而非木梯，支援依當地重力朝向貼牆放置）；
   - 在洞內做出 4～8 格高低錯落的階梯式岩壁（底部保留緩衝側台＋局部尖刺區，確保攀岩失手有風險但不違反「進洞 3 格無必死跌落」原則）。
4. **`RUBBLE_FLOOR`（#07 大面積碎石滑坡）**：
   - 寬敞傾斜的崩落碎石坡（大量 `l8_rubble` 與岩塊交錯），當玩家在 `l8_rubble` 上 **衝刺奔跑** 時，依確定性／低機率觸發短暫「腳底打滑」輕微緩速＋碎石滾落聲（不扣血，純手感警示）。

#### 3.2 迷途區「隨機散佈小地標」（各 2～3 變體，抗審美疲勞）
在廣大的大道外迷途區（如距離大道一定範圍且符合該高度帶的隨機洞格內，避開 `SEAM = 3` 與重力對沖限制，可隨洗牌版本號 `version` 或專屬散佈種子安全呈現），新增 **4 類散佈微地標**：

1. **散佈舊據點與斷木橋（#31 變體 ×3，中下／底層較多）**
   - **變體 A（Fandom 斷木橋裂縫營）**：小型裂谷橫貫洞底＋2～3 格破爛 `l8_old_plank_bridge`（踩上延遲脆斷一兩塊），對岸留有帆布遮雨棚與過時日記紙條；
   - **變體 B（百年測繪員殘營）**：半毀營柱、打翻的空瓶、歪斜舊工作燈、一張寫著對不上年代的勘查殘頁；
   - **變體 C（塌一半的無名物資窩）**：被坍塌碎石半掩的補給箱（少量食物／電池／杏仁水）與廢棄鐵鎬。
2. **散佈迷途小寒潭（#29 底層隨機版，×2 變體）與 散佈小焦油坑（#23 中層以下隨機版，×2 變體）**
   - 不再只有固定 1 處：底層偶爾就會遇到 3～5 格寬、結霜岩圍繞的黑色小寒潭（含微弱拉向中心的暗流與偶發薄冰脆裂）；中層以下偶爾出現冒黑煙的小焦油窪（帶局部粘滯與極稀少高風險出口暗示）。
3. **大道外次級小蛛巢（#21 隨機變體 ×2）**
   - 迷途洞死角偶爾覆滿蛛網與卵囊，洞壁出現 **`l8_spider_glyph` 發光象形符號**——讓跑進迷途區的玩家也能用相機拍下新符號照片，帶回「空巢」交給指揮官或測繪員換取 M.E.G. 好感！
4. **迷途前人痕跡（×3 變體）**
   - 半埋在碎石裡閃爍著最後一點電量的遺棄手電筒／照明物、斷成兩截的褪色 M.E.G. 舊路標（暗示這裡曾經也被併入過某條路線）、以及靠牆坐化的無名探索者背包。

#### 3.3 Phase 3 腳本與驗證
- 新增 `tools/make_level8_upgrade_p3.py`（產出 `l8_climb_hold`、`l8_old_plank_bridge`、舊紙條殘頁模型與相關雙貼圖＋`resize_realistic.py`＋`make_level_block_drops.py`）。
- 擴充 `Level8CavesTest`（驗證所有新洞型在 5 種以上種子下都能生成、`SEAM = 3` 零破損、`open()` 依重力安全連通）、`Level8SeamWalkTest`（150 個世界接縫全部可步行通過）、`Level8RichnessGuardTest`（新洞型同樣通過高低差 `stddev > 1.5` 與地面特徵測試，散佈舊據點變體通過房間測試），並且 **必跑 `./gradlew runGametest -Plevels=gravity`** ＋ `-Plevels=8 -Psections=upgrade_p3 -Pfullres`（及 `-Pshaders`）。

---

### Phase 4：光影道標修復、專屬 CC0 洞穴聲景、探洞細節補漏與全量雙模式 QA

**目標**：解決光影包實戰的最後一塊畫面短板（道標太黑），替換全層借用的原版怪叫音效為真實地下溶洞 CC0 聲景，把企劃裡留著待補的細節機制收齊，並做完最終 1080p 雙模式全量驗收。

#### 4.1 修復光影包（Complementary Unbound）下道標全黑問題【高優先】
- 現況檢討：在 `015-Level8-洞穴系統.md` B09／B12 清楚記載「開光影時 `l8_waymark` 的鷹隼圖案在黑暗中幾乎看不到（因為光影只讓自定義識別方塊或高對比發光材質亮起來）」。
- 解決方案：
  1. 檢查並強化 `l8_waymark` 的 labPBR `_s.png`（將黃綠螢光塗料像素在 `_s.png` 的 Blue 通道推進安全高自發光區段，例如 `235..252` 範圍、避開 `255` 光影特殊保留值）；
  2. 針對 `Level8WaymarkBlock` 增加微凸邊框模型或配套高辨識度對比底漆，確保 `fade = 0`（剛重刷）在 15 格內於 Complementary Unbound r5.10（RP_MODE = labPBR）下肉眼清晰可辨，`fade = 1..3` 依序變暗褪色仍能明確區分「有無維護隊重刷」的差別；
  3. 同步調整 `l8_waymark` 上方／下方編號與前人刻字 `ExitSigns.Hint` 的對比度，避免在全黑洞穴裡無法辨識數字。

#### 4.2 建立 Level 8 專屬 CC0 洞穴聲景（`sounds/level8/` + `Level8Sounds.java` + `CREDITS.md`）
- **授權與來源要求**：嚴格只使用確認過的 **CC0 1.0** 開源真實錄音（例如 Freesound.org CC0 洞穴／水滴／岩石摩擦／木板脆裂／遠處迴響，**若需從網路下載音檔必須先徵得使用者確認許可**，或由現有已快取／合規 CC0 音源剪輯處理並全數寫入 `CREDITS.md` 標明來源作者與連結）。
- 註冊 `Level8Sounds.java` 與 `sounds.json`（全用單聲道 `.ogg` 以確保遊戲內 3D 空間距離衰減正常），全面替換 `Level8Happenings` 裡的原版暫代音效：
  - **`ambient_upper` / `ambient_cold` / `ambient_deep`**：依 5 個高度分帶切換的極克制地下迴響環境音（緩慢空腔水滴聲、深處壓抑風聲與寒潭低鳴）；
  - **`cave_echo_scream`**：替換原版 `GHAST_SCREAM`，改為被長岩洞扭曲拉長、帶著強烈空間殘響的遠處模糊人聲／呼喊（微小事件 #8）；
  - **`snake_rumble`**：替換原版 `RAVAGER_ROAR`＋爆炸，改為低沉地底岩層擠壓與岩石崩落沉響（微小事件 #6）；
  - **`giant_footstep`**：替換 `RAVAGER_STEP`，用於巨臂林地邊緣「跟著你的巨大黑影」（微小事件 #7）；
  - **`flood_warning` & `sulfur_hiss`**：漲水前急促回音滴水＋遠處暗流轟鳴；新莫維勒窟微弱硫磺氣孔嘶氣；
  - **`chime_resonance` & `plank_snap` & `waymark_repaint`**：石頭樂器洞風鈴長迴響、Fandom 舊木橋將斷裂前的木纖維吱嘎脆響、維護隊刷漆微聲。

#### 4.3 補齊企劃預留的 4 個高代入感細節機制
1. **二氧化碳洞火把自動熄滅（B08 未完成項）**：
   - 在 `Level8Caves.air == CO2` 的洞裡，玩家插下火把（或原本洞裡存在亮火把）會短暫冒出一團黑煙並伴隨「嘶」一聲自動熄滅（變熄滅或掉落／轉為不可燃提示），成為最直觀的缺氧警告。
2. **斷層室浮空巨石「一碰就崩」（Wikidot「別碰飄著的石頭」）**：
   - 在 `BREAKDOWN` 斷層室裡，約 15%～20% 的浮空石塊標記為不穩定（外觀帶微裂縫／輕微掉灰塵粒子）；當玩家踩上去或敲擊時，先劇烈震動 1.5 秒並發出碎石聲，隨後整塊沿**當地重力方向**往下崩落（命中造成輕微砸傷或落進石堆）。
3. **突然重力翻轉「防秒殺」安全上限調校**：
   - 解決 `015-Level8-洞穴系統.md` B06 記錄的痛點（原本隨機翻向側牆有 40% 摔距 > 10 格直接致死）：替翻轉機制加入「翻轉目標面落差檢查」——如果朝某一面翻轉會讓目前區域內玩家墜落超過安全上限（或直直飛進長隧道口），優先選取較安全的新側牆面或自動補上明確 3 秒警示與緩衝提示，保留翻轉驚險感但杜絕純運氣秒殺。
4. **羅特尼斯洞頂弱重力 ＋ 聚落活人氛圍微調**：
   - **羅特尼斯大叢林（#17）**：在洞頂通風口下方高處新增一段局部弱重力氣囊區（`GravityZones` 輕重力，約 0.55F），讓攀爬通風管接近頂端時有飄浮感，同時維持爬進 Level 2 安全可達；
   - **聚落活人細節**：讓空巢、哈莫茲、營火社群的 NPC 在閒置靠在一起時，於聊天欄用極輕量灰色字交談營地現況（缺水、誰出門還沒回來、看到新的蛛巢符號），並讓庫存極低／充沛時的營地照明與煙火差異更明顯。

#### 4.4 最終全量測試、文件同步與雙模式 1080p QA（絕對收尾標準）
1. **單元與架構測試全過**：
   - `./gradlew test --tests "dev.noclip.backrooms.level8.*"`
   - `./gradlew test --tests "*ArchitectureGuardTest*" --tests "*LevelBlocksTest*" --tests "*LevelPacksTest*"`
   - `./gradlew test -Plevels=atlas -PwriteAtlas`（核對 `level_8` 單層圖集大小遠低於 `8192×8192` 上限、無跨層紫黑格）。
2. **實機 Gametest 雙模式全段驗收**：
   - 重力相容測試：`./gradlew runGametest -Plevels=gravity`
   - Level 8 全段測試（Vanilla 1080p）：`./gradlew runGametest -Plevels=8 -Pfullres`
   - Level 8 升級暨核心區段（Complementary Unbound 1080p）：`./gradlew runGametest -Plevels=8 -Psections=avenue,outpost,danger,ancient,upgrade_p1,upgrade_p2,upgrade_p3,upgrade_p4 -Pfullres -Pshaders`
3. **人工讀圖目檢每批截圖**：
   - 確認開光影下 **`l8_waymark` 清晰可讀**、無「沒畫出洞頂露出主世界白天天空」現象；
   - 確認三大聚落外觀明顯不同、營火社群真的變成天然洞廳、所有原版方塊暫代都已換成雙貼圖 `l8_` 方塊；
   - 確認 4 種新洞型與散佈地標不卡牆、不破壞重力接縫。
4. **更新專案紀錄（修正過時狀態）**：
   - 完整回寫 [docs/5-樓層/015-Level8-洞穴系統.md](./015-Level8-洞穴系統.md) 與 [docs/5-樓層/015-Level8-洞穴系統（結構與地標）.md](./015-Level8-洞穴系統（結構與地標）.md)；
   - 更新 [tasks/todo.md](../../tasks/todo.md) 的 Level 8 段落（把目前停留在 B08 的過時文字精簡整理並更新到 B22 ＋ 寫實化升級 1～4 階段完成紀錄，狀態一樣標記「**待使用者親手實機試玩點頭**」）。

---

## 四、每階段通用 9 步 SOP 與驗證指令速查表

每個階段（Phase 1 → 2 → 3 → 4）請務必**單獨完成並通過雙模式檢查再進入下一階段**：

1. **先讀現況再改碼**：讀 `Level8Blocks.java`、`Level8ChunkGenerator.java` 與該階段主要類別（`Level8Outpost`／`Level8SideCaves`／`Level8Caves`／`Level8WaymarkBlock`／`Level8Happenings`），核對既有註解與測試假設。
2. **設計並註冊 `l8_` 方塊／物品與模型**：遵守 `[0..16]` 座標與 `MultiPartPropBlock`／`BigPropBlock` 規則，補齊 `en_us.json` 與 `zh_tw.json`。
3. **撰寫獨立階段貼圖腳本**：寫進 `tools/make_level8_upgrade_pX.py`（不動既有 `b07`/`b09`/`b12` 腳本），執行：
   ```powershell
   py -I tools/make_level8_upgrade_p1.py
   py -I tools/resize_realistic.py
   py -I tools/make_level_block_drops.py
   ```
4. **實作生成／結構／佈局／音效邏輯**：同步檢查 `Level8ChunkGenerator.placed(...)` 與 `Level8Shuffle`，確保不依賴單元測試不可存取的註冊表，且不打破 `Level8OutpostTest`／`Level8SideCavesTest`／`Level8CavesTest` 的安全路徑不變性。
5. **實作互動與可變狀態**：互動狀態一律走 `ServerState.track(...)`，共用 tick 掛進 `Level8Events`；確保六方向重力區下操作皆正常。
6. **撰寫與更新純 JUnit 測試 ＋ Richness Guard**：確保 `Level8RichnessGuardTest`、`Level8*Test`、`ArchitectureGuardTest`、`LevelBlocksTest`、`LevelPacksTest` 全綠：
   ```powershell
   ./gradlew test --tests "dev.noclip.backrooms.level8.*"
   ./gradlew test --tests "*ArchitectureGuardTest*" --tests "*LevelBlocksTest*" --tests "*LevelPacksTest*"
   ```
7. **更新單層圖集（Atlas）**：
   ```powershell
   ./gradlew test -Plevels=atlas -PwriteAtlas
   ```
8. **執行 1080p 雙模式視覺 QA（與重力相容測試）**：
   ```powershell
   # 1) 原版光影 1080p 截圖
   ./gradlew runGametest -Plevels=8 -Psections=upgrade_p1 -Pfullres

   # 2) Complementary Unbound 光影 1080p 截圖
   ./gradlew runGametest -Plevels=8 -Psections=upgrade_p1 -Pfullres -Pshaders

   # 3) Phase 3 / Phase 4 異動洞型或重力時必跑重力專測
   ./gradlew runGametest -Plevels=gravity
   ```
   並使用讀圖工具實際打開截圖檢查，確認沒有紫黑格、貼圖重複斑駁、過曝死白、卡牆或洞頂天空穿幫。
9. **階段回報**：用大白話向使用者報告本階段替換／新增了哪些方塊、結構與測試結果，列出親眼看到的 1080p 截圖結論與發現的任何問題，確認沒問題再進下一階段。

---

## 五、可直接複製貼給新對話的開場指令範本

開一個新的對話時，直接把下面 **Phase 1 指令** 複製貼上去；每個階段驗收通過後，再依序貼後面的接續指令即可。

### 貼給新對話的「Phase 1 開場指令」

```text
請先完整閱讀以下四份檔案再開始動手：
1. CLAUDE.md
2. tasks/todo.md
3. docs/5-樓層/015-Level8-洞穴系統.md
4. docs/5-樓層/015-Level8-洞穴系統（寫實化與地標擴充指南）.md

讀完後，請嚴格按照指南中「Phase 1：三大聚落空間重塑 ＋ 聚落／營地家具與物品全面去原版化」與「每階段通用 9 步 SOP」執行 Phase 1（重塑空巢／哈莫茲／營火社群空間、營火社群拆掉鋼骨方盒改進天然洞廳、補齊 ~16 顆 l8_ 聚落與帳篷方塊、為 caving_suit / hot_soup / kazoo 補 64px 貼圖並新增 l8_pocket_heater、同步替換貧瘠區／四號營地／舊據點帳篷、獨立貼圖腳本 tools/make_level8_upgrade_p1.py、resize_realistic + make_level_block_drops + 雙語翻譯、純測試 + Atlas + 雙模式 1080p 截圖目檢）。

特別提醒 Level 8 專屬紅線：
- 所有新註冊方塊與物品 ID 必須以 l8_ 開頭（Level8RichnessGuardTest 會檢查）。
- Level8ChunkGenerator.blockAt / Level8Outpost / Level8SideCaves 的規劃期若採原版暫代方塊，務必維持純 JUnit 測試不依賴註冊表，並同步更新 Level8ChunkGenerator.placed 與 Level8Shuffle 轉換。
- 不可破壞 OutpostDoorBlock、NPC 補貨／嚮導／卡拉任務路徑、已實作的實體生成與標記、六方向重力與其他樓層（不可碰 level7/*、level9/*、level10/* 等），也不要 git commit。

在沒有完成所有單元測試、Atlas 檢查與雙模式 1080p 截圖肉眼確認前，請不要跳到 Phase 2。完成 Phase 1 後用大白話向我匯報成果與截圖結果。
```

### 後續 Phase 2 / 3 / 4 接續指令（同一個新對話內使用）

- **進 Phase 2**：
  > `Phase 1 沒問題，請按照 docs/5-樓層/015-Level8-洞穴系統（寫實化與地標擴充指南）.md 進入 Phase 2（奇觀與危險地標材質去原版化與立體物件升級：焦油／柏油／硫磺菌毯／蛾繭／肉質邊界／泥巴玄武岩／鐵絲網探照燈，加上石頭樂器洞、巨臂林地、人臉岩石室、卡維戈斯特與蒙面教會立體方塊）。一樣寫進獨立腳本 tools/make_level8_upgrade_p2.py，跑完掉落物、翻譯、純測試、Atlas 與雙模式 1080p 截圖檢查再回報。`

- **進 Phase 3**：
  > `Phase 2 沒問題，請按照指南進入 Phase 3（在保留 SEAM = 3 與隧道連通的前提下，補齊石釘林、超窄坑道、垂直攀岩道含 l8_climb_hold、碎石滑坡 4 種迷途洞型，並加入散佈舊據點與斷木橋、底層小寒潭、小焦油坑、次級小蛛巢含可拍照符號與迷途前人痕跡變體）。寫進 tools/make_level8_upgrade_p3.py，跑完 Level8CavesTest / Level8SeamWalkTest / Level8RichnessGuardTest、Atlas、-Plevels=gravity 與雙模式 1080p 截圖檢查。`

- **進 Phase 4**：
  > `Phase 3 沒問題，請按照指南進入 Phase 4（修復 Complementary 光影下 l8_waymark 道標可見度、建立 CC0 sounds/level8/ 與 Level8Sounds 並更新 CREDITS.md、補齊二氧化碳洞熄火把、浮空巨石崩落、突然重力翻轉防秒殺、羅特尼斯洞頂弱重力與 NPC 閒聊／庫存視覺差異，最後完成全量測試、Atlas、-Plevels=gravity 與雙模式 1080p QA，並同步更新 docs/5-樓層/015-Level8-洞穴系統.md 與 tasks/todo.md）。`
