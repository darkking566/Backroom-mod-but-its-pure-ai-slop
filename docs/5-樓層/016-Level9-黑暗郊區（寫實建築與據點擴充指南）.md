# Level 9 黑暗郊區（Darkened Suburbs）— 寫實建築與據點擴充指南

> **用途**：這份文件是一份「可直接交給全新對話執行」的 Level 9 寫實建築、據點翻新與環境擴充施工書。
> **為什麼需要這份升級？** 目前 Level 9 的基底質感與怪物生態已經非常強（34 顆 `l9_` 材質方塊＋全套 128px labPBR 貼圖、霧效去飽和＋鈉燈暖光區、25 種專屬與改規實體皆已接好），但**建築結構與家具仍有幾個明顯重複與原版拼裝處**：
> - **民宅全部是「單層＋同一套 3 間房格局」**：缺少雙層住宅、浴室與完整廚房，庭院小物（信箱／水桶／烤肉架）也還用原版柵欄／煉藥鍋／熔爐硬拼；
> - **六大據點共用同一個 `22×12` 單層矩形盒子**：`Site 9.3`、`第九醫療中心`、`鄉村小屋`、`A.E.G. 小站`、`Site 9.4 廢墟`、`食人者假據點` 套在同一個建築殼裡，內部幾乎全用深橡木板、釀造台、煉藥鍋、音符盒、石英塊與遮光玻璃；
> - **後排變形怪屋缺關鍵種類與專屬貼圖**：「兩棟互卡」、「像超市／畫廊／市政廳的畸形屋」、「住宅排廢棄據點」還沒做；既有的蛹屋、肢團巢屋、遊樂場、17 世紀老屋、機場航廈大多還在用原版蜂巢／地獄岩／石英塊／方解石；
> - **沒有 `sounds/level9/` 專屬環境音效**：森林呼救目前播原版村民受傷聲（`VILLAGER_HURT`）、雪花屏播紫水晶共鳴聲（`AMETHYST_BLOCK_RESONATE`）、其餘則借用 Level 5 音檔。
>
> 本企劃分 **4 個階段** 完成：**Phase 1（前排郊區住宅升級 ＋ 庭院街景去原版化）→ Phase 2（六大據點與樹屋酒吧徹底翻新 ＋ 據點家具寫實化）→ Phase 3（後排變形怪屋補全 ＋ 地標材質去原版化 ＋ 路牌公路沿途補強）→ Phase 4（專屬 CC0 黑暗郊區聲景 ＋ 鄰里守望與據點細節補漏 ＋ 全量雙模式 QA）**。

---

## 一、開工前必讀與紅線（新對話第一步先檢查）

在動任何程式碼或貼圖之前，請先完整閱讀：
1. [CLAUDE.md](../../CLAUDE.md) 與 [tasks/todo.md](../../tasks/todo.md)
2. Level 9 主設計書：[docs/5-樓層/016-Level9-黑暗郊區.md](./016-Level9-黑暗郊區.md)
3. 同系列寫實升級施工範本：[007-Level2-廢棄維修通道（寫實機房擴充指南）.md](./007-Level2-廢棄維修通道（寫實機房擴充指南）.md)、[015-Level8-洞穴系統（寫實化與地標擴充指南）.md](./015-Level8-洞穴系統（寫實化與地標擴充指南）.md)

### 絕對不能踩的專案與 Level 9 專屬紅線

| 紅線項目 | 具體規定與 Level 9 專屬原因 |
| :--- | :--- |
| **不動無關檔案與未完成模組** | 絕對不要碰 `level7/*`、`level8/*`、`level10/*` 等其他樓層實作，也不要擅自 `git commit` / `git push`。 |
| **ID 前綴強制 `l9_`** | 所有新註冊的 Level 9 方塊與物品 ID 一律必須以 `l9_` 開頭；寫入前先檢查 [Level9Blocks.java](../../src/main/java/dev/noclip/backrooms/level9/Level9Blocks.java) 避免撞名。 |
| **單元測試不碰註冊表（Plan Stand-In 機制）** | `Level9Houses`、`Level9Places`、`Level9Back`、`Level9Sites`、`Level9Streets` 在規劃階段只放原版暫代方塊，寫進區塊時才由 **`Level9ChunkGenerator.placed(BlockState)`** 轉為 `l9_` 方塊或 `BackroomsProps`（多格家具搭配 `masters` 與 `PropParts` 連結）。<br>新增大量 `l9_` 方塊與住宅高度變化時，必須保持純 JUnit 測試（`Level9RichnessGuardTest`、`Level9HomesTest`、`Level9PlacesTest`、`Level9BackTest`、`Level9HighwayTest`、`Level9LayoutTest`）**不依賴客戶端或未啟動註冊表**；若有擴充規劃格（例如加 `l9_` 直放或擴充暫代對照表），切勿打破現有對照測試。 |
| **絕對保護 25 種已實裝實體與據點邏輯** | Level 9 的 `L9-E1～L9-E6` 實體規則（[Level9Monsters.java](../../src/main/java/dev/noclip/backrooms/level9/Level9Monsters.java)：鄰里守望三變體、殘缺者、旁觀者、黯之流明、死亡飛蛾、笑魘、獵犬＋犬科綜合征、黯人、悲屍領地、無面靈屋主／持械、窗口＋捕食性門、肢團巢屋、竊皮者、派對客、傳送者、警告風箏、夜林默獸、弗蘭肯蜘蛛＋八層洞口溢出、傑克燈籠、歡愉者）與 `Level9Camp.java` 的所有 NPC 營地／診所／商店／樹屋酒吧／食人者雙門圍攻邏輯**完全不能改壞**！ |
| **絕對保護全部出口與三大落點** | 1. 三個入口落點不可被擋住：`Level 7` 圓環木門→門廊、`Level 8` 寒潭裂縫→主街、`Level 8` 大道終點→森林洞口；<br>2. 所有 `Level9Sites` 出口載體不可移位或破壞（→11 公路終點、→36 機場航廈、→113 輸電線、→60 路面裂縫、→10 麥田步道、→9.1 雪地空心樹、→84 燒毀屋地下室門、→13 溫室、→283 遊樂場白光管、→53 進屋機率）；<br>3. 遊樂場（`PLAYGROUND`）白光發光管道**嚴禁**被判定為 `windowentity`（窗口怪陷阱）。 |
| **嚴守 `Level9RichnessGuardTest` 四大規則** | 1. **`LAMPS`**：每段主街至少 `8` 盞鈉燈，常亮 40–60%、閃爍 12–28%；<br>2. **`STREETS`**：每段主街至少含坡度／水窪／落葉／溝蓋／標線中的 3 種；<br>3. **`HOUSES`**：非重複路段（`!run`）相鄰兩棟外觀不可相同；每棟至少含門廊／山形屋頂／車庫／後院等；<br>4. **`INTERIORS`**：完整屋每房 ≥6 種相異方塊與 ≥2 組多格物件；空殼屋 ≥3 種特徵。<br>*調整住宅格局、二樓樓梯與新外牆時，務必確保這四項自動審核全數維持綠燈。* |
| **注意地塊 `H` 高度上限與快取同步** | `Level9Houses` 單戶地塊寬深固定為 `W = 16, D = 24`，目前陣列高度上限為 **`H = 16`**。Phase 1 做二層樓住宅時，**必須同步調高 `H`（例如 `22`）**並確認 `Level9ChunkGenerator.blockAt`、`fillFromNoise`、屋頂山形高度不會與森林樹冠相交或被截斷。 |
| **雙套貼圖 + labPBR + 分期獨立腳本** | 新增方塊必須同時產出 `src/main/resources/assets/noclip_backrooms/textures/block/level9/`（base）與 `src/main/resources/resourcepacks/realistic/assets/noclip_backrooms/textures/block/level9/`（realistic + `_n.png` / `_s.png`），平面 `128x128`、道具 `64x64`，模型座標限 `[0..16]`，多格家具走 `MultiPartPropBlock`／`BigPropBlock`。<br>**不要覆蓋既有的 `make_level9_assets.py`、`make_level9_batch3..5_assets.py`、`make_level9_variants_assets.py`、`make_level9_entities_audio.py`**，新素材全部寫進獨立腳本 `tools/make_level9_upgrade_p1.py` ～ `p4.py`，每次跑完執行 `py -I tools/resize_realistic.py`、`py -I tools/make_level_block_drops.py`（可帶走家具列入 `KEEP`），同步補 `en_us.json` 與 `zh_tw.json`。 |
| **光影鈉燈可見度 + Atlas + ServerState** | 確保 Complementary Unbound 光影下鈉燈與門廊燈清晰發亮不黑燈；所有可變伺服器狀態一律用 `ServerState.track(...)`；不新增額外 `END_SERVER_TICK`（併進 `Level9Events`）；每次改貼圖必跑 `./gradlew test -Plevels=atlas -PwriteAtlas`。 |

---

## 二、Level 9 現況架構對照與升級接點

| 模組 / 檔案 | 現況與關鍵識別字 | 本企劃升級方向 |
| :--- | :--- | :--- |
| **方塊表**<br>`Level9Blocks.java` | 現有 34 顆已註冊 `l9_` 方塊（基底貼圖與 labPBR 相當齊全）。 | 依 Phase 1～3 擴充二樓家具／衛浴／廚具／庭院小物／據點家具／後排怪屋與機場專用建材，全數 `l9_` 前綴。 |
| **民宅系統**<br>`Level9Houses.java` | `W=16, D=24, H=16`；`Kind { SHELL, FULL, COLLECTION }`；單層固定 3 房（前 `living`、左後 `kitchen`、右後 `bedroom`）；無浴室與二樓；信箱用柵欄＋半磚、門口水桶用煉藥鍋、烤肉架用熔爐＋鐵活板門；`COLLECTION` 只有電視／椅子／紙箱玻璃 3 主題。 | Phase 1 擴充為單層＋雙層住宅混搭、外牆木板變體、3 套室內格局（含浴室與完整廚房）、`COLLECTION` 擴充到 6 主題、庭院專屬道具方塊。 |
| **六大據點與特殊點**<br>`Level9Places.java` | `Kind { S93, CLINIC, SHOP, TREEHOUSE, AEG, S94, MEGCN, DAWN, CANNIBAL }`；其中 `S93`/`CLINIC`/`SHOP`/`AEG`/`S94`/`CANNIBAL` 全數共用同一組 `BU0=5..BU1=26, BV0=10..BV1=21, WALL=4` 單層方盒，內部家具全用深橡木板／釀造台／煉藥鍋／音符盒／石英塊／遮光玻璃。 | Phase 2 保留 `Place.grounds`/`inside` 與 `Level9Camp` NPC 動線與門口座標不變，替換掉同款盒子外殼，為六大據點與樹屋／要塞／惡魔的黎明設計專屬造型與專屬 `l9_` 家具。 |
| **後排怪屋**<br>`Level9Back.java` | 僅實作 `COCOON`, `CLUMP`, `SUNK`, `PLAYGROUND`, `GREENHOUSE`, `OLD`；註解明確寫著還沒做「兩棟互卡」、「超市／畫廊／市政廳變形屋」；既有怪屋多用蜂巢塊／蜂蜜塊／泥磚／地獄岩／石英塊／方解石／乾草塊。 | Phase 3 補全互卡雙屋、3 變體非住宅怪屋與住宅排廢棄據點；並把蛹屋／肢團／遊樂場／17 世紀老屋替換成專屬 `l9_` 材質。 |
| **出口場地與公路**<br>`Level9Sites.java`<br>`Level9Streets.java`<br>`Level9Highway.java` | `AIRPORT` 全用平滑石／深板岩／安山岩；`ROUNDABOUT` 只有草坪或乾噴泉（缺企劃中的「圓環中央面朝內小屋」）；路牌公路 16,100～32,200 格沿途缺跨湖橋梁、往 Site 9.3 路標與獵手臨時營地。 | Phase 1 補齊圓環面朝內小屋與錯置交通標誌；Phase 3 升級機場航廈寫實材質，並在路牌公路沿途加入混凝土護欄橋、A.E.G. 指路牌與獵手路邊營地。 |
| **微事件與聲景**<br>`Level9Micro.java`<br>`Level9Watch.java`<br>`Level9Fog.java` | 借用 `level5.sconce_hum`/`party`/`moth_wings`；呼救用 `VILLAGER_HURT`；雪花屏用 `AMETHYST_BLOCK_RESONATE`；無 `sounds/level9/`；關注度 60+ 熄燈是一次全關。 | Phase 4 建立專屬 CC0 `sounds/level9/` 與 `Level9Sounds`，替換出戲原版音；加入路燈逐盞連鎖熄滅與據點細節（人手不足／勞力換宿／代購／Any E. 情報）。 |
| **規劃轉換與測試**<br>`Level9ChunkGenerator.java`<br>`Level9ClientTest.java` | `placed(BlockState)` 統一把暫代方塊換成 `l9_*` 與 `BackroomsProps`；`Level9ClientTest` 涵蓋 `b05..b17` 與 `verifyFixes`。 | 維持 `placed` 對照乾淨與純單測隔離；每階段新增對應 Gametest 區段拍 1080p 原版／光影雙模式圖檢視。 |

---

## 三、四階段詳細實施步驟

---

### Phase 1：前排郊區住宅升級 ＋ 庭院與街景小物去原版化

**目標**：先讓玩家最常看到、最常走進去的「街道＋郊區民宅」脫離重複方塊感——補齊兩層住宅、浴室與完整廚房、把收藏屋變豐富，同時把庭院與街邊原版拼裝物件全部換成專屬寫實道具。

#### 1.1 雙層住宅與外牆變體（`Level9Houses.java`）
- **擴充地塊陣列高度**：將 `Level9Houses.H` 從 `16` 提高到 `22`（確認不超出 `Level9Layout` 天空限制且不會截斷山牆屋頂），並確認 `Level9ChunkGenerator` 寫入高度涵蓋 `ground + 22`。
- **新增「兩層樓北美郊區住宅」**：約 35%～40% 的住宅改生成為雙層版本（保留約 60%～65% 為單層平房交錯，並仍遵守相鄰 `look` 不重複規則與 8% 連續重複 `run` 區段）：
  - 一樓維持客廳／廚房／小門廳，角落增加 **室內木樓梯**（以不擋動線與門口淨空為前提）；
  - 二樓配置主臥室、小書房／空客房與二樓走廊窗戶，上方再接陡峭山形屋頂，讓主街天際線有高有低。
- **外牆色彩與紋理微變體（128px + labPBR）**：
  - 在原有石板綠 `l9_siding` 之外，補做 2 款低飽和褪色木牆變體（`l9_siding_slate_gray` 灰石板、 `l9_siding_pale_sage` 褪色灰綠／灰藍），搭配 `Level9Fog` 去飽和與鈉燈下仍統一壓抑冷清，但近看整排不會完全同一張圖。

#### 1.2 三種室內平面格局 ＋ 獨立浴室與完整廚房
- 打破「每棟都是固定前客廳＋左後廚房＋右後臥室」的切法，依種子切換 **3 種室內格局**（確保每種格局皆通過 `Level9RichnessGuardTest` `INTERIORS` 規則且預留 1 格以上動線不卡怪／不卡玩家）：
  - **格局 A（標準帶衛浴單層）**：前客廳、後側改三分「小廚房＋獨立浴室＋臥室」；
  - **格局 B（L 形起居＋開放廚區）**：右側深進起居餐廳、左側廚衛、斜對臥室；
  - **格局 C（雙層上下分區）**：樓下客廳＋完整廚房＋半套衛浴，樓上主臥＋浴室＋書房（`SHELL` 空殼屋一樣有空蕩地毯房間與壞燈）。
- **收藏屋（`COLLECTION`，10%）從 3 主題擴充到 6 主題**：
  - 保留原本的堆疊壞電視、整排木椅、封箱／玻璃塊；
  - 新增 3 種毛骨悚然主題：**主題 3（滿牆黑白舊相框屋）**、**主題 4（整桌／整架玻璃眼與福馬林標本罐屋）**、**主題 5（四面牆掛滿指針停在午夜的掛鐘屋）**。

#### 1.3 Phase 1 新增方塊與街景小物（約 14 顆 `l9_` 方塊＋圓環新變體）
- **住宅衛浴與完整廚房方塊**（`64px` 模型，座標 `[0..16]`）：
  - `l9_toilet`（白瓷馬桶）、`l9_bath_sink`（帶鏡櫃或水龍頭的白瓷洗手台）、`l9_bathtub`（兩格長舊琺瑯浴缸，可走 `MultiPartPropBlock`）
  - `l9_kitchen_counter`（帶水槽／抽屜的復古木紋流理台）、`l9_stove_range`（沒電沒瓦斯的四口老式烤箱瓦斯爐）
- **收藏屋專屬小物**：
  - `l9_old_photo_frame`（貼牆黑白復古無臉／模糊人形相框）、`l9_specimen_jar`（玻璃標本罐，含玻璃微反光 `_s.png`）、`l9_stopped_clock`（停在午夜時刻的牆面圓形掛鐘）
- **庭院與街景去原版化方塊**：
  - `l9_mailbox`（經典北美立柱信箱，取代原本木柵欄＋深橡木半磚）
  - `l9_porch_bucket`（門口鍍鋅鐵水桶／舊油漆桶，取代原版煉藥鍋）
  - `l9_backyard_grill`（後院黑色圓蓋／立式炭火烤肉架，取代原版熔爐＋鐵活板門）
  - `l9_fire_hydrant`（人行道邊掉漆暗紅色老消防栓）
  - `l9_lawn_statue`（草坪上風化詭異的灰色混凝土庭院矮雕像）
  - `l9_wrong_road_sign`（Fandom 特色：在小巷或車道口不合交通規則亂插的「STOP／高速公路出口／禁止停車」歪斜鐵牌）
- **圓環第 3 種配置（`Level9Streets`）**：
  - 原本圓環中央島（`r < ISLAND`）只有「草坪」或「乾噴泉」2 種；新增第 3 種稀有機率配置（約 20%）：**圓環中央一圈朝內面向圓心的迷你怪房子／空屋框**（直接對應企劃第 〇 節表格「一圈面朝內的房子」，確保圓環車道環形 `r >= ISLAND` 依然完全暢通）。

#### 1.4 Phase 1 腳本與驗證
- 新增 `tools/make_level9_upgrade_p1.py`（獨立腳本，不動舊的 `make_level9_assets.py`）。
- 執行 `resize_realistic.py` & `make_level_block_drops.py`（把適合作為收藏戰利品或家具的納入 `KEEP`）。
- 確保 `Level9RichnessGuardTest`、`Level9HomesTest` 全綠，並確認 `Level9Houses` 的新樓層高度不影響 `Level9ClientTest` 的門廊落點（`PORCH`）、門鎖撬開與無面靈屋主／捕食性門互動。

---

### Phase 2：六大據點與樹屋酒吧徹底翻新 ＋ 據點家具去原版化

**目標**：拆掉目前 6 個據點完全共用的同款 `22×12` 矩形盒子，根據每個組織的定位做真實空間結構與專屬設備，連同樹屋酒吧、Site 9.5、惡魔的黎明一起換掉原版方塊家具。

#### 2.1 六大據點空間重塑（`Level9Places.java`）
> **必守邊界**：所有據點仍位於原本兩塊相鄰前排地塊 `W = 2 * LOT_W, D = LOT_D` 的場地範圍內，確保 `Place.grounds`、`Place.inside`、`Level9Camp` 的居民起點／工作點／病床／商店攤位／`OutpostDoorBlock` 與食人者雙門圍攻座標維持正確與可走通！

1. **Site 9.3（`S93`）— 前線沙包掩體哨所**
   - 前院補上 **沙包防禦矮牆**（`l9_sandbag`）與訓練標靶區；建築體拆為「入口門禁櫃檯廳 → 西側格擋簡易宿舍＋醫護區 → 東側訓練儲藏庫 → 後牆正中 M.E.G. 總部門（`OutpostDoorBlock`）」，不再一整間全通方盒。
2. **第九醫療中心（`CLINIC`）— 紅十字雙翼診所與實驗室**
   - 門口加蓋立體雨遮與顯眼發光／漆面紅十字招牌；室內改為「前廳掛號與醫師問診室（帶玻璃窗） → 兩側各用白布簾隔間的病床病房（配點滴架與潔淨地磚） → 獨立隔間的 **超藥理／超生物研究實驗室**（擺顯微鏡與標本架）」。
3. **鄉村小屋（`SHOP`）— 後室殖民者綜合市集**
   - 前廊加寬為木製遮陽交易廊；室內改為 **三個各自有獨立貨架背牆的分類攤位區**（基礎生存／工具五金／防護裝備），後方留管理員結帳＆**代購登記櫃檯**與角落小型休憩吧台、休息床位。
4. **A.E.G. 小前哨站（`AEG`）— 紅黑警戒武裝巡邏站**
   - 外牆改為工業鋼板＋紅黑警戒條紋腰線（對應 A.E.G. 紅黑識別色）、鐵網圍籬前院、對外照明裝備領取窗口與屋頂小型探照燈座。
5. **Site 9.4 廢墟（`S94`）— 荒廢行政樓＋封鎖地下研究區**
   - **地上**：改出倒塌隔間牆、歪斜生鏽檔案鐵櫃與破損玻璃窗的廢棄行政廳；
   - **地下（`lab()`，沿梯子下去）**：加入氣密鋼門框、破碎觀察窗、亮著幾盞故障白燈的無菌走廊與編號樣本儲藏櫃，大幅拉開上下層氣氛反差。
6. **食人者假據點（`CANNIBAL`）— 偽裝溫馨與廚房暗藏毛骨悚然破綻**
   - 外頭刻意裝潢得最溫暖正常，掛著偷來的「官方庇護所」招牌燈箱與舒適床鋪；
   - 廚房深處將原本的「平滑石英＋鐵磚」與「遮光玻璃」，全面替換成高細節的 **`l9_meat_freezer`（雙格高不鏽鋼重型冷凍庫）** 與 **`l9_eye_jar`（微亮淡綠浸泡眼球標本玻璃罐架）**——玩家靠近看清楚裡面的那一秒瞬間寒毛直豎。
7. **樹屋酒吧（`TREEHOUSE`）＋ Site 9.5（`MEGCN`）＋ 惡魔的黎明（`DAWN`）外觀升級**
   - **樹屋酒吧**：換上專屬木吧台＋高腳圓凳、背後酒瓶架、頭頂柔和暖色小串燈、留言黑板與圍欄安全標記（維持 Any E. 安全區禁傷與無門神祕感）。
   - **Site 9.5 ＆ 惡魔的黎明**：換掉純原版安山岩／深板岩磚高牆，補上專屬警戒圍牆、立體可旋轉感探照燈塔、鐵絲網拒馬、哥德尖拱鐵門與牆內派對微光透出的彩繪高窗（仍保持外圍閉鎖與守衛範圍不變）。

#### 2.2 Phase 2 新增據點專屬 `l9_` 方塊清單（約 14 顆）
- `l9_service_counter`（接待／交易木櫃檯與玻璃擋板，取代深橡木板）
- `l9_radio_console`（短波無線電通訊主機桌，取代音符盒）
- `l9_clinic_bed_side` / `l9_iv_stand`（醫療點滴架與隔離簾框，配合病床營造病房感）
- `l9_lab_equipment`（顯微鏡、離心機與試管樣本檯，取代煉藥鍋／釀造台）
- `l9_market_shelf`（陳列罐頭／手電筒／裝備包的三層交易貨架）
- `l9_sandbag`（戰術堆疊沙包掩體，用於 Site 9.3 與 Phase 3 廢棄據點）
- `l9_meat_freezer`（食人者據點專用不鏽鋼鎖扣冷凍櫃）
- `l9_eye_jar`（食人者收藏桌上的玻璃眼球標本罐，含 labPBR 玻璃與微自發光）
- `l9_bar_counter` & `l9_bottle_rack`（樹屋酒吧實木吧台與牆面酒瓶陳列架）
- `l9_outpost_concrete` & `l9_aeg_panel`（據點專用風化軍事混凝土與 A.E.G. 紅黑警告金屬板）
- `l9_gothic_arch`（惡魔的黎明哥德式尖拱石牆／鐵欄）

#### 2.3 Phase 2 腳本與驗證
- 新增 `tools/make_level9_upgrade_p2.py`，執行 `resize_realistic.py` & `make_level_block_drops.py`。
- 執行 `Level9PlacesTest` 確保 9 種據點站位、醫療床位、Site 9.3 總部門通路、食人者雙門與雙破綻（`freezer` / `jar`）座標 100% 過關，並於 `-Plevels=9` 對全部據點拍攝 1080p 雙模式截圖目檢。

---

### Phase 3：後排變形怪屋補全 ＋ 地標材質去原版化 ＋ 路牌公路沿途補強

**目標**：實裝企劃中最經典但程式還沒做的「後排空間畸變建築」，徹底換掉後排怪屋與機場航廈剩下的原版蜂蜜／蜂巢／地獄岩／石英塊／方解石，並讓 16,100～32,200 格的路牌公路長征更豐富有記憶點。

#### 3.1 補做 3 種高辨識度異常建築（`Level9Back.java` & `Level9Houses.java`）
> **必守規則**：後排怪屋 slot（`Level9Back.ROW0 = 42, ROW0_D = 16, W = 18`）必須留足林木緩衝不長浮空樹冠；且不可覆蓋既有遊樂場（→283）或溫室（→13）出口機率過低。

1. **兩棟互相卡進彼此裡面的房子（`Kind.INTERLOCKED`，Wikidot 經典奇觀）**
   - 在後排怪屋帶低機率（約 4%–5% 槽位）生成兩棟尺寸相同、卻彼此斜交錯位重疊 5 格的住宅：牆壁斜切穿過另一棟客廳、一條樓梯插進別棟的壁紙牆裡、吊燈卡在牆縫半露出來。
2. **後排變形非住宅怪屋（`Kind.WARPED_PUBLIC`，Fandom 離主街越遠越畸形，分 3 變體）**
   - **變體 0 — 廢棄迷你超市**：標牌褪色的玻璃門面、倒塌空蕩貨架、無電收銀機、地磚錯色拼接；
   - **變體 1 — 空白異質畫廊**：異常空曠挑高的全白空間、整排無畫布的空框與壞掉投射燈；
   - **變體 2 — 歪斜小型市政廳**：雙柱門廊、空蕩議事長椅與停擺講台（全部家具皆為不供電／破敗狀態，不放營地 NPC，交給既有怪物如旁觀者／無面靈自然出沒）。
3. **住宅排零星「廢棄據點」（`ABANDONED_POST`，住宅排極低機率 ~1.5%，避開 6 大活據點）**
   - 由一整間被破壞封死的住宅或車庫前院改造：門口堆著倒塌 `l9_sandbag`、翻倒補給箱、熄滅工作燈與一張留著撤離字條的殘頁（呼應 Fandom「Site 9 系列毀滅與廢棄循環」）。

#### 3.2 既有後排地標與機場航廈材質「去原版化」（約 12 顆 `l9_` 方塊）
- **蛹屋（`COCOON`）**：`l9_moth_cocoon`（半透明絲質琥珀蛾繭塊，含 labPBR 微發光與絲絡法線）＋ `l9_corroded_wood`（被蛾液腐蝕發黑的屋牆木板），取代原版蜂巢塊＋蜂蜜塊＋泥磚；
- **肢團巢屋（`CLUMP`）**：`l9_clump_flesh`（暗紅血管組織蔓延牆）＋ `l9_clump_limb`（扭曲滲出牆面的多肢體浮雕塊），取代原版泥磚＋地獄岩＋骨塊；
- **遊樂場（`PLAYGROUND`，→283 安全出口）**：`l9_play_tube`（略褪色塑膠圓弧爬行管體）、`l9_play_tube_window`（發出穩定純白柔光的出口圓窗）、`l9_play_metal`（生鏽滑梯金屬板與秋千架），取代原版石英塊＋黃混凝土＋海燈籠——**必須保留遊樂場安全排除 `windowentity` 的設定**；
- **17 世紀老木屋（`OLD`，深林）**：`l9_timber_daub`（裂縫白灰泥木骨結構牆）＋ `l9_thatch_roof`（發霉深色乾燥茅草屋頂），取代原版方解石＋乾草塊；
- **機場航廈（`AIRPORT`，→36 出口）**：`l9_terminal_glass`（積灰落地窗玻璃幕牆）、`l9_terminal_panel`（工業候機室牆板）、`l9_departure_board`（熄滅／亂碼殘光的舊式航班顯示板）、`l9_runway_light`（暗淡琥珀／藍色跑道地燈），取代純原版平滑石與深板岩。

#### 3.3 路牌公路長途旅途補強（`Level9Highway.java` & `Level9Sites.java`）
- 在 16,100～32,200 格的筆直路牌公路上加入 3 項低成本高記憶點景觀（嚴格確保中心線可連續通行，不重置 `Level9Highway` 連續計數）：
  1. **跨越淺水湖的公路混凝土護欄橋**：公路經過低窪濕地與水窪段時自動架起雙側水泥護欄矮橋，不再整條路平貼進水；
  2. **公路邊 A.E.G.「往 Site 9.3」指路牌**：沿公路每 ~2,000 格偶爾路肩出現一處 A.E.G. 路標指示最近 Site 9.3 大致方向（對應企劃第四節 6「中途撤離線索」）；
  3. **獵手小隊路邊臨時營地**：公路旁空地偶爾停著滅火營火餘燼、沙包與防潮帆布帳篷（遇見機率較低，為長途行走提供休息錨點與視野變化）。

#### 3.4 Phase 3 腳本與驗證
- 新增 `tools/make_level9_upgrade_p3.py`，執行 `resize_realistic.py` & `make_level_block_drops.py`。
- 更新 `Level9BackTest`、`Level9HighwayTest` 與 `Level9RichnessGuardTest`，驗證所有新怪屋結構、機場與遊樂場觸發正常且不影響公路 5,000 格生成速度與記憶體曲線；於 `-Plevels=9` 針對新後排怪屋、機場、公路橋拍攝雙模式 1080p 截圖目檢。

---

### Phase 4：專屬 CC0 黑暗郊區聲景 ＋ 鄰里守望與據點細節補漏 ＋ 全量雙模式 QA

**目標**：擺脫借用 Level 5 與原版村民／紫水晶的出戲聲音，實作「路燈沿街逐盞熄滅」的招牌壓迫演出，補完據點留白的活人細節，並跑過最嚴格的實體／結構／光影全量 QA。

#### 4.1 建立 Level 9 專屬 CC0 環境聲景（`sounds/level9/` + `Level9Sounds.java` + `CREDITS.md`）
- **授權與採集紅線**：所有音檔一律採 **CC0 1.0** 實錄來源（如 Freesound CC0；若需從網路下載新音檔必須先詢問並取得使用者確認，或由已有合規 CC0 音源加工後寫入 `CREDITS.md` 註明來源與授權），全數轉成單聲道 `.ogg` 以正確支援遊戲內 3D 方位與距離衰減。
- **註冊 `Level9Sounds.java` 與 `sounds.json`，替換 `Level9Micro.java` 與 `Level9Watch.java` 內的舊音效**：
  - **`forest_call`**（取代 `SoundEvents.VILLAGER_HURT`）：濃霧深林中遠方失真、隔著樹林模糊不清的「人聲呼救／低喚」；
  - **`tv_static`**（取代 `SoundEvents.AMETHYST_BLOCK_RESONATE`）：短促、刺耳的老式映像管電視雪花白噪音／電流跳火聲；
  - **`sodium_hum`**（取代借用的 `level5.sconce_hum`）：郊區老式高壓鈉燈特有的 60Hz 低頻鎮流器嗡嗡聲；
  - **`lamp_snap_off`**：路燈或門廊燈熄滅／斷電時的重金屬繼電器跳閘「啪」聲；
  - **`suburb_wind` & `house_creak`**：潮濕夜風掠過柏油與落葉、無電空屋裡老木板偶爾傳來的吱嘎聲（與走進夜木森林後立刻「**環境音幾乎歸零**」形成最強烈反差！）；
  - **`dawn_party_muffled`**（取代借用的 `level5.party`）：惡魔的黎明哥德高牆後方傳來、悶悶扭曲的遠處派對銅管與鼓點聲。

#### 4.2 鄰里守望「路燈逐盞熄滅」連鎖演出（`Level9Watch.java` & `Level9Fog.java`）
- 將原本關注度達 60 或黑霧來襲時「整片同時暗掉」的處理，改為 **波浪式逐盞連鎖熄滅**：
  - 利用 `ServerState.track` 記錄排程中的路燈座標佇列，依照與玩家／黑霧前沿的距離由近到遠（或由遠逼近），每隔 `4..8 ticks` 依次把下一盞 `SODIUM_LAMP` 的 `LIT` 設為 `false` 並於該柱位置播放 `lamp_snap_off` 繼電器斷電聲；
  - 在大霧黑夜中看著頭頂與前方路燈一盞一盞接力「啪、啪、啪」朝自己滅過來，臨場恐懼感大幅提升（滿 100 罰則與傳回主街亮燈下邏輯維持不變）。

#### 4.3 補齊據點活人互動與細節留白（`Level9Camp.java`）
1. **Site 9.3「人手不足」與勞力換住宿／入會對話**：
   - 當存活人數低於門檻時，前院告示自動顯示「人手不足」；玩家可向站長或補給員交付附近搜刮來的指定物資，以 **勞力交換安全床位休息與熱食**，並與招募員展開 M.E.G. 招募情報對話。
2. **鄉村小屋「稀有物資代購」登記**：
   - 新增代購櫃台互動：玩家預付貨幣登記稀有道具（以 `ServerState.track` 記錄下單時間與項目），在經過約 1 個晝夜週期（實測時長可於測試覆寫）後回來可領取商品。
3. **樹屋酒吧「Any E.」本層實時警告對話**：
   - Any E. 定期走出樹屋至森林邊緣「和朋友交談」後返回，右鍵對話時會告知玩家目前附近哪一段林區最近出沒高危威脅或黑霧動向（不帶離層，忠於原文設定）。

#### 4.4 最終全量測試、文件同步與雙模式 1080p QA（絕對收尾標準）
1. **單元與架構測試全綠**：
   - `./gradlew test --tests "dev.noclip.backrooms.level9.*"`
   - `./gradlew test --tests "*ArchitectureGuardTest*" --tests "*LevelBlocksTest*" --tests "*LevelPacksTest*"`
   - `./gradlew test -Plevels=atlas -PwriteAtlas`（確保 `level_9` 圖集大小正常、無跨層借圖或紫黑格）。
2. **實機 Gametest 雙模式全段驗收 ＋ 實體回歸檢查**：
   - Vanilla 1080p：`./gradlew runGametest -Plevels=9 -Pfullres`
   - Complementary Unbound 1080p：`./gradlew runGametest -Plevels=9 -Pfullres -Pshaders`
   - 核對 5,000 格公路生成耗時與記憶體不飆升、確認原有 **25 種實體**（守望、殘缺者、旁觀者、黯之流明、捕食性門、弗蘭肯蜘蛛等）在新民宅／新據點／新怪屋週邊生成與行為零回歸！
3. **人工讀圖目檢 1080p 截圖**：
   - 確認開光影下鈉燈／門廊燈／遊樂場白光窗發光正常、雙層民宅外觀自然不破圖、六大據點彼此辨識度極高、食人者冷凍庫與眼球罐細節清晰。
4. **同步回寫文件**：
   - 更新 [docs/5-樓層/016-Level9-黑暗郊區.md](./016-Level9-黑暗郊區.md) 與 [tasks/todo.md](../../tasks/todo.md) 記錄本輪 4 階段擴充項目（完成後同樣維持標註「待使用者親手實機試玩點頭」）。

---

## 四、每階段通用 9 步 SOP 與驗證指令速查表

每個階段（Phase 1 → 2 → 3 → 4）請務必**單獨執行並過關再進下一階段**：

1. **先讀檔案再動手**：讀 `Level9Blocks.java`、`Level9ChunkGenerator.java` 與該階段主檔（`Level9Houses`／`Level9Places`／`Level9Back`／`Level9Sites`／`Level9Micro`／`Level9Watch`／`Level9Camp`），對照既有常數與測試條件。
2. **設計與註冊新方塊／模型／翻譯**：全部 `l9_` 前綴、模型座標限 `[0..16]`、多格物件走 `MultiPartPropBlock`／`BigPropBlock`，同步補齊 `en_us.json` 與 `zh_tw.json`。
3. **撰寫獨立階段貼圖腳本（不破壞既有 `make_level9_*.py`）**：
   ```powershell
   py -I tools/make_level9_upgrade_p1.py
   py -I tools/resize_realistic.py
   py -I tools/make_level_block_drops.py
   ```
4. **實作建築／據點／地標／聲景邏輯**：同步更新 `Level9ChunkGenerator.placed(...)`，確保純 JUnit 測試不碰未初始化註冊表，且不破壞任何出口落點與怪物生成條件。
5. **實作可變狀態與互動**：狀態全數交給 `ServerState.track(...)`，共用 tick 統一掛進 `Level9Events`。
6. **撰寫與執行純 JUnit 測試（含 `Level9RichnessGuardTest`）**：
   ```powershell
   ./gradlew test --tests "dev.noclip.backrooms.level9.*"
   ./gradlew test --tests "*ArchitectureGuardTest*" --tests "*LevelBlocksTest*" --tests "*LevelPacksTest*"
   ```
7. **更新單層圖集（Atlas）**：
   ```powershell
   ./gradlew test -Plevels=atlas -PwriteAtlas
   ```
8. **執行 1080p 雙模式視覺 QA（Vanilla ＋ Complementary Unbound）**：
   ```powershell
   # 1) 原版光影 1080p 截圖
   ./gradlew runGametest -Plevels=9 -Psections=upgrade_p1 -Pfullres

   # 2) Complementary Unbound 光影 1080p 截圖
   ./gradlew runGametest -Plevels=9 -Psections=upgrade_p1 -Pfullres -Pshaders
   ```
   *(Phase 4 最終階段請跑完整 `-Plevels=9 -Pfullres` 與 `-Pshaders`，不省略驗證。)*
   用讀圖工具親眼檢查每張截圖，確認鈉燈與門廊燈亮度正常、無紫黑格、無門窗穿模或懸空家具。
9. **階段回報**：用大白話向使用者報告本階段新增／翻新內容、測試結果與雙模式 1080p 截圖觀察結論（若有修補也說明），確認通過再進下一階段。

---

## 五、可直接複製貼給新對話的開場指令範本

開一個新的對話時，直接把下面 **Phase 1 指令** 複製貼上去；每個階段驗收通過後，再依序貼後面的接續指令即可。

### 貼給新對話的「Phase 1 開場指令」

```text
請先完整閱讀以下四份檔案再開始動手：
1. CLAUDE.md
2. tasks/todo.md
3. docs/5-樓層/016-Level9-黑暗郊區.md
4. docs/5-樓層/016-Level9-黑暗郊區（寫實建築與據點擴充指南）.md

讀完後，請嚴格按照指南中「Phase 1：前排郊區住宅升級 ＋ 庭院與街景小物去原版化」與「每階段通用 9 步 SOP」執行 Phase 1（擴充 Level9Houses.H 加入雙層北美住宅與 2 款外牆變體、3 種室內格局含獨立浴室與完整廚房、收藏屋擴充到 6 主題、補齊衛浴／廚房／收藏／信箱／水桶／烤肉架／消防栓／草坪雕像／錯置路標等 ~14 顆 l9_ 方塊、以及圓環中央面朝內小屋變體；獨立腳本 tools/make_level9_upgrade_p1.py + resize_realistic + make_level_block_drops + 雙語翻譯 + 純測試 + Atlas + 雙模式 1080p 截圖目檢）。

特別提醒 Level 9 專屬紅線：
- 所有新方塊 ID 必須以 l9_ 開頭；Level9Houses 規劃層維持純 JUnit 可測，並同步維護 Level9ChunkGenerator.placed(...)。
- 必須持續通過 Level9RichnessGuardTest 四大規則（LAMPS / STREETS / HOUSES / INTERIORS），且不可擋住或移動 Level 7 門廊／Level 8 落點與門口動線，也不可破壞 L9-E1~E6 已實裝的 25 種實體與 Level9Camp。
- 不可碰 level7/*、level8/*、level10/*，也不要 git commit。

在沒有完成所有單元測試、Atlas 檢查與雙模式 1080p 截圖肉眼確認前，請不要跳到 Phase 2。完成 Phase 1 後用大白話向我匯報成果與截圖結果。
```

### 後續 Phase 2 / 3 / 4 接續指令（同一個新對話內使用）

- **進 Phase 2**：
  > `Phase 1 沒問題，請按照 docs/5-樓層/016-Level9-黑暗郊區（寫實建築與據點擴充指南）.md 進入 Phase 2（六大據點 Site 9.3／第九醫療中心／鄉村小屋／A.E.G.／Site 9.4 地下研究站／食人者假據點各自空間重塑，加上樹屋酒吧／Site 9.5／惡魔的黎明外觀精修，並替換全部深橡木板／釀造台／煉藥鍋／音符盒／石英塊／遮光玻璃為專屬 l9_ 家具）。寫進 tools/make_level9_upgrade_p2.py，跑完掉落物、雙語翻譯、Level9PlacesTest、Atlas 與雙模式 1080p 截圖檢查再回報。`

- **進 Phase 3**：
  > `Phase 2 沒問題，請按照指南進入 Phase 3（補做兩棟互卡房屋、3 變體非住宅變形怪屋與住宅排零星廢棄據點；將蛹屋／肢團巢屋／遊樂場／17 世紀老屋／機場航廈替換為專屬 l9_ 材質；並於路牌公路加入跨湖護欄橋、往 Site 9.3 指路牌與獵手臨時營地）。特別確認遊樂場白光管不觸發窗口怪、所有既有出口落點正常；寫進 tools/make_level9_upgrade_p3.py，跑完測試、Atlas 與雙模式 1080p 截圖檢查。`

- **進 Phase 4**：
  > `Phase 3 沒問題，請按照指南進入 Phase 4（建立 CC0 專屬 sounds/level9/ 與 Level9Sounds 替換 VILLAGER_HURT／AMETHYST_BLOCK_RESONATE 與借用 Level 5 的音效並更新 CREDITS.md；實作守望／黑霧路燈逐盞連鎖熄滅演出；補齊 Site 9.3 人手不足告示與勞力換宿、鄉村小屋代購與 Any E. 對話；最後完成全量單元測試、Atlas、實體回歸確認與雙模式 1080p 全段 QA，並同步回寫 docs/5-樓層/016-Level9-黑暗郊區.md 與 tasks/todo.md）。`
