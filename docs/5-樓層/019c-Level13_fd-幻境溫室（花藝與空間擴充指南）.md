# Level 13_fd 幻境溫室（Vitrum Madness）— 花藝與空間超級擴充指南

> **用途**：這份文件是一份「可直接交給全新對話執行」的 Level 13_fd **Bug 修復 ＋ 花藝植物庫大擴充 ＋ 六大空間 × 3 變體（18 種場景）＋ 生態與雙模式光影精修**施工書。
> **為什麼需要這份升級？** 目前 Level 13_fd 的核心系統（35 顆 `l13f_` labPBR 方塊、21 支 CC0 音效、方案 C 三巨景幻境、紊亂橙昏與杏仁雨、ω-苦杏仁苷延遲劇毒、溫室葉須蟲 `Phyllodoce`）已經完成，但程式碼體檢抓出了 **4 個實際 Bug** 與 **2 個大短板**：
> - **【Bug 1 — 主長廊死碼】**：`corridorBlock`（5 格寬 `14..18`）先把外緣 `14/18` 畫成玻璃牆直接 `return`，導致底部「在非中央格擺花和活動折疊椅」永遠執行不到，佔全層 56% 的主長廊裡其實**一株花、一張椅子都沒有**！
> - **【Bug 2 — 已註冊方塊漏擺】**：`l13f_blank_painting`（空白花店牆畫）與 `l13f_planter_curb`（花槽石緣）在生成器裡**一顆都沒放**；
> - **【Bug 3 — 花店櫃檯變灰石頭】**：空白花店中央櫃檯（`dy=1`）用了 `SUB_WHITE`，經過 `stateAt` 後變成灰色的甲板底石 `l13f_underdeck_stone`；
> - **【Bug 4 — 原版鐵欄杆外洩】**：`MACHINE_WALL` 與 `GHOST_OUTPOST` 的 `BARS`（`Blocks.IRON_BARS`）在 `stateAt` 漏掉轉換，直接把原版鐵欄杆放進世界；
> - **【短板 1 — 溫室只有 2 種植物方塊】**：規劃的 7 種植物在 `stateAt` 被全壓縮成 `l13f_toxic_flora` 和 `l13f_flower_pot_lush`；
> - **【短板 2 — 六種空間全都單一模板】**：缺少 7 格真花壇長廊、宴會婚禮／圓桌／散場變體、木板封死機房、懸藤斜拉橋、封閉避境花店與複製感空殼前哨。
>
> 本企劃分 **4 個階段** 完成：**Phase 1（一次修掉 4 個 Bug ＋ 7 格真花槽長廊 ＋ 植物花藝方塊大擴充）→ Phase 2（6 大核心空間 × 3 變體 = 18 種場景全面翻新）→ Phase 3（空間微氛圍聯動 ＋ 葉須蟲走廊生態升級 ＋ 文獻與微事件精修）→ Phase 4（巨景與 Sodium 光影載入精修 ＋ 18 變體全量測試與雙模式 QA）**。

---

## 一、開工前必讀與紅線（新對話第一步先檢查）

在動任何程式碼或貼圖之前，請先完整閱讀：
1. [CLAUDE.md](../../CLAUDE.md) 與 [tasks/todo.md](../../tasks/todo.md)
2. Level 13_fd 主設計書：[docs/5-樓層/019c-Level13_fd-幻境溫室.md](./019c-Level13_fd-幻境溫室.md)
3. 同系列擴充規範參考：[019b-Level13-溫水煮青蛙（公寓與公共空間擴充指南）.md](./019b-Level13-溫水煮青蛙（公寓與公共空間擴充指南）.md)、[016-Level9-黑暗郊區（寫實建築與據點擴充指南）.md](./016-Level9-黑暗郊區（寫實建築與據點擴充指南）.md)

### 絕對不能踩的專案與 Level 13_fd 專屬紅線

| 紅線項目 | 具體規定與 Level 13_fd 專屬原因 |
| :--- | :--- |
| **不動無關檔案與另一版 Level 13** | **絕對不要碰 `level13/*`（Wikidot 版溫水煮青蛙）**、`level7/*`、`level8/*`、`level9/*`、`level10/*` 等其他樓層，也不要擅自 `git commit` / `git push`。 |
| **ID 前綴強制 `l13f_`** | 所有新註冊方塊／物品 ID 一律必須以 `l13f_` 開頭（絕不可與 `l13_` 撞名）；寫入前先查 [Level13FdBlocks.java](../../src/main/java/dev/noclip/backrooms/level13_fd/Level13FdBlocks.java)（現已有 35 顆）。 |
| **CC-BY-NC 版權禁令 ＋ 雙套貼圖** | 維基原文配圖含 `CC-BY-NC`，**絕不可拿任何維基圖片當遊戲貼圖或進資源包**！所有新貼圖必須由 `tools/.cache/ambientcg/` 內的 CC0 紋理或純程式合成，同時產出 `base` 與 `realistic`（含 `_n.png` / `_s.png`），整格 `128x128`、道具 `64x64`，模型座標嚴格 `[0..16]`。 |
| **分期獨立貼圖腳本** | 不要覆蓋既有 `tools/make_level13_fd_assets.py`、`make_level13_fd_audio.py`、`make_level13_fd_lang.py`；新增素材一律放進獨立腳本 `tools/make_level13_fd_upgrade_p1.py` ～ `p2.py`，每次跑完執行 `py -I tools/resize_realistic.py`、`py -I tools/make_level_block_drops.py`（可帶走花藝／盆栽／椅子列入 `KEEP`），補齊 `en_us.json` 與 `zh_tw.json`。 |
| **嚴守浮空無支柱與 6 大結構不變性** | 1. **`DECK_Y = 128` 浮空無支撐**：`y < 126` 與 `y > 137` 必須全為純空氣（`AIR`）；`SKY_BRIDGE` 中央 3 格底襯（`dy = -2, -1`）必須鏤空以俯瞰霧淵；<br>2. **`FLOWER_SHOP` 強制零玻璃**：不可含任何 `Blocks.GLASS` 或透明玻璃方塊（否則無法合法阻斷幻境）；<br>3. **`GHOST_OUTPOST` 強制零床鋪**：不可含任何 ID 帶 `bed` 的方塊（維持無人空殼副本）；<br>4. **`MACHINE_WALL` 外圈可走、內核封死**：保留 `lz=10, lx=10..22` 可通行，核心 `13..19` 的 `dy=1..2` 完全封死；<br>5. **`Level13FdPlan.safeVisitPosition` 座標不可堵塞**：`CORRIDOR`/`SKY_BRIDGE` `(16.5,129,16.5)`、`BANQUET` `(16.5,129,9.5)`、`MACHINE_WALL` `(16.5,129,10.5)`、`FLOWER_SHOP`/`GHOST_OUTPOST` `(16.5,129,12.5)`；<br>6. **外牆／拱頂／橋面玻璃皆須不可破壞（`destroyTime = -1.0F`）**。 |
| **保護既有逃生出口、文獻、實體與效能** | 不可破壞每 `4×4` 區保底的 `STONE_PATH_ANOMALY`（Level 1）、`ROOF_BREACH`（`-13`）、`WHITE_THRESHOLD`（`14`）、3 套 `LORE_PAGE`、多人錯開 `300–500` 格落點、方案 C 三巨景渲染與 `monsters/phyllodoce` 葉須蟲；區塊查詢必須維持 **`< 4 ms`/chunk**，伺服器狀態一律 `ServerState.track(...)`，共用 tick 併進單一 `Level13FdEvents`（不新增 `END_SERVER_TICK`），每次改貼圖必跑 `./gradlew test -Plevels=atlas -PwriteAtlas`。 |

---

## 二、Level 13_fd 現況程式碼診斷與升級接點

| 問題／檔案 | 確切位置與現況 | 解決階段 |
| :--- | :--- | :--- |
| **Bug 1：主長廊放花／放椅死碼**<br>`Level13FdChunkGenerator.java` | `corridorBlock`（L150–206）只有 5 格寬（`14..18`）；L172 已先把 `14`/`18` 畫成玻璃牆直接 `return`，導致 L201 `if (dy == 1 && !centerAxis)` **永遠為 false**，長廊內毫無花草與椅子，花槽土被壓在牆下。 | Phase 1 |
| **Bug 2：已註冊方塊漏擺**<br>`Level13FdBlocks.java` | `BLANK_PAINTING`（L119）全專案零引用；`PLANTER_CURB` 從未真正擺出。 | Phase 1 |
| **Bug 3：花店櫃檯變成灰石塊**<br>`Level13FdChunkGenerator.java` | `flowerShopBlock`（L395）中央櫃檯填 `SUB_WHITE`（`dy=1`），但 `stateAt`（L543）把 `dy=1` 的 `SUB_WHITE` 轉成 `UNDERDECK_STONE`。 | Phase 1 |
| **Bug 4：原版鐵欄杆外洩**<br>`Level13FdChunkGenerator.java` | `BARS`（`Blocks.IRON_BARS`，L316 & L429）在 `stateAt` 沒有轉換，直接以原版方塊生成。 | Phase 1 |
| **植物單調（僅 2 顆）**<br>`Level13FdChunkGenerator.java` | `stateAt`（L572–575）把 7 種規劃植物全壓成 `TOXIC_FLORA` 與 `FLOWER_POT_LUSH`。 | Phase 1 |
| **六大空間全為單一模板**<br>`Level13FdPlan.java` & Generator | `CORRIDOR`、`BANQUET`、`MACHINE_WALL`、`SKY_BRIDGE`、`FLOWER_SHOP`、`GHOST_OUTPOST` 皆無變體；且 `BANQUET` 缺花藝桌飾／白布幔、`MACHINE_WALL` 內部是亂數馬賽克方塊、`FLOWER_SHOP` 四面全開大洞。 | Phase 2 |
| **空間氛圍／葉須蟲生態聯動**<br>`Level13FdEvents.java` & `Spawns` | 長廊修好後 `PLANTER_DEEP` 終於出現在走道兩側，需確認葉須蟲生成／潛伏與分區聲景聯動。 | Phase 3 |
| **光影區塊未載完拍圖**<br>`Level13FdClientTest.java` | B14 記錄 `0001_l13fd_banquet.png` 於 Complementary 光影下右側區塊尚在載入。 | Phase 4 |

---

## 三、四階段超級擴充與改進步驟

---

### Phase 1：修復 4 項 Bug ＋ 升級 7 格寬真花槽長廊 ＋ 植物花藝方塊庫大擴充

**目標**：一口氣清掉所有死碼／漏擺／原版鐵欄杆 Bug，把佔比 56% 的空玻璃長廊改造為真正**走道兩側種滿花卉與擺著折疊椅的 7 格溫室主道**，並把植物方塊庫從 2 種一口氣擴充到 10+ 種！

#### 1.1 徹底修復主長廊死碼 Bug（5 格 → 7 格真花槽溫室主道）
- 改造 `corridorBlock`（並檢查與 `BANQUET`、`MACHINE_WALL`、`SKY_BRIDGE`、`FLOWER_SHOP`、`GHOST_OUTPOST` 跨格接口 `lx=0/31, lz=0/31` 完全密合不漏風！）：
  - **外推玻璃牆至 `13` / `19`**（淨寬 5 格、總寬 7 格：`13..19`）；
  - **`14` / `18` 格為真正室內花壇帶**：`dy=0` 鋪 `PLANTER_SOIL` / `PLANTER_DEEP`（偶爾點綴石質邊條 **`l13f_planter_curb`**），`dy=1` 依確定性雜湊茂密長出多樣花卉、立式蕨樹，或留小段硬鋪放置白色活動折疊椅（`EVENT_CHAIR`）；
  - **`15..17` 格維持 3 格寬不平石板主道**（`STONE_PATH`＋每 4×4 區保底 `STONE_PATH_ANOMALY` 逃生石板），確保疾跑絆倒機制與暢通視野；
  - 屋簷弧形鋼骨（`dy=5..7`）加密懸吊彩色 LED 燈串（每 4 格一組），保持溫馨浪漫與孤獨高空的反差。

#### 1.2 修復另外 3 個 Bug
1. **空白花店補掛 `l13f_blank_painting` ＋ 專屬木櫃檯**：在 `FLOWER_SHOP` 內壁（`dy=2..3`）掛上多幅 `l13f_blank_painting`；將中央櫃檯從 `SUB_WHITE` 換成專屬木質櫃檯 **`l13f_shop_counter`**（絕不再變灰石塊）。
2. **正式啟用 `l13f_planter_curb`**：用在新 7 格走廊花槽轉角、宴會廳四角花槽與觀景凹室邊界。
3. **消滅外洩的原版 `Blocks.IRON_BARS`**：新增 **`l13f_steel_grate`**（不可破壞工業暗鋼格柵，64px + labPBR），於 `stateAt` 全面替換 `BARS`。

#### 1.3 溫室植物與花藝方塊庫大擴充（約 10 顆新 `l13f_` 方塊，64px + labPBR）
- **垂直／懸吊層次（打破只有地面花草的扁平感）**：
  - `l13f_hanging_vine`（從鋼骨拱頂垂落的層疊翠綠藤蔓，無碰撞不擋頭）
  - `l13f_hanging_basket`（吊在屋簷橫桿下的繽紛垂掛花籃）
  - `l13f_flower_arch`（貼合拱形鋼骨的婚禮花卉拱條）
- **多樣花卉與盆景（豐富 `stateAt` 映射，不再只剩 2 顆）**：
  - `l13f_tall_fern`（修長兩格或高挑盆栽蕨樹／溫室棕櫚，擺放在角落與休憩凹室）
  - `l13f_rose_cluster`（柔粉／象牙白玫瑰花叢）
  - `l13f_hydrangea_bush`（淡紫／粉藍繡球花叢）
  - *(保留 `l13f_toxic_flora` 帶有獨特妖豔微光澤，讓玩家能從萬花叢裡分辨並猶豫是否採食劇毒花朵！)*
- **花店／格柵／櫃檯必補方塊**：
  - `l13f_steel_grate`（替換原版 `IRON_BARS`）
  - `l13f_shop_counter`（空白花店暖木收銀與包裝櫃檯）
  - `l13f_empty_vase` & `l13f_watering_can`（透明玻璃空花瓶／銅製長嘴澆水壺，可納入 `KEEP` 帶走！）

#### 1.4 Phase 1 腳本與驗證
- 新增 `tools/make_level13_fd_upgrade_p1.py`（全 CC0/程式生成，零維基 NC 圖），跑 `resize_realistic.py` & `make_level_block_drops.py`。
- 升級 `Level13FdRichnessGuardTest`：**明確斷言 `CORRIDOR` 的 `dy=1` 實際出現花草與折疊椅（徹底根治死碼）、無原版 `IRON_BARS` 洩漏、`BLANK_PAINTING` 與 `PLANTER_CURB` 皆實際出現在世界中**，且維持 `FLOWER_SHOP` 零玻璃、`GHOST_OUTPOST` 零床、浮空無支柱與 `< 4 ms`/chunk；跑 Atlas 與雙模式 1080p `upgrade_p1` 截圖目檢。

---

### Phase 2：六大核心空間全面升級為「每種 3 變體（共 18 種場景）」

**目標**：在 `Level13FdPlan` 新增確定性函式 `spaceVariant(seed, cellX, cellZ)`（回傳 `0, 1, 2`），幫 6 種核心空間各打造 3 個視覺截然不同、極具敘事張力的精緻變體（嚴守 `safeVisitPosition`、花店零玻璃、前哨零床鋪與機房外圈可走）。

#### 2.1 六大空間 × 3 變體完整藍圖（18 種場景）

1. **`CORRIDOR`（主溫室長廊，56% — ×3 變體）**
   - **V0 — 經典雙側花壇彩燈廊**：兩側 `14/18` 花槽交錯種植玫瑰、繡球、蕨類與毒花，間歇折疊椅，屋簷彩色 LED 燈串清晰連續。
   - **V1 — 婚禮懸藤花藝拱廊**：頭頂密集架設 `l13f_flower_arch`、垂掛 `l13f_hanging_vine` 與 `l13f_hanging_basket`，營造過度浪漫卻空無一人的婚禮迎賓長道。
   - **V2 — 雙側觀景休憩凹室廊**：長廊中段向兩側外拓 `2` 格寬的小型玻璃觀景台，擺放朝窗活動桌椅與高大蕨樹（誘發玩家坐下停步凝視窗外，自然觸發方案 C「幻境」）。

2. **`BANQUET`（活動宴會寬廳，15% — ×3 變體）**
   - **V0 — 婚禮長桌盛宴廳**：白布長桌擺滿專屬花藝燭台 **`l13f_table_centerpiece`**、銀杯與《零日後》毒剩菜盤（`LEFTOVER_PLATE`），上方懸掛半透明白紗布幔 **`l13f_drape_canopy`** 與花拱。
   - **V1 — 圓桌酒會與香檳塔廳**：改置 4 組獨立白布小圓桌與折疊椅，一側設置香檳杯塔／甜點檯 **`l13f_champagne_stand`** 與空白演講架。
   - **V2 — 散場凌亂派對廳**：部分折疊椅歪斜偏移、屋頂彩燈一半熄滅一半閃爍，桌上剩菜微冷且地板零星花瓣，呈現「盛大活動剛剛散場卻找不到任何賓客」的強烈孤寂感。

3. **`MACHINE_WALL`（封閉機房段，10% — ×3 變體）**
   - **V0 — 玻璃隔斷恆溫鍋爐房**：消滅原本亂數馬賽克方塊！核心 `13..19` 改為結構化布置的雙座恆溫鍋爐 **`l13f_boiler_core`**、整齊平行銅管、儀表閥板 **`l13f_gauge_panel`** 與暗紅警示燈。
   - **V1 — 原文全木板封死機房**：四面全用 `l13f_machine_board` 封死無大窗，僅在眼高以上 `dy=3` 開一排 `l13f_steel_grate` 透出內部紅光與沉重低鳴，忠實還原原文「木板牆阻擋」。
   - **V2 — 過熱滲水冷卻機組**：玻璃後滿佈散熱風扇通風口，周邊地板出現無阻礙冷凝水窪貼片 **`l13f_floor_puddle`**，配合 Phase 3 的蒸氣粒子與高頻震動。

4. **`SKY_BRIDGE`（懸空玻璃觀景橋，10% — ×3 變體）**
   - **V0 — 透明十字觀景橋**：維持經典腳下全透明 `l13f_bridge_glass`（底襯鏤空直視霧淵）。
   - **V1 — 斜拉鋼骨懸藤長橋**：兩側加高白色斜拉鋼桁架＋頂端垂藤＋細碎彩燈，打造漂浮雲海中的華美空中走廊。
   - **V2 — 深淵靜思觀景座**：橋段側邊緊貼玻璃放兩張對望霧淵的活動椅與一盆高蕨，把高空孤獨與巨物恐懼感推向極致。

5. **`FLOWER_SHOP`（空白花店，6% — ×3 變體，強制維持零玻璃全封閉）**
   - **強化安全屋包覆感**：把原本四面開 3 格大洞改成「收窄為 2 格寬木框出入口、其餘封實木牆」，走進來真正有隔絕外界玻璃與幻境的安心感！
   - **V0 — 繁茂鮮花零售店**：三層花架擺滿多色花卉、盆栽、空白像素價籤與中央 `l13f_shop_counter`。
   - **V1 — 空白花藝包裝工坊**：木質長檯、空玻璃花瓶、澆水壺與懸掛的倒吊乾燥花束 **`l13f_dried_bouquet`**。
   - **V2 — 像素化詭異畫廊花店**：四壁密集懸掛大小錯落的 **`l13f_blank_painting`** 與大片模糊像素空白價籤牆，中央只孤零零擺著一盆盛開高花。

6. **`GHOST_OUTPOST`（空殼廢棄前哨站，3% — ×3 變體，強制維持零床鋪）**
   - **V0 — 無人空殼檢查哨**：沙包掩體、積灰空金屬貨架 **`l13f_empty_shelf`**、沒通電假無線電 **`l13f_dead_radio`** 與空白紀錄板。
   - **V1 — 空白測繪觀測室**：翻倒折疊椅、整疊空白圖紙、空採樣瓶與無字白板。
   - **V2 — 複製空箱中繼庫**：兩側整齊堆滿一模一樣、貼著空白標籤且全空的金屬物資箱，完美呈現「溫室拙劣複製出的人類前哨空殼」。

#### 2.2 Phase 2 新增方塊清單（約 11 顆 `l13f_` 方塊，64px + labPBR）
- **宴會廳**：`l13f_table_centerpiece`（花藝燭台桌飾）、`l13f_drape_canopy`（懸掛半透明婚禮白布幔）、`l13f_champagne_stand`（香檳杯塔／甜點檯）
- **機房段**：`l13f_boiler_core`（溫室恆溫鍋爐機體）、`l13f_gauge_panel`（帶微亮指示燈的工業儀表板）、`l13f_floor_puddle`（超薄冷凝水窪貼片）
- **空白花店**：`l13f_dried_bouquet`（倒掛乾燥花束）
- **空殼前哨**：`l13f_empty_shelf`（積灰空金屬物資架）、`l13f_dead_radio`（沒接電的假軍用無線電）、`l13f_folded_chair`（翻倒/摺疊白色活動椅）、`l13f_blank_sheet_stack`（空白圖紙／檔案堆）

#### 2.3 Phase 2 腳本與驗證
- 新增 `tools/make_level13_fd_upgrade_p2.py`，執行 `resize_realistic.py` & `make_level_block_drops.py`。
- 確保 `Level13FdLayoutTest` 與 `Level13FdRichnessGuardTest` 全綠，特別核對 `safeVisitPosition`、花店零玻璃、前哨零床、機房 `lz=10` 可通行與 `< 4 ms`/chunk；拍 `upgrade_p2` 雙模式 1080p 截圖目檢各空間代表性變體。

---

### Phase 3：空間微氛圍聯動 ＋ 葉須蟲走廊花槽生態升級 ＋ 微事件精修

**目標**：讓修復後的 7 格花壇走廊與 18 種空間變體不只是靜態佈景，而是真正和聲景、粒子、微事件及唯一實體「溫室葉須蟲（`Phyllodoce`）」產生呼吸感。

#### 3.1 分區粒子與聲景聯動（全數併入單一 `Level13FdEvents`）
- **`FLOWER_SHOP` 室內庇護感**：走進無外窗花店時，室外雨聲／風聲自然沉悶壓低，凸顯「逃進花店擋住幻境」的聽覺反差；並讓微事件 #12「鏡面像素噪點」精準偵測周圍真正的 **`l13f_blank_painting`**。
- **`MACHINE_WALL`（尤其 V2 過熱冷卻）**：靠牆時觸發低頻馬達共振與細微白霧蒸氣粒子自 `l13f_steel_grate` 逸出。
- **`BANQUET`**：偶爾在殘羹長桌／香檳檯旁升起極淡暖色熱氣粒子與短暫遠方派對回音。
- **`SKY_BRIDGE`**：橋下濃霧深淵偶爾緩慢飄升半透明薄霧粒子，拉大腳下百格空虛感。
- **所有冷卻與狀態一律使用 `ServerState.track(...)`**，優先復用既有 `sounds/level13_fd/` 21 支 CC0 音檔。

#### 3.2 溫室葉須蟲（`Phyllodoce`）走廊花槽生態升級
- 因為 Phase 1 修復了走廊死碼，現在 **`PLANTER_DEEP` 深花槽** 真的會出現在全層佔比 56% 的 7 格花壇走廊兩側！
- 檢查並微調 `Level13FdSpawns.java`：確認葉須蟲能在走廊兩側深花槽自然潛伏、探出觸鬚、偶爾緩慢爬出來啃食旁邊的 **`l13f_toxic_flora`** 並在玩家走近時縮回躲避，同時維持原本極低稀有度（至多同時 3 隻）不破壞孤獨氛圍，保留空罐無傷捕捉／意外寬容／重傷 3 秒靜止預警暴增追殺。

#### 3.3 文獻與出口微調
- 核對 3 套 `LORE_PAGE`（毒理觀察手記／荒島備忘／零日後手帳）在新變體的 `BANQUET`、`MACHINE_WALL`、`GHOST_OUTPOST` 中皆安全擺在桌面或閱讀檯上、無懸空或被覆蓋；
- 核對每 `4×4` 區保底的 `STONE_PATH_ANOMALY`（Level 1 出口）與 `ROOF_BREACH`（`-13`）、`WHITE_THRESHOLD`（`14`）在全部 18 種變體下都清晰可見、可正常互動觸發。

---

### Phase 4：巨景與 Sodium 光影精修 ＋ 18 變體全量測試與總驗收

**目標**：解決前次 B14 驗收留下的光影背景載入拍圖小遺憾，建立涵蓋全部 **6 空間 × 3 變體 = 18 種場景** 的自動化守門測試，並完成最終雙模式 1080p 總驗收。

#### 4.1 修復光影區塊未載完問題 & 方案 C 巨景複檢
- 在 `Level13FdClientTest` 的 `settleAndShoot` 內針對 Iris + Sodium 模式加長區塊渲染等待（避免如先前 `0001_l13fd_banquet.png` 右側背景還在載入）。
- 針對新的 **7 格花壇走廊**、**V2 觀景休憩凹室**與 **V1/V2 懸空觀景橋**，在無光影與 Complementary Unbound 光影雙模式下實拍並檢查方案 C 三種巨景（巨花海／母體穹頂／霧下海洋沙漠）＋橙色入夜的構圖與通透度，確認花藤與鋼骨不遮死巨景輪廓、光影下彩色 LED 燈串仍清楚發亮。

#### 4.2 新增 `Level13FdVariantsTest.java` 與全量驗證門
1. **純 JUnit 全量驗證**（涵蓋 **6 空間 × 3 變體 = 18 種組合**）：
   - 每個變體至少生成 `>= 6` 種相異非空氣方塊、無浮空物品；
   - **`CORRIDOR` 全變體 `dy=1` 實際包含花草與活動折疊椅**（確保死碼 Bug 絕不復發）；
   - **`BLANK_PAINTING`、`PLANTER_CURB`、`l13f_shop_counter` 全數出現**；
   - **零原版 `Blocks.IRON_BARS` 洩漏**；
   - `FLOWER_SHOP` 全 3 變體零玻璃、`GHOST_OUTPOST` 全 3 變體零床、`MACHINE_WALL` 全 3 變體外圈可走且內核封死、`safeVisitPosition` 全 18 種組合皆可安全站立、浮空無底部支柱；
   - **效能守門**：64 區塊平均查詢維持 **`< 4 ms`/chunk**。
2. **執行所有 Gradle 驗證門**：
   ```powershell
   ./gradlew test --tests "dev.noclip.backrooms.level13_fd.*"
   ./gradlew test --tests "*ArchitectureGuardTest*" --tests "*LevelBlocksTest*" --tests "*LevelPacksTest*"
   ./gradlew test -Plevels=atlas -PwriteAtlas
   ./gradlew runClientGameTest -Plevels=13_fd -Pfullres
   ./gradlew runClientGameTest -Plevels=13_fd -Pfullres -Pshaders
   ```
3. **目檢截圖並更新紀錄**：
   - 逐一打開 1080p 原版與光影截圖確認零紫黑格、貼圖細緻不重複、光影明亮協調、葉須蟲正常潛伏；
   - 回寫 [docs/5-樓層/019c-Level13_fd-幻境溫室.md](./019c-Level13_fd-幻境溫室.md) 第十節實作紀錄與 [tasks/todo.md](../../tasks/todo.md)（維持標註「待使用者親手實機試玩點頭」）。

---

## 四、每階段通用 9 步 SOP 與驗證指令速查表

每個階段（Phase 1 → 2 → 3 → 4）請務必**單獨執行並過關再進下一階段**：

1. **先讀檔案再動手**：核對 `Level13FdBlocks.java`、`Level13FdPlan.java`、`Level13FdChunkGenerator.java` 與 `Level13FdRichnessGuardTest.java`。
2. **設計與註冊新 `l13f_` 方塊與模型**：嚴守 `[0..16]` 座標與玻璃不可破壞性，補齊 `en_us.json` 與 `zh_tw.json`。
3. **撰寫獨立階段貼圖腳本（禁止用維基 NC 圖片，不動舊腳本）**：
   ```powershell
   py -I tools/make_level13_fd_upgrade_p1.py
   py -I tools/resize_realistic.py
   py -I tools/make_level_block_drops.py
   ```
4. **修改生成器／空間變體／微事件／葉須蟲生成邏輯**：確保所有既有出入口、文獻紙頁與 `safeVisitPosition` 零碰撞。
5. **實作狀態與互動**：狀態全數走 `ServerState.track(...)`，共用 tick 併入 `Level13FdEvents`。
6. **撰寫與執行純 JUnit 測試（含 `Level13FdRichnessGuardTest` & `Level13FdVariantsTest`）**：
   ```powershell
   ./gradlew test --tests "dev.noclip.backrooms.level13_fd.*"
   ./gradlew test --tests "*ArchitectureGuardTest*" --tests "*LevelBlocksTest*" --tests "*LevelPacksTest*"
   ```
7. **更新單層圖集（Atlas）**：
   ```powershell
   ./gradlew test -Plevels=atlas -PwriteAtlas
   ```
8. **執行 1080p 雙模式視覺 QA**：
   ```powershell
   # 1) 原版光影 1080p
   ./gradlew runClientGameTest -Plevels=13_fd -Pfullres

   # 2) Complementary Unbound 光影 1080p
   ./gradlew runClientGameTest -Plevels=13_fd -Pfullres -Pshaders
   ```
   用讀圖工具實際打開新截圖檢查，確認無紫黑格、無原版方塊外洩、無區塊未載完穿幫、巨景清晰。
9. **階段回報**：用大白話向使用者報告本階段修了哪些 Bug、新增了哪些植物／空間變體、測試結果與雙模式 1080p 截圖觀察結論，確認沒問題再進下一階段。

---

## 五、可直接複製貼給新對話的開場指令範本

開一個新的對話時，直接把下面 **Phase 1 指令** 複製貼上去；每個階段驗收通過後，再依序貼後面的接續指令即可。

### 貼給新對話的「Phase 1 開場指令」

```text
請先完整閱讀以下四份檔案再開始動手：
1. CLAUDE.md
2. tasks/todo.md
3. docs/5-樓層/019c-Level13_fd-幻境溫室.md
4. docs/5-樓層/019c-Level13_fd-幻境溫室（花藝與空間擴充指南）.md

讀完後，請嚴格按照指南中「Phase 1：修復 4 項 Bug ＋ 升級 7 格寬真花槽長廊 ＋ 植物花藝方塊庫大擴充」與「每階段通用 9 步 SOP」執行 Phase 1（修復 corridorBlock 死碼 Bug 並升級為 7 格真花槽長廊、在 FLOWER_SHOP 補掛 BLANK_PAINTING 並將櫃檯換為 l13f_shop_counter、正式啟用 PLANTER_CURB、新增 l13f_steel_grate 消滅外洩原版 IRON_BARS、並擴充垂藤／花籃／花拱門／高大蕨樹／玫瑰／繡球／空花瓶／澆水壺等 ~10 顆 l13f_ 花藝與道具方塊；獨立腳本 tools/make_level13_fd_upgrade_p1.py + resize_realistic + make_level_block_drops + 雙語翻譯 + 純測試 + Atlas + 雙模式 1080p 截圖目檢）。

特別提醒 Level 13_fd 專屬紅線：
- 所有新方塊與物品 ID 必須以 l13f_ 開頭，絕不可碰 Wikidot 版 level13/* 或其他樓層，也不要 git commit。
- 維基原文圖片含 CC-BY-NC，貼圖一律只用 tools/.cache/ambientcg/ CC0 材質或純程式生成。
- 必須維持 DECK_Y=128 浮空無支柱、FLOWER_SHOP 零玻璃、GHOST_OUTPOST 零床鋪、MACHINE_WALL 外圈可走內核封死、safeVisitPosition 暢通、玻璃不可破壞，以及區塊查詢 < 4ms/chunk。

在沒有完成所有單元測試、Atlas 檢查與雙模式 1080p 截圖肉眼確認前，請不要跳到 Phase 2。完成 Phase 1 後用大白話向我匯報成果與截圖結果。
```

### 後續 Phase 2 / 3 / 4 接續指令（同一個新對話內使用）

- **進 Phase 2**：
  > `Phase 1 沒問題，請按照 docs/5-樓層/019c-Level13_fd-幻境溫室（花藝與空間擴充指南）.md 進入 Phase 2（為 6 大核心空間 CORRIDOR / BANQUET / MACHINE_WALL / SKY_BRIDGE / FLOWER_SHOP / GHOST_OUTPOST 各打造 3 個變體共 18 種場景，含 ~11 顆宴會／機房／花店／空殼前哨專屬 l13f_ 道具；特別將花店出入口收窄為封閉安全屋包覆感、機房 V0 改為結構化鍋爐與 V1 全木板封死）。寫進 tools/make_level13_fd_upgrade_p2.py，跑完掉落物、雙語翻譯、純測試、Atlas 與雙模式 1080p 截圖檢查再回報。`

- **進 Phase 3**：
  > `Phase 2 沒問題，請按照指南進入 Phase 3（於單一 Level13FdEvents 補上花店悶聲屏障、過熱機房蒸氣、宴會餘溫粒子與觀景橋霧氣；核對 Level13FdSpawns 讓溫室葉須蟲自然於 7 格走廊深花槽潛伏探頭並啃食毒植；並確認全部 3 套 LORE_PAGE 與出口石板／破口／門檻在 18 變體下皆清晰可互動）。跑完測試、Atlas 與雙模式 1080p 截圖檢查再回報。`

- **進 Phase 4**：
  > `Phase 3 沒問題，請按照指南進入 Phase 4（加強 Level13FdClientTest 光影區塊等待避免右側未載完、複檢新走廊與觀景橋下的方案 C 三巨景與橙色入夜、建立驗證全部 18 種組合與死碼回歸的 Level13FdVariantsTest，最後跑完所有單元測試、Atlas 與雙模式 1080p 全段 QA，並同步回寫 docs/5-樓層/019c-Level13_fd-幻境溫室.md 與 tasks/todo.md）。`
