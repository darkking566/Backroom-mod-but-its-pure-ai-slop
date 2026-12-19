# Level 13 溫水煮青蛙（The Boiling Frogs）— 公寓與公共空間擴充指南

> **用途**：這份文件是一份「可直接交給全新對話執行」的 Level 13 公寓多樣化、浴室與生活空間補給、公共機能間與災損表現升級施工書。
> **為什麼需要這份升級？** Level 13 目前的材質庫與音效基底已經非常優秀（`Level13Blocks` 已有 **49 顆專屬 `l13_` 方塊**＋全套 128px／64px labPBR 貼圖，`sounds/level13/` 已有 **10 組事件、83 支實錄 CC0 音檔**，`S00`～`S06` 七張原文對照樣品屋、283F B.N.T.G. 據點與倦怠系統也都完成），但它出現了一個很特別的落差——**「樣品屋超精緻，一般樓層卻高度公式化」**：
> - **15 種已經做好的精品 `l13_` 方塊「只出現在樣品屋／據點」，一般隨機公寓幾乎一顆都沒放**（包含 `l13_tv`、`l13_door_white`、`l13_wall_cabinet_white`、`l13_swing_lamp`、`l13_wicker_lamp`、`l13_tab_curtain`、`l13_laundry_basket`、`l13_black_satchel`、`l13_floor_shoes`、`l13_outlet`、`l13_crown_molding`、`l13_smoke_detector`、`l13_floor_linoleum_white` 等），連帶讓 `TV_RERUN_REPEAT` 微事件在一般房間幾乎摸不到電視；
> - **全 290 層公寓只有單一死板座標**：西戶與東戶隔牆／家具永遠在同一個座標、大門與房門全只是挖空的 `1×2` 空氣洞；
> - **浴室裡沒有馬桶與洗手台**，反而靠著 **`COUNTER` → `l13_kitchenette`** 把廚房流理台放進浴室；
> - **走廊缺乏門牌與公寓公共機能室**（洗衣間、製冰販賣機凹間、物業儲藏室、郵箱大廳），且中段 2022 災損帶用 `% 9 == 0` / `% 6 == 0` 挖洞偏機械規律；
> - **住戶 NPC 全設 `setNoAi(true)` 站在原地**，缺少「隔門不開、隔門驅趕」的孤僻公寓氛圍。
>
> 本企劃分 **4 個階段** 完成：**Phase 1（解放現成 15 種方塊進一般樓層 ＋ 裝回房門與真正衛浴）→ Phase 2（4 種公寓格局 × 3 種住戶生活階段變體）→ Phase 3（走廊門牌＋ 4 種公共機能空間 ＋ 寫實化 2022 災損帶）→ Phase 4（283F 據點與住戶 NPC 活起來 ＋ 高倦怠心理細節 ＋ 全量雙模式 & 7 圖 QC 回歸 QA）**。

---

## 一、開工前必讀與紅線（新對話第一步先檢查）

在動任何程式碼或貼圖之前，請先完整閱讀：
1. [CLAUDE.md](../../CLAUDE.md) 與 [tasks/todo.md](../../tasks/todo.md)
2. Level 13 主設計書：[docs/5-樓層/019b-Level13-溫水煮青蛙.md](./019b-Level13-溫水煮青蛙.md)
3. Level 13 原文對照附件：[docs/5-樓層/019b-Level13-溫水煮青蛙（場景對照）.md](./019b-Level13-溫水煮青蛙（場景對照）.md)
4. 同系列擴充規範參考：[007-Level2-廢棄維修通道（寫實機房擴充指南）.md](./007-Level2-廢棄維修通道（寫實機房擴充指南）.md)、[016-Level9-黑暗郊區（寫實建築與據點擴充指南）.md](./016-Level9-黑暗郊區（寫實建築與據點擴充指南）.md)

### 絕對不能踩的專案與 Level 13 專屬紅線

| 紅線項目 | 具體規定與 Level 13 專屬原因 |
| :--- | :--- |
| **不動無關檔案與未完成模組** | 絕對不要碰 `level7/*`、`level8/*`、`level9/*`、`level10/*`、`level12/*` 等其他樓層實作，也不要擅自 `git commit` / `git push`。 |
| **ID 前綴強制 `l13_`** | 所有新註冊方塊／物品 ID 一律以 `l13_` 開頭；寫入前先查 [Level13Blocks.java](../../src/main/java/dev/noclip/backrooms/level13/Level13Blocks.java)（現已有 49 顆）避免撞名。 |
| **絕對保護 `S00`～`S06` 樣品屋、283F 據點與出入口** | `Level13ChunkGenerator.stateAt` 的覆寫順序為 **`Level13Scenes.overrideAt` → `Level13Outpost.overrideAt` → `Level13Exits.overrideAt` → `placed(blockAt(...))`**。<br>一般樓層生成器的任何改動都**絕對不可破壞**：<br>1. `S00`～`S06` 7 張四聯 QC 對照圖（誤差須維持 `≤ 5%`）；<br>2. `283F Cell (1, 0)` B.N.T.G. 據點與 `277F Cell (0, -1)` Michael 訪談遺址；<br>3. 雙落點（Level 12 → 290F、他層 → 277F）、`277F → 283F → 290F` 樓梯全程連通、`Level13LayoutTest`（區塊生成 `< 4 ms`）與 `Level13ClientTest.expectParity`。 |
| **極關鍵踩雷預防：`DOOR_WHITE` 與 `Level13Exits.doorExitKey(...)` 碰撞檢查！** | 在 [Level13Exits.java](../../src/main/java/dev/noclip/backrooms/level13/Level13Exits.java#L59-L66)，右鍵任何 `Level13Blocks.DOOR_WHITE` 都會先呼叫 `doorExitKey(seed, x, y, z)`！在 Phase 1 幫全棟一般公寓裝上 `l13_door_white`（大門／臥室門／浴室門）時，**必須先核對 `doorExitKey(...)` 的條件**，確認它只會命中原本設計在走廊端／特定位置的異常出口門（Level 0／114／327／395／410／235／275／11），**絕對不能讓一般公寓房門誤觸發成出口傳送門**！ |
| **純單元測試隔離與 `Level13RichnessGuardTest` 同步演進** | `Level13ChunkGenerator.blockAt(...)` 持續維持原版暫代方塊以供不啟動註冊表的純 JUnit 測試使用，`placed(...)` 負責將暫代轉換為 `l13_*`。<br>注意：[Level13RichnessGuardTest.java](../../src/test/java/dev/noclip/backrooms/level13/Level13RichnessGuardTest.java#L41-L69) 目前硬寫死舊固定門洞座標必須為 `AIR`，且要求每戶固定座標區有床／流理台／瓷磚！Phase 1 裝門、Phase 2 加入 4 種戶型、Phase 3 加入公共機能室時，必須**同步升級 `Level13RichnessGuardTest`**：允許房門位置為 `DoorBlock`（可開關通行）而非僅 `AIR`，並按戶型／公共室型動態檢查（仍嚴守 `≥ 6` 種方塊、無浮空家具、門前淨空、公寓必具主要分區）。 |
| **嚴守 `FLOOR_H = 5`（3 格淨高）與 `LongBedBlock` 腳格淨空** | 樓地板在 `dy = 0`，室內可用淨高只有 **`dy = 1..3`**（3 格），`dy = 4` 是嵌入式天花板與四態吸頂燈。所有吊櫃、門、冰箱、頂角線、煙霧偵測器、EXIT 紅牌都不可擠掉 `dy = 4` 的天花板燈；所有 `RESIDENT_BED` / `BNTG_BED` 放床頭時，必須確保腳格留 `AIR` 給 `LongBedBlock` 自動展開。 |
| **雙套貼圖 + labPBR + 分期獨立腳本** | 新增方塊必須同時產出 `src/main/resources/assets/noclip_backrooms/textures/block/level13/`（base）與 `src/main/resources/resourcepacks/realistic/assets/noclip_backrooms/textures/block/level13/`（realistic + `_n.png` / `_s.png`），整格 `128x128`、道具 `64x64`，模型座標嚴格 `[0..16]`。<br>**不可覆蓋既有 `tools/make_level13_assets.py`、`make_level13_audio.py`、`make_level13_qc_sheet.py`**；新素材寫進獨立腳本 `tools/make_level13_upgrade_p1.py` ～ `p3.py`，跑完執行 `py -I tools/resize_realistic.py` 與 `py -I tools/make_level_block_drops.py`（可帶走家具進 `KEEP`），補齊 `en_us.json` 與 `zh_tw.json`，每次資源異動必跑 `./gradlew test -Plevels=atlas -PwriteAtlas`。 |
| **直接復用既有 83 支 CC0 音檔 ＋ 單一 Tick 入口** | `sounds/level13/` 已有 10 事件 / 83 支高品質實錄音檔，優先直接復用 `Level13Events.Sounds`（如 `KNOCK_MUFFLED`、`TV_STATIC`、`FRIDGE_HUM`、`GROAN`、`FOOTSTEPS_ABOVE`），不必重新下載大量音檔；所有伺服器狀態一律用 `ServerState.track(...)`，每 tick 邏輯併入單一 `Level13Events`（禁開第二個 `END_SERVER_TICK`）。 |

---

## 二、Level 13 現況架構對照與升級接點

| 模組 / 檔案 | 現況與關鍵發現 | 本企劃升級方向 |
| :--- | :--- | :--- |
| **方塊總表**<br>`Level13Blocks.java` | 現已有 **49 顆 `l13_` 方塊**＋完整 128/64 labPBR 貼圖與 9 變體。<br>**關鍵盤點發現**：`CROWN_MOLDING`、`SMOKE_DETECTOR`、`OUTLET`、`TAB_CURTAIN`、`SWING_LAMP`、`WICKER_LAMP`、`LAUNDRY_BASKET`、`BLACK_SATCHEL`、`FLOOR_SHOES`、`WALL_CABINET_WHITE`、`TV`、`DOOR_WHITE`、`FLOOR_LINOLEUM_WHITE`、`REALLIANCE_POSTER`、`EXIT_SIGN_RED` 共 **15 種方塊只出現在 `Level13Scenes`／`Outpost`／`Exits`**，一般樓層裡一顆都沒放！ | Phase 1 先把這 15 種現成精品方塊接進一般樓層，並補上目前缺失的衛浴（馬桶／洗手台／毛巾架）與居家方塊（衣櫃／書架／微波爐／暖氣片／餐桌）。 |
| **樓層規劃**<br>`Level13Plan.java` | `CELL = 24`, `FLOOR_BASE = 16`, `FLOOR_H = 5`, `STORIES = 16`；三區帶 `GROUND(1F–16F)` / `MID(140F–155F)` / `HIGH(275F–290F)`；`RoomTheme { VACANT, RESIDENT, BNTG_283, DIM_GREEN }`；`Damage { INTACT, DAMAGED, DESTROYED }`。 | Phase 2 新增確定性 `apartmentPlan(...)`（4 格局）與 `lifeStage(...)`（3 生活階段）；Phase 3 新增 `publicSpaceKind(...)`（4 種公共機能室）並用團塊災損演算法取代固定取餘數打洞。 |
| **生塊器**<br>`Level13ChunkGenerator.java` | `westApartmentBlock`（`lx 3..11, lz 8..23`）與 `eastApartmentBlock`（`lx 12..23, lz 3..23`）全 290 層死板固定座標；門洞全是 `AIR` 沒裝門；浴室竟放置兩顆 `BATH_TUB` ＋ 廚房流理台 `COUNTER`；災損用 `(lx + lz + dy) % 9 == 0`。 | Phase 1 裝回 `l13_door_white`、解放 15 種現成方塊、修掉浴室流理台；Phase 2 分流成 4 種格局 × 3 種生活階段；Phase 3 加入公共空間與走廊細節、團塊災損。 |
| **事件與音效**<br>`Level13Events.java` | 已含 10 事件 / 83 支 CC0 `.ogg`、`10` 個微事件、`6` 個 `Evidence` 拍攝地標；但 `nearTv` 目前幾乎只在據點與 Michael 房觸發。 | Phase 1 全棟擺入 `TV` 後自然啟動全層電視微事件；Phase 4 在高倦怠期（65+）強化註腳 4「舊物消失／移位」與電視同集重播聯動。 |
| **據點與住戶**<br>`Level13Outpost.java`<br>`Level13Residents.java` | 283F `Cell(1,0)` 據點 4 人＋一般樓層稀疏住戶全部 `setNoAi(true)` 站樁，對話較短且無法隔門互動。 | Phase 4 加入「緊閉房門右鍵敲門隔門對話」、依 `Level13Apathy` 高低變化的住戶台詞、住戶面朝電視／桌椅生活感與 283F 人員小幅交談巡視。 |
| **對照圖與測試**<br>`Level13Scenes.java`<br>`Level13ClientTest.java`<br>`Level13RichnessGuardTest.java` | `S00`～`S06` 固定場景＋`make_level13_qc_sheet.py` 四聯 QC 對照；`core`/`scenes`/`mechanics`/`events` 測試段。 | 7 個對照地塊全程不變；新增 `upgrade_p1`～`upgrade_p4` 測試段拍雙模式 1080p 圖，每階段驗證後都重跑 `make_level13_qc_sheet.py` 防回歸。 |

---

## 三、四階段詳細實施步驟

---

### Phase 1：解放 15 種現成精品方塊至一般樓層 ＋ 修好浴室與公寓房門

**目標**：用最低貼圖成本獲得最大畫面提升——先把已經做在 `Level13Blocks` 卻只藏在樣品屋的 **15 種精緻方塊** 鋪回全 290 層一般走廊與公寓，把空洞的門洞裝回白色木門，並修掉「浴室裡放廚房流理台」的問題，補齊真正的衛浴與臥室家具。

#### 1.1 全棟裝回房門 ＋ 把現成 15 種方塊接入一般樓層（`Level13ChunkGenerator`）
1. **公寓與房內裝上 `DOOR_WHITE`（`l13_door_white`）**：
   - 所有完整或未倒塌的公寓大門、臥室門、浴室門統一安裝 `DOOR_WHITE`（依確定性種子約 75% 關閉、25% 虛掩半開 `OPEN=true` 增加窺視與人去樓空感；`DESTROYED` 區則偶爾門板缺失或敞開）。
   - **必做防護**：全面檢查 `Level13Exits.doorExitKey(seed, x, y, z)`——確認當玩家右鍵這些一般公寓門時不會被誤判為 Level 0 / 114 / 327 / 395 / 410 / 235 / 275 異常出口門（只讓原本指定的異常出口位置回傳非 null）。
2. **讓 15 種樣品屋限定道具回到日常樓層**：
   - **走廊與天花板**：沿一般走廊上方牆緣加上 **`CROWN_MOLDING`**（頂角線，避開門洞上方與 `DESTROYED` 斷垣）、定距放置 **`SMOKE_DETECTOR`**（煙霧偵測器）、在樓梯間與電梯廳入口上方掛上 **`EXIT_SIGN_RED`**；
   - **客廳與廚房**：讓大多數公寓正式擺入 **`TV`**（依住戶／空房狀態設定 `ON=true/false`，從此一般樓層也能隨處觸發 `Level13Events` 的 `TV_RERUN_REPEAT`！）、在 `KITCHENETTE` 正上方 `dy=2` 加上 **`WALL_CABINET_WHITE`**（白色廚房上吊櫃）、廚房與浴室地面改為 `FLOOR_LINOLEUM_WHITE`（白油毯）與 `FLOOR_TILE_ENTRY` 按主題交替、客廳牆角加上 **`OUTLET`**（電源插座）；
   - **臥室與玄關**：靠外牆加上 **`TAB_CURTAIN`**（白吊帶窗簾假窗）、床頭／桌面擺 **`SWING_LAMP`** 或 **`WICKER_LAMP`**（按主題分配，保留四態／明暗質感，不遮擋 `dy=4` 主吸頂燈）、角落放置 **`LAUNDRY_BASKET`**、門邊放置 **`BLACK_SATCHEL`** 與 **`FLOOR_SHOES`**。

#### 1.2 修掉浴室流理台 ＋ 新增衛浴與居家基礎方塊（約 10 顆 `l13_` 方塊）
1. **修掉浴室擺 `KITCHENETTE` 的問題**，換成專屬衛浴套組（64px 模型，座標 `[0..16]`）：
   - **`l13_toilet`**：20 世紀老式白瓷座廁（帶水箱與瓷釉微反光 `_s.png`）
   - **`l13_bath_vanity`**：帶面盆、水龍頭與鏡框的浴室洗手台（徹底取代浴室裡的 `KITCHENETTE`）
   - **`l13_towel_rack`**：貼牆掛毛巾架／微舊藍白浴巾（可用 `dy=2` 貼牆豐富浴室中段高度）
   - **優化 `l13_bathtub` 擺放**：調整為清晰的浴缸＋側邊防水簾感，不再生出兩顆重複 1×1 方塊硬湊。
2. **補做 20 世紀套房必備居家家具**：
   - **`l13_wardrobe_lower` / `l13_wardrobe_upper`**：雙格高老舊木衣櫃（與 `FLOOR_H=5` 的 `dy=1..2` 完全相容，可放玄關或臥室）
   - **`l13_bookshelf`**：塞滿作者隨機、書脊褪色舊書的木書架（呼應原文「書籍總是老舊且作者隨機」）
   - **`l13_microwave`**：老式白色旋鈕微波爐（直接擺在廚房流理台側面或桌上，呼應冰箱裡無限再生的預包裝微波餐）
   - **`l13_radiator`**：靠牆老式鑄鐵暖氣散熱片／低配老冷氣罩（強化 20 世紀老舊公寓真實感）
   - **`l13_dinette_table`**：雙人／單人復古餐桌（適配小空間廚房用餐角）

#### 1.3 Phase 1 腳本與驗證
- 新增 `tools/make_level13_upgrade_p1.py`（產出上述 ~10 顆新方塊雙貼圖＋labPBR＋模型），執行 `resize_realistic.py` & `make_level_block_drops.py`（將合適家具加入 `KEEP`），補雙語翻譯。
- 升級 `Level13RichnessGuardTest`（允許合法 `DoorBlock` 通行，檢查新浴室不再包含廚房流理台並含新衛浴件）。
- 跑純測試、Atlas 與 `-Plevels=13 -Psections=scenes,upgrade_p1 -Pfullres`（及 `-Pshaders`），並重跑 `tools/make_level13_qc_sheet.py` 確認 `S00`～`S06` 零偏差！

---

### Phase 2：打破單一死板戶型 — 4 種公寓格局 × 3 種住戶生活階段變體

**目標**：解決目前所有 290 層公寓座標千篇一律的問題，讓推開每一扇門都不只是看同一個模板；同時用環境敘事直接演繹「溫水煮青蛙」到「十年突然消失」的三個心理階段。

#### 2.1 四種公寓平面格局（`Level13Plan.AptLayout`）
在現有的 `WEST_APT`（`lx 3..11, lz 8..23`）與 `EAST_APT`（`lx 12..23, lz 3..23`）矩形框內進行室內劃分（嚴守外圍走廊／樓梯／電梯牆界不變，避開 `Level13Scenes` 與 `Level13Outpost`）：
1. **`STANDARD`（標準一房一廳，約 45%，支援左右鏡像翻轉）**：客廳廚區＋雙側室（臥室與獨立浴室），左右鏡像讓同一層左右鄰居不再一模一樣。
2. **`FOYER_CLOSET`（帶小玄關與步入式儲藏間，約 25%）**：進門先經過 2 格寬玄關（放 `FLOOR_SHOES`、`BLACK_SATCHEL`、雙層衣櫃 `l13_wardrobe`），再折進客廳、廚角、臥室與浴室——呼應原文「額外玄關／衣櫃略異」。
3. **`CRAMPED_STUDIO`（超狹窄單間無窗房，約 15%，呼應 Michael Corvette 訪談房）**：取消中間客廳／臥室隔牆，只留一間窄小浴室，讓床尾僅隔 1～2 格對著沙發與閃著光的老電視，將「窒息感」拉滿。
4. **`WIDE_SUITE`（寬敞家庭式／書房雙間戶，約 15%，僅配置於寬度較大的 `EAST_APT`）**：拉出完整餐廳角落（`l13_dinette_table`＋兩張椅）與附書架／檯燈的獨立小書室。

#### 2.2 三種「溫水煮青蛙」生活階段陳設變體（`Level13Plan.LifeStage`）
疊加在 `VACANT` / `RESIDENT` / `BNTG_283` / `DIM_GREEN` 上，讓同一種格局呈現截然不同的時間痕跡：
1. **`NEWLY_MOVED_IN`（剛搬入的新住戶）**：門口與客廳散落半開／未拆封搬家紙箱（`MOVING_BOX_OPEN`/`CLOSED`）、`BLACK_SATCHEL`、電視關閉、桌椅擺得方正整齊。
2. **`LANGUISHING`（長期慵懶／溫水煮透中）**：生活開始失序——沙發前出現沒收的 **`l13_meal_clutter`**（微波餐盒／飲料罐碎屑）與散落 **`l13_old_books_stack`**（翻了一半的亂序舊書），`LAUNDRY_BASKET` 滿出、電視開著重播畫面、床頭燈永遠點著不關。
3. **`DECADE_VANISHED`（十年突然消失現場）**：原本該是有人居住的溫馨套房突然一個人都沒有，但電視螢幕仍微弱閃著、`l13_microwave`／桌上留著 **`l13_tipped_cup`**（倒下的橙色水杯與未吃完半份微波餐）、門口鞋子只少了一隻（或成對留在門內）、房門從裡面虛掩——把「昨天還在、今天無聲人間蒸發」的毛骨悚然演到極致！

#### 2.3 Phase 2 新增少量生活細節道具（約 4～5 顆 `l13_` 小方塊）＋ 驗證
- 新增小物件（64px，`tools/make_level13_upgrade_p2.py`）：`l13_meal_clutter`、`l13_tipped_cup`、`l13_old_books_stack`、`l13_wall_calendar`（貼牆泛黃過期日曆）。
- 新增 `Level13ApartmentsTest.java` 與擴充 `Level13RichnessGuardTest`：抽樣驗證 **4 格局 × 3 階段 = 12 種組合** 下全部門扇可通行、臥室雙格床腳格淨空、不缺衛浴與主要分區、`>= 6` 種方塊、無浮空物品；跑 Atlas 與雙模式 1080p `upgrade_p2` 截圖檢查。

---

### Phase 3：20 世紀公寓公共機能空間 ＋ 走廊細節與寫實化 2022 災損層

**目標**：打破整棟樓除了走廊與公寓什麼公用設施都沒有的單調感，並把中段 140F–155F 的 2022 災損樓層改造成真正「經歷過爆炸／坍塌與再聯盟搜救」的現場。

#### 3.1 走廊細節與門牌系統
- **每戶門旁自動門牌**：在走廊每戶大門旁牆面透過 `ExitSigns`／專屬門牌方塊 `l13_apt_plate` 寫上對應樓層房號（如 `277-A`、`277-B`、`144-A`、`283-B`），強化身處 290 層大樓實感。
- **電梯樓層顯示面板（`l13_elevator_indicator`）**：掛在電梯框上方（不撞頂角線），正常電梯亮顯示層號、亂停 (`GLITCHY`) 顯示閃爍錯亂數字、停運 (`OUT_OF_ORDER`) 熄滅並配一張黃黑停用貼紙。
- **走廊公共壁掛件**（貼牆薄模型，不縮減 3 格寬走廊通行）：`l13_fire_hose_box`（紅框玻璃消防水帶箱）、`l13_trash_chute`（斜開金屬垃圾投遞槽門）、`l13_breaker_panel`（灰色高壓電氣配電箱）。

#### 3.2 四種「公寓公共機能室」（每種 2 變體，替換部分非核心公寓格）
依確定性雜湊，將約 12%～15% 的非原點／非 `Scenes`／非 `Outpost`／非出口門公寓槽改建成大樓公共空間（`WEST_APT` 或 `EAST_APT` 枠內直接替換，外走廊牆面保留，門牌改掛功能室牌）：
1. **`LAUNDRY_ROOM`（公用投幣洗衣間）**：並排 3～4 台 **`l13_washer_dryer`**（白色圓窗滾筒洗衣機／烘衣機）、摺衣長檯、成排 `LAUNDRY_BASKET`、白油毯地板；房間微亮日光燈偶爾閃爍，帶低沉機器嗡鳴。
2. **`ICE_VENDING_ALCOVE`（製冰機與老式飲料販賣機凹室）**：從走廊向內退縮半間房深的小凹室，擺放微發藍白微光的 **`l13_ice_machine`** 與老舊 **`l13_vending_machine`**（右鍵可投幣／拍打機器偶爾掉出一罐 `l13_retro_cola` 或 `l13_mini_orange_juice`，每日限次追蹤於 `ServerState.track`）。
3. **`JANITOR_CLOSET`（物業管理與清潔儲藏間）**：拖把水桶 **`l13_mop_bucket`**、成捆備用日光燈管架、成箱清潔劑，以及一本可右鍵翻閱的 **`l13_registry_ledger`**（破損住戶登記簿：念出幾條匿名住戶「已住滿 10 年 — 未應門 — 物資已覆寫」的詭異記錄）。
4. **`MAILBOX_LOBBY`（主要生於 `1F GROUND` 底層與 `283F` 大廳周邊的郵箱室）**：整面牆鑲滿 **`l13_mailbox_bank`**（金屬編號信箱牆），地上散落過期水電帳單與再聯盟撤離通知單。

#### 3.3 重做更寫實的 2022 災難破壞層（`MID` 140F–155F & 283F 外圍）
- **去網格化團塊塌陷**：拿掉原本 `(lx + lz + dy) % 9 == 0` 與 `% 6 == 0` 的規則打洞，改由雜湊團塊種子決定破壞半徑：出現整塊斜角塌穿的天花板／地板斷口、垂掛下來的斷裂電線／斜燈管、翻倒一半的冰箱或書櫃、牆面 **`l13_rebar_rubble`**（混著生鏽鋼筋的水泥碎塊堆）與局部焦黑滲水牆。
- **再聯盟（The Re-Alliance）搜救痕跡**：在災損帶走廊與公寓門旁牆壁隨機畫出搜救噴漆符號 **`l13_rescue_mark`**（「SEARCHED / 0 FOUND」「283F SAFE ↑」「REFUSED TO LEAVE」）與門前黃黑封鎖膠帶 **`l13_caution_tape`**（僅裝飾無碰撞，不阻礙通行）。

#### 3.4 Phase 3 腳本與驗證
- 新增 `tools/make_level13_upgrade_p3.py`（產出公共設施／災損建材／郵箱等 ~12 顆新方塊雙貼圖＋labPBR），跑 `resize_realistic.py` & `make_level_block_drops.py`。
- 確保 `Level13LayoutTest`（140F–155F 災損統計仍貼近 12% 摧毀／41% 受損、`277F -> 283F -> 290F` 樓梯全程暢通、區塊生成 `< 4 ms`）與 `Level13RichnessGuardTest` 全綠，雙模式 1080p `upgrade_p3` 截圖檢查。

---

### Phase 4：283F 據點與住戶 NPC「活起來」 ＋ 高倦怠心理細節 ＋ 全量 QA

**目標**：補足住戶 NPC 行為與 283F 據點周邊的活人張力，強化原文註腳 3 & 4 的高倦怠心理失真體驗，並完成含 7 圖四聯 QC 回歸與雙模式 1080p 在內的最終總驗收。

#### 4.1 283F 據點與走廊延伸氛圍（不破壞 `S04`～`S06`）
- 在 `283F` 外圍（避開 `Cell (1,0)` 核心視角與 `S04`–`S06` 取景框）偶爾擺入「再聯盟臨時飲水摺疊桌（放滿小橘汁杯）」、「過期的免費住宅計畫優惠傳單公告板」；
- 在 `Level13Outpost` 據點內部補上不擋走路的醫療白板／復健名冊與「283 層倖存者互助會」海報，讓整個免費住宅計畫區更像真實運作的混亂避難點。

#### 4.2 住戶 NPC 行為與微互動升級（`Level13Residents.java`）
1. **緊閉房門「隔門對話不開門」（原文招牌體驗）**：
   - 在部分有住戶標記（但門緊閉）的公寓大門上，玩家右鍵敲門時（若未打算或先於推門，可採蹲下右鍵敲門或未開門前第一下敲門機制）播 `Level13Events.Sounds.KNOCK_MUFFLED`，門後傳出隔著牆的冷漠或偏執台詞（「別敲了，冰箱會幫我準備好一切」「是樓上 B.N.T.G. 派來趕人的嗎？」），不必每戶都見人就先感受到排外氣氛。
2. **房內住戶微動作與「倦怠度感知」台詞**：
   - 取消一成不變的完全呆站：讓一般樓層住戶生成後會對齊面對客廳開著的電視、沙發或桌子，並緩慢轉頭盯著闖入門口的玩家；
   - 依據玩家當前 `Level13Apathy.get(player)` 回應不同對白（低倦怠 `0..29` 冷漠驅趕「看什麼看，出去」；高倦怠 `65+` 語氣反常溫和或陰森認同「外面的樓層那麼累……留在自己這間房不好嗎？」）。
3. **283F 據點人員小幅巡視與灰色字閒聊**：
   - 讓 `survivor_283`、`bntg_rehab`、`realliance_medic` 在各自工作半徑 2～3 格內有自然面向變化與偶發極輕量灰色字閒聊（聊貸款額度、144F 又塌了一段、279 層昨天那位住了十年的先生不見了）。

#### 4.3 高倦怠心理微異常補強（原文註腳 3 & 4，走既有 `Level13Events` / `Level13Apathy`）
- 當玩家處於 **依戀期（`apathy >= 65`）**：
  - 在公寓房內轉頭後再看，低機率且不破壞重要道具地觸發「桌面小杯子／紙箱突然換成別的舊物或悄然消失」（走 `ServerState.track` 冷卻，對非玩家關鍵物品的場景物件做替換），同時客廳電視發出 `TV_STATIC` 並重播 **跟上一句一字不差的重播台詞**，強化「時間開始原地打轉」的心理壓迫。

#### 4.4 最終全量驗收與文件同步（絕對收尾標準）
1. **單元測試與守門全過**：
   - `./gradlew test --tests "dev.noclip.backrooms.level13.*"`
   - `./gradlew test --tests "*ArchitectureGuardTest*" --tests "*LevelBlocksTest*" --tests "*LevelPacksTest*"`
   - `./gradlew test -Plevels=atlas -PwriteAtlas`（核對 `level_13` 圖集 `0` 借用他層、`0` 紫黑格、`<= 8192`）。
2. **雙模式 1080p Gametest ＋ 7 張 QC 四聯圖回歸驗收**：
   - `./gradlew runClientGameTest -Plevels=13 -Pfullres`（涵蓋 `core`, `scenes`, `mechanics`, `events`, `upgrade_p1..p4`）
   - `./gradlew runClientGameTest -Plevels=13 "-Psections=scenes,events,upgrade_p1,upgrade_p2,upgrade_p3,upgrade_p4" -Pfullres -Pshaders`
   - 跑 `py -I tools/make_level13_qc_sheet.py` 重新產出 `qc_S00.jpg`～`qc_S06.jpg`，目檢確認 **7 張對照圖零走樣**；同時逐一檢視新戶型、裝門、浴室、公共洗衣間／販賣機與團塊災損層的雙模式 1080p 截圖，確認貼圖／光影自發光／門扇碰撞與高度全數正常。
3. **回寫文件**：
   - 更新 [docs/5-樓層/019b-Level13-溫水煮青蛙.md](./019b-Level13-溫水煮青蛙.md) 第九節實作紀錄與 [tasks/todo.md](../../tasks/todo.md)（完成後狀態維持標註「**待使用者親手實機試玩點頭**」）。

---

## 四、每階段通用 9 步 SOP 與驗證指令速查表

每個階段（Phase 1 → 2 → 3 → 4）請務必**單獨執行並過關再進下一階段**：

1. **先讀檔案再動手**：檢查 `Level13Blocks.java`、`Level13Plan.java`、`Level13ChunkGenerator.java`、`Level13Exits.java` 與 `Level13RichnessGuardTest.java`。
2. **註冊新 `l13_` 方塊與模型**：嚴守 `[0..16]` 座標與 `FLOOR_H = 5`（不撞進 `dy=4` 天花板燈），補齊 `en_us.json` 與 `zh_tw.json`。
3. **撰寫獨立階段貼圖腳本（不動舊 `make_level13_assets.py`）**：
   ```powershell
   py -I tools/make_level13_upgrade_p1.py
   py -I tools/resize_realistic.py
   py -I tools/make_level_block_drops.py
   ```
4. **更新規劃、生塊器或居民／事件邏輯**：注意 **`DOOR_WHITE` 必須先通過 `Level13Exits.doorExitKey` 碰撞測試**，絕不誤觸傳送門；且不影響 `Level13Scenes` 與 `Level13Outpost`。
5. **實作狀態與互動**：狀態全數走 `ServerState.track(...)`，共用 tick 統一併進 `Level13Events`，音效優先復用現有 `sounds/level13/` 83 支實錄 CC0 `.ogg`。
6. **更新並執行純 JUnit 測試 ＋ Richness Guard**：
   ```powershell
   ./gradlew test --tests "dev.noclip.backrooms.level13.*"
   ./gradlew test --tests "*ArchitectureGuardTest*" --tests "*LevelBlocksTest*" --tests "*LevelPacksTest*"
   ```
7. **更新單層圖集（Atlas）**：
   ```powershell
   ./gradlew test -Plevels=atlas -PwriteAtlas
   ```
8. **執行 1080p 雙模式視覺 QA 與 `S00`～`S06` QC 防回歸檢查**：
   ```powershell
   # 1) 原版光影 1080p（含 scenes 回歸與本階段新區段）
   ./gradlew runClientGameTest -Plevels=13 "-Psections=scenes,upgrade_p1" -Pfullres

   # 2) Complementary Unbound 光影 1080p
   ./gradlew runClientGameTest -Plevels=13 "-Psections=scenes,upgrade_p1" -Pfullres -Pshaders

   # 3) 重產 S00~S06 四聯圖確認零走樣
   py -I tools/make_level13_qc_sheet.py
   ```
   用讀圖工具實際打開新截圖與四聯對照圖檢查，確認無紫黑格、門無卡住、浴室與家具擺設自然。
9. **階段回報**：用大白話向使用者報告本階段解放／新增了哪些方塊與格局、測試結果及雙模式 1080p 截圖結論，確認沒問題再進下一階段。

---

## 五、可直接複製貼給新對話的開場指令範本

開一個新的對話時，直接把下面 **Phase 1 指令** 複製貼上去；每個階段驗收通過後，再依序貼後面的接續指令即可。

### 貼給新對話的「Phase 1 開場指令」

```text
請先完整閱讀以下四份檔案再開始動手：
1. CLAUDE.md
2. tasks/todo.md
3. docs/5-樓層/019b-Level13-溫水煮青蛙.md
4. docs/5-樓層/019b-Level13-溫水煮青蛙（公寓與公共空間擴充指南）.md

讀完後，請嚴格按照指南中「Phase 1：解放 15 種現成精品方塊至一般樓層 ＋ 修好浴室與公寓房門」與「每階段通用 9 步 SOP」執行 Phase 1（把目前只出現於 Level13Scenes/Outpost 的 l13_tv、door_white、wall_cabinet_white、swing_lamp、wicker_lamp、tab_curtain、laundry_basket、black_satchel、floor_shoes、outlet、crown_molding、smoke_detector、floor_linoleum_white、exit_sign_red 等現成方塊正式接進一般公寓與走廊；修掉浴室擺廚房流理台的問題並新增 l13_toilet、l13_bath_vanity、l13_towel_rack、l13_wardrobe、l13_bookshelf、l13_microwave、l13_radiator、l13_dinette_table；獨立腳本 tools/make_level13_upgrade_p1.py + resize_realistic + make_level_block_drops + 雙語翻譯 + 純測試 + Atlas + 雙模式 1080p 與 make_level13_qc_sheet.py 回歸檢查）。

特別提醒 Level 13 專屬紅線：
- 裝上公寓 DOOR_WHITE 時，必須先檢查並確保 Level13Exits.doorExitKey(...) 不會把一般公寓門誤判成出口傳送門！
- 必須同步升級 Level13RichnessGuardTest 並維持全綠；絕對不可影響 S00~S06 七張對照場景、283F Outpost、277F Michael 房、FLOOR_H=5（dy=4 天花板燈）與雙落點。
- 所有新註冊方塊 ID 以 l13_ 開頭；不可碰 level7/*、level8/*、level9/*、level10/*、level12/*，也不要 git commit。

在沒有完成所有單元測試、Atlas 檢查、S00~S06 QC 回歸與雙模式 1080p 截圖肉眼確認前，請不要跳到 Phase 2。完成 Phase 1 後用大白話向我匯報成果與截圖結果。
```

### 後續 Phase 2 / 3 / 4 接續指令（同一個新對話內使用）

- **進 Phase 2**：
  > `Phase 1 沒問題，請按照 docs/5-樓層/019b-Level13-溫水煮青蛙（公寓與公共空間擴充指南）.md 進入 Phase 2（實作 4 種公寓平面格局 STANDARD / FOYER_CLOSET / CRAMPED_STUDIO / WIDE_SUITE × 3 種生活階段 NEWLY_MOVED_IN / LANGUISHING / DECADE_VANISHED 變體，含少量餐盒／倒杯／舊書堆 props）。寫進 tools/make_level13_upgrade_p2.py，補齊 Level13ApartmentsTest 與 Level13RichnessGuardTest 驗證、Atlas、QC 對照回歸與雙模式 1080p 截圖檢查再回報。`

- **進 Phase 3**：
  > `Phase 2 沒問題，請按照指南進入 Phase 3（補上公寓門牌與電梯樓層指示、走廊消防箱／垃圾槽／配電箱、替換部分非核心公寓格為洗衣間／製冰販賣機凹室／物業儲藏間／郵箱大廳 4 種公共機能空間，並以去網格化團塊塌陷＋再聯盟搜救噴漆／警戒帶重做 140F–155F 災損層）。寫進 tools/make_level13_upgrade_p3.py，確認 Level13LayoutTest（災損比例、樓梯連通與 <4ms 效能）全綠，跑完 Atlas、QC 回歸與雙模式 1080p 截圖檢查。`

- **進 Phase 4**：
  > `Phase 3 沒問題，請按照指南進入 Phase 4（延伸 283F 外圍再聯盟氛圍細節、為住戶 NPC 實作緊閉房門隔門敲門對話／依倦怠值變化之對白與自然面向＋283F 據點人員微交談、於高倦怠期 65+ 強化舊物消失與電視重播心理連動；最後完成全套單元測試、Atlas、make_level13_qc_sheet.py 與雙模式 1080p 全段總驗收，並同步回寫 docs/5-樓層/019b-Level13-溫水煮青蛙.md 與 tasks/todo.md）。`
