# Level 13：溫水煮青蛙（The Boiling Frogs）

- **分類**：主樓層（大型・封閉・心理與環境危害・無原生敵對實體）
- **目前狀態**：**待實機驗收：B01～B12 全數完成（2026-12-18），待使用者親手試玩點頭**
- **規模**：三區帶 16 層實建堆疊（合計模擬 290 層公寓大樓，共 `16 × 3` 物理層＋電梯直達），施工分 B01～B12
- **附件**：[場景對照](019b-Level13-溫水煮青蛙（場景對照）.md)（原文 7 張圖的尺寸、色票、逐項拆解、遊戲還原機位與 QC 四聯圖標準）
- **資料夾與 Java 套件**：`dev.noclip.backrooms.level13`（`src/main/java/dev/noclip/backrooms/level13/`；用戶端放 `src/client/java/dev/noclip/backrooms/level13/`）
- **動態維度 ID**：`noclip_backrooms:level_13`（`BackroomsDimensions.registerSpec(...)` 動態建立；**禁建靜態 `dimension/level_13.json`**，只放 `dimension_type/level_13.json` 與 `worldgen/biome/level_13.json`）
- **出口登記鍵（`LevelExits`）**：`"13"`。已有三處既有關卡呼叫它，外加同步補入 Level 12：
  - Level 0 玻璃門（`level0/AnomalyPortalDoorBlock`：`GLASS("glass", "13", false)`）
  - Level 4 暗鏡（`level4/Level4Exit`：`MIRROR_13`）
  - Level 9 溫室（`level9/Level9Exits` → `Level9Back.inGreenhouse`）
  - Level 12 房門目的地清單（`level12/Level12Escape.DESTINATIONS` 加入 `"13"`）
- **生存難度**：Wikidot 等級 **2e - 環境危害**（不安全、穩定、非實體危害）
- **來源（實作已寫進 `CREDITS.md`）**：
  - **Wikidot 中文維基** [Level 13 -「溫水煮青蛙」](https://backrooms-wiki-cn.wikidot.com/level-13)（CC BY-SA 3.0；原版 u/Nerdykiddo4884 / Uberspective，現行重寫 Boring Talking，譯者 wild ghost377、Nameless35722；讀的是頁面版本 23，2026-07-17 編輯；含兩段訪談、全部 6 條註腳、2022-06-28 附錄與授權資訊）。
  - **全採 Wikidot「溫水煮青蛙」**：Fandom 版「玻璃瘋狂（`level13_fd`）」不混入本層；既有 0/4/9 層預留的 `"13"` 出口先統一指向本層，未來若實作 `level13_fd` 再切分。

---

## 〇、原文重點（企劃依據；改企劃前先對這裡）

### 1. 開篇與結尾寓言的反諷結構
- **開篇（G.P.D.《了解地球，學習地球》）**：引述「溫水煮青蛙」流行寓言——沸水會讓青蛙立刻跳走，冷水慢慢煮熟卻讓它無法察覺並死在鍋裡。
- **結尾反轉（同書註補）**：實證上青蛙感覺得到升溫且具備調節機制，**真正無法自救的是被直接丟進沸水裡的青蛙**。
- **對應主旨**：Level 13 的住戶未必真的毫無察覺，而是因為「太便利、太慵懶」而選擇不走；等 2022 年災難（沸水）真的砸下時，長期失能與孤僻的住戶根本來不及撤離。

### 2. 建築與環境（描述 + 註腳 1～4）
| 主題 | 原文內容 |
|---|---|
| 整體構造 | 看似 20 世紀公寓大樓，共 **290 層**，寬與長為無限或環形（註腳 1：單間物理寬長無異常）；區域內幾何穩定，若存在邊緣則可能不穩；照正常結構物理本應撐不住自身重量。 |
| 走廊與垂直交通 | 單調走廊，漆暗淡白／米色塗料，材質為昏暗石膏、膠合板或油毯；樓梯眾多、附近常有電梯，但電梯與樓內設施運作狀態**不一致**。 |
| 公寓單元 | 幾乎一模一樣，僅尺寸、家具擺位與額外玄關／衣櫃略異；每套至少含 **帶廚房＋客廳的主房**，以及 **臥室＋浴室** 兩間側室。 |
| 再生機制 | 專以地球出生人類為目標刷新物資：冰箱僅維持預包裝微波餐等基本食物，廚具品質欠佳，條件勉強稱得上舒適；除自殺外幾乎不會死（註腳 2）。 |
| 娛樂與舊物 | 電視播放畫質不穩、集數亂序的復古節目（註腳 3：極少重播，但一重播就是**同一集再播一次**）；衣物、書籍等總是老舊且作者隨機；新物品生成時舊物品會消失，有時正在用就沒了（註腳 4）。 |

### 3. 住戶心理與「十年消失」
- 來自地球的流浪者會覺得像「無止境的週末」而倍感親切；越住越慵懶孤僻、排斥訪客與鄰居、對房間產生極強依戀而不願離開。
- 住滿超過十年者偶爾會毫無徵兆地消失，鄰居只記得昨天還在、今天人間蒸發，房間隨後被新住戶佔領。
- **Michael Corvette 訪談（2020-04-21，第 277 層，M.E.G. 三人組）**：極小無窗房，硬單人沙發離床尾僅 1～2 公尺；左鄰一年前不再敲門；長期居住後變得偏執敵視所有鄰居與 **樓上 6 層（283 層，註腳 5）的 B.N.T.G.**；最後暴怒朝採訪員擲玻璃杯驅趕。（附錄補述災難後他已被救往 Beta 基地復健。）
- **Patrick Brunel 訪談（2022-04-03，Level 808 酒吧，G.P.D.）**：曾在第 283 層住了半年，初期還去「火腿小屋」與 Level 11 新時代廣場打零工，不久就被壓抑便利感同化；直到有人敲門提供 Level 196 工作才逃出，靠「283 層倖存者」團體與心理復健克服「殘留消沉狀態（註腳 6）」。

### 4. B.N.T.G.「免費住宅計畫」與 2022-06-28 災難附錄
- **B.N.T.G. 第 283 層（2019-07 啟用）**：為紓解人口過剩，選在靠近有用出入口的 **第 283 層**（未等後室裝修公司合作）；房間輪換與折扣名存實亡，普查資料從未公開，倦怠與失蹤照常發生；提供**有息貸款**幫有決心離開者重返社會。
- **2022-06-28 附錄「再聯盟（The Re-Alliance）」**：近期一場災難導致 Level 13 **12% 遭摧毀、41% 受損傷**，免費住宅計畫毀損並造成數百人傷亡；數千人趁亂逃離，但仍有住戶死守房間。M.E.G.、B.N.T.G.、後室倖存者聯盟等遂聯手救援與復健。

### 5. 原文全部出入口
- **入口**：Level 62/151/210/683/979 樸素門；**Level 12 平淡門與白色階梯（直達最頂層 290F）**；Level 21 走廊漸變；Level 215「港畔酒店」房門；Level 2-FR 運作中電梯。
- **出口**：單調異樣門 → **Level 0（已開放）**/114/327/395/410；底層樓梯或電梯往下 → Level 70/208；無人房自然生成「西洋棋盤＋兩張椅子」觸摸棋盤 → Level 157；「235」門 → Level 235；紅門 → Level 275；深黃色牆切入（有假牆）→ Level 289；進入公寓極罕見 → Level 387；罕見無限往上延伸樓梯 → Level 280。（外加 283 層往 **Level 11 新時代廣場（已開放）**與 **B.N.T.G. 總部前哨站**。）

---

## 一、決策紀錄（2026-12-17 使用者全數拍板）

| 編號 | 項目 | 定案 | 理由 |
|---|---|---|---|
| **1【定】** | **290 層垂直架構** | **16 層物理真樓梯堆疊＋三區帶電梯直達**：維度高 192（實際蓋 `y=16..96` 共 16 層，每層 5 格高：地板＋3 格淨高＋獨立天花板）；按區帶分 **底層（1F–16F）**、**中段災損（140F–155F）**、**高層核心（275F–290F）** | 277F 真的可以爬 6 層樓梯走到 283F、再爬到 290F；同時保持每區塊生成 `< 4 ms` 不卡頓 |
| **2【定】** | **版本路線與現有出口** | **全照 Wikidot「溫水煮青蛙」**；既有 0/4/9 層呼叫 `"13"` 先接本層；同步把 `"13"` 加入 Level 12 出口清單（由 Level 12 進來落於 290F 頂層） | 統一實裝入口體驗；Level 12 接 290F 呼應原文 |
| **3【定】** | **倦怠滿格（十年消失）懲罰** | **非即死懲罰**：視野變暗靜音後，強制遺忘當前房間、醒在同層另一間荒廢空房並重扣 **35 理智**（不會無故直接噴裝白死） | 兼顧心理恐怖感與玩家體驗 |
| **4【定】** | **第 283 層 B.N.T.G. 據點** | **正式 B.N.T.G. 前哨站**：設 B.N.T.G. 總部門（可撤離）、辦事員有息清醒復健服務、再聯盟救援站、通往 **Level 11** 便捷門 | 完整呈現原文「靠近有用出入口」的 283 層生態 |
| **5【定】** | **7 張原文參考圖** | 全數存進 `docs/5-樓層/圖片/Level13-溫水煮青蛙/` 進 git 當 QC 基準（均為 CC BY / CC BY-SA 2.0 / CC0 1.0），逐筆寫進 `CREDITS.md`；**絕不當遊戲貼圖** | 方便對齊並排驗收，同時嚴守版權規則 |

---

## 二、空間架構與畫面規格

### 1. 三區帶座標劃分（`Level13Plan`）
- **維度高度**：`MIN_Y = 0`、`HEIGHT = 192`，`FLOOR_BASE = 16`、`FLOOR_H = 5`（地板 `1` 格＋淨高 `3` 格＋獨立天花板 `1` 格）、`STORIES = 16`（頂板 `y = 96`，上方 `97..98` 封頂基岩與混凝土防穿頂）。
- **三個水平區帶**（以 `x` 座標劃分，基準點為 `CELL=24` 整數倍 `±15,984`，互不干擾且街格完全對齊）：
  - **`GROUND`（`x < -8,000`，基準點 `-15,984`）**：代表 **1F ～ 16F**。1F 樓梯間與電梯井往下延伸通往 Level 70 / 208。
  - **`HIGH`（`-8,000 ≤ x < 8,000`，基準點 `0`）**：代表 **275F ～ 290F**（預設主活動帶）。其中 `story=2` 為 **277F**（一般落點、Michael 訪談遺址）、`story=8` 為 **283F**（B.N.T.G. 免費住宅計畫與再聯盟交界）、`story=15` 為 **290F**（Level 12 入口落點與通往 Level 280 無限樓梯）。
  - **`MID`（`x ≥ 8,000`，基準點 `15,984`）**：代表 **140F ～ 155F**。呈現大量普通走廊、荒廢空房、暗綠頂燈支廊，以及原文 **12% 嚴重破壞＋41% 中度受損** 的災後樓層。

### 2. 街格佈局（`CELL = 24`）
- **`lx in 0..2` 與 `lz in 0..2`**：3 格寬主走廊十字交會（奇數對稱居中，才能在天花板正中掛單管日光燈、地板正中鋪雙色磨石子滾邊！）；原點區與各 Band 中心 `(0, 0)` 保證直通走廊 `≥ 48` 格。
- **`lx in 3..7, lz in 3..7`**：樓梯間，中心格與約 40% 街格從 `story=0` 到 `story=15` 一路連通，每層西側開門進 `lx=2` 走廊。
- **`lx in 8..11, lz in 3..6`**：電梯廳（門朝北開向 `lz=2` 走廊），放四態電梯機廂框架。
- **西戶公寓與東戶公寓**：其餘空間切出兩套完整住宅，每戶強制具備：
  1. **主房（客廳＋廚房角）**：含走廊門洞、流理台與冰箱槽、客廳沙發／搬家雜物。
  2. **臥室（側室一）**：床位、閱讀燈／檯燈、吊帶短窗簾假窗、收納箱。
  3. **浴室（側室二）**：瓷磚地板、門框隔牆與基本衛浴。

### 3. 畫面規格（依 `docs/6-畫面規範/每層流程.md` 與 `風格規範.md`）
| 項目 | 規格 |
|---|---|
| **ID 前綴** | `l13_`；整格面 `128×128`、道具 `64×64`，全附 labPBR `_n`／`_s` 與 9 種髒舊變體（基底全取 `tools/.cache/ambientcg/` CC0） |
| **顏色主調** | 走廊米灰（`#A9A6A2`）、爆米花頂白（`#BCBAB8`）、磨石子深邊（`#413C35`）、暗綠頂燈冷光（`#5B6640`／`#D6F0D8`）、空房褐毯（`#49413A`）、住戶暖黃牆（`#A88457`）、283 層灰綠牆（`#79684D`）與橘條紋床（`#B84A18`） |
| **尺寸規範** | 走廊淨寬 `3` 格、淨高 `3` 格（1 格＝1 公尺，貼合 20 世紀老公寓壓迫比例） |
| **燈具狀態** | 單管日光燈 `l13_batten_light`、半圓吸頂碗燈 `l13_dome_light`、檯燈皆實作四態（亮 65%／壞 15%／閃 10%／快壞 10%，災損區下調亮燈率）；光影下不靠彩色光，用壁面著色＋高自發光貼圖還原綠光感 |
| **氛圍（`Look.Mood`）** | `LEVEL_13 = new Mood(10, 44, 0.11F)`（近處看清燈影與地板反光，44 格外走廊自然沉進昏暗陰影） |
| **掉落規則** | 一般牆／地／天花板／固定設備敲掉掉材料（`make_level_block_drops.py`），可帶走家電家具（檯燈、座椅、收納箱、電視、西洋棋盤等）加入 `KEEP` |

---

## 三、防簡陋硬性基準

1. **四聯 QC 對照圖**：`S00`～`S06` 共 7 個固定場景地塊，每批完成後自動產出「原圖｜無光影｜光影｜半透明疊圖」1080p 對照圖，地平線與關鍵物件誤差 `≤ 5%`。
2. **建築與格局不准是空方盒**：`Level13RichnessGuardTest` 在每次 `gradlew build` 檢查每套公寓必具三區（主房＋廚房／臥室／浴室）、單戶相異方塊 `≥ 6` 種、無浮空物件、門口無遮擋。
3. **290 層連通可走**：`Level13LayoutTest` 檢查 `277F → 283F → 290F` 樓梯全程可步行暢通、`MID` 區災損比例落於目標（約 12% 摧毀／41% 受損）、區塊生成平均耗時 `< 4 ms`。

---

## 四、核心機制規劃（B07～B10 實裝）

1. **「溫水煮青蛙」倦怠系統（`Level13Apathy`，0～100）**：
   - `0..29` 溫水期：房內安全舒適、回飽食微回理智，誘導玩家停下腳步。
   - `30..64` 慵懶期：輕微緩速、高飽食消耗，房門口出現挽留低語，螢幕泛暖黃暗角。
   - `65..94` 依戀期：離開當前綁定房間超過 15 格開始扣理智；電視重播同一句（註腳 3）、舊物轉頭消失（註腳 4）。
   - `95..100` 十年消失臨界：靜音＋黑屏，強制遺忘這間房並醒在同層另一間荒廢空房、理智 −35（決策 3）。
   - 離開 Level 13 後保留 2 分鐘「殘留消沉」低語（註腳 6）。
2. **再生冰箱與復古雜物（B05＋B07）**：`l13_fridge` 開門呈現四層滿架（圖 5）；可拿預包裝微波餐、復古黑汽水、小橘汁（吃多漲倦怠、無法高價轉賣），無人注視一段時間後自動清舊補新。
3. **狀態不一致的電梯（B08）**：正常選層（含跨帶 1F / 140F / 275F–290F）（45%）、停運貼紙（25%）、亂停錯層閃燈（20%）、半開漆黑井道（10%）。
4. **住戶 NPC 與第 283 層 B.N.T.G. 據點（B09）**：一般樓層含冷漠／偏執十年住戶；283 層設 B.N.T.G. 辦事處（有息清醒復健消倦怠＋出口情報）、再聯盟志工（`S06`）、283 層倖存者、B.N.T.G. 總部門，以及 277F Michael Corvette 訪談遺址彩蛋。
5. **10 個本層微小事件與 6 個拍攝地標（B10）**：併入單一 `Level13Events`，含隔壁悶響敲門、昨天還在的人空房、冰箱壓縮機自動補滿、電視重播同句、手上舊物消失、暗綠閃燈走廊、電梯空響跳號、無限上行樓梯預兆、黃牆靜電分辨、災損區結構呻吟；透過 `Evidence.registerSceneSpot` 登記 6 處拍攝目標。

---

## 五、出入口完整接線表

### 1. 進入（別層 → `"13"`）
| 來源 | 載體 | 狀態 | 落點 |
|---|---|---|---|
| Level 0 | 玻璃門 `AnomalyPortalDoorBlock.GLASS` | 已接鍵（B02 開通） | 277F 標準走廊 |
| Level 4 | 暗鏡 `Level4Exit.MIRROR_13` | 已接鍵（B02 開通） | 277F 標準走廊 |
| Level 9 | 森林邊緣溫室 `Level9Exits` | 已接鍵（B02 開通） | 277F 標準走廊 |
| Level 12 | 脫出流程打開的房門（決策 2） | B02 加入清單 | **290F 最頂層走廊** |
| `/backrooms tp 13` | 指令 | B02 開通 | 277F 標準走廊 |

### 2. 離開（`"13"` → 別層，B08 實裝提示與全部接線）
| 目標 | 載體 | 模糊線索／觸發 |
|---|---|---|
| `"0"`（已開放）、`"114"`、`"327"`、`"395"`、`"410"` | 單調異樣門 | 門縫透出舊地毯／異樣潮氣，右鍵推開 |
| `"11"`（已開放） | 283F B.N.T.G. 便捷門＋總部門 | 通往新時代廣場或 B.N.T.G. 總部 |
| `"70"`、`"208"` | 1F 底層往下樓梯／電梯 | 往下越走越冷的混凝土梯井 |
| `"157"` | 無人房自然生成西洋棋盤＋雙椅 | 右鍵觸摸自然生成的棋盤（人造無效） |
| `"235"`／`"275"` | 標示「235」的門／紅門 | 門牌字樣／漆成暗紅的孤門 |
| `"289"` | 較深黃色牆面 | 嘗試切入（部分為假牆會失敗提示） |
| `"280"` | 290F 罕見無限上行樓梯 | 爬上去彷彿沒有盡頭 |
| `"387"` | 進入任一公寓極低機率觸發 | 門後空間微震切出 |

---

## 六、範圍契約（防止無限膨脹）

- **Core Spine（B01–B03）**：企劃與 7 圖建檔、動態維度 `level_13`、三區帶 16 層公寓與樓梯骨架、`l13` 暫代結構檢查、290F/277F 雙落點、Level 12 雙向接線與守門測試。
- **First Playable（B04–B12）**：128/64 labPBR 材質與家具、四層開門冰箱、7 個固定場景 `S00`～`S06` 與 QC 四聯圖、倦怠系統、四態電梯、283 層 B.N.T.G. 據點與總部門、全出入口、10 微小事件、CC0 聲景、6 拍攝地標與雙模式 1080p 實機測試。
- **Parking Lot（本輪不做）**：Fandom `level13_fd`（玻璃瘋狂）、Level 62/151/210 等尚未實裝層的入口端、真實品牌商標。

---

## 七、施工藍圖（B01～B12）

| 批次 | 只做什麼 | 過關標準 |
|---|---|---|
| **B01** | 企劃與〈場景對照〉定案、7 張圖歸檔、`README.md` 與 `CREDITS.md` 更新 | 文件齊備、版權完整 |
| **B02** | `dimension_type/level_13.json`、`biome/level_13.json`、`Level13`、`Level13Plan`、`Level13ChunkGenerator`（暫代方塊）、`Level13Travel`、接通 Level 12 出口、`Look.LEVEL_13` | 動態開關、290F/277F 雙落點、樓梯連通、`ArchitectureGuardTest` 過 |
| **B03** | `Level13LayoutTest`、`Level13RichnessGuardTest`、`Level13ClientTest`（基礎連通與三區帶截圖） | `gradlew build` 與 `-Plevels=13` 全綠 |
| **B04** | `tools/make_level13_assets.py` 產生 128px 建築材質（`_n`/`_s`＋9 變體）與 `l13_` 方塊、`make_level_block_drops.py` | 替換暫代建築方塊、`LevelBlocksTest` 過 |
| **B05** | `l13_` 家具與道具（含開門四層冰箱、雙格床 `LongBedBlock`、`MultiPartPropBlock` 流理台）、`Level13Shapes`、更新 `KEEP` | 碰撞貼合、冰箱門四層明確 |
| **B06** | `Level13Scenes`（`S00`～`S06` 固定地塊與機位）＋ `tools/make_level13_qc_sheet.py` | 7 張四聯 QC 對照圖誤差 `≤ 5%` |
| **B07** | `Level13Apathy` 倦怠系統（0–100 四階段＋滿格醒於空房）、再生食品、離層消沉與 `Level13Client` 暖黃暗角 | 單元測試與冰箱補貨實機通過 |
| **B08** | `Level13Elevator` 四態電梯＋全部出入口與 `ExitSigns` 模糊提示 | 已開放層（0、11）傳送過，未開放層提示且不傳 |
| **B09** | `Level13Residents` 一般住戶＋283 層 B.N.T.G. 據點（總部門、復健、再聯盟）＋277F 訪談遺址 | NPC 巡遊互動、總部門撤離通過 |
| **B10** | `Level13Events` 10 微小事件、CC0 聲景 `sounds/level13/`、`Evidence` 6 處地標 | 事件測試、地標計分、`ServerState` 過 |
| **B11** | `level_packs.json`、`LevelPacksTest`、`LevelAtlasClientTest`、`-Plevels=atlas -PwriteAtlas`、`各層收集.md`、`roadmap/index.html` | 單層大圖 `≤ 8192`、無紫黑格、`build` 全綠 |
| **B12** | `-Plevels=13 -Pfullres` 與 `-Pshaders` 雙模式 1080p 全段實機測試、7 圖目檢與交接 | 全綠、移交使用者試玩點頭 |

---

## 八、開工前防踩雷清單（依 `CLAUDE.md`）

1. **ID 前綴** `l13_`，新方塊先查全站撞名。
2. **動態維度**：禁建 `dimension/level_13.json`，一律 `Level13.is/open/active`。
3. **靜態狀態**：倦怠狀態、冰箱冷卻、電梯狀態、事件冷卻一律接 `ServerState.track(...)`。
4. **套件邊界**：`level13` 不 import 別層；判斷來自 Level 12 一律用 `BackroomsDimensions.is(player.level(), "12")`。
5. **不新增 `END_SERVER_TICK`**：每 tick 邏輯集中於單一 `Level13Events`（透過 `PlayerTicks`），只在層內有人時運作。
6. **床類方塊**：B05 必須走 `core/LongBedBlock` 並加進 `tools/make_long_beds.py`。
7. **內容原創**：訪談筆記、紙條、低語全部改寫，不照抄原文譯文。

---

## 九、實作紀錄

### 2026-12-17 B01 企劃建檔（Antigravity）
- 建立主企劃書與〈場景對照〉附件、歸檔 7 張參考圖片（`S00`～`S06`）、更新 `docs/5-樓層/README.md` 與 `CREDITS.md`。

### 2026-12-17 B02＋B03 動態維度、三區帶骨架與守門實機驗證（Antigravity）
- 實作 `dimension_type/level_13.json`、`worldgen/biome/level_13.json`、`Level13.java`、`Level13Plan.java`、`Level13ChunkGenerator.java`（暫代原版方塊）、`Level13Travel.java`、`Level13Client.java`；接通 `"13"` 與 Level 12 出口清單（`Level12Escape.DESTINATIONS`）及 `Look.LEVEL_13`。
- 依初版截圖目檢修正三項結構問題：① `Band.GROUND`／`Band.MID` 基準改為 `CELL=24` 整數倍 `±15,984`，消除跨區傳送落進房牆／電梯門；② 層高改 `FLOOR_H=5`（`y=16..96`，獨立天花板與嵌入式燈具＋5 階連續螺旋樓梯）；③ 走廊兩側外圍牆統一改為 `WALL_CMU`，不再露出鄰戶牆色。
- 驗證：`.\gradlew.bat build --no-daemon` 全數通過（606 項測試，含 `ArchitectureGuardTest`、`LevelBlocksTest`、`LevelPacksTest`、`Level12EscapeTest`、`Level13LayoutTest`、`Level13RichnessGuardTest`）；`.\gradlew.bat runClientGameTest -Plevels=13 --no-daemon` 通過並完成 5 張截圖目檢（`l13_b02_290f_arrival.png`、`l13_b02_277f_corridor.png`、`l13_b02_283f_bntg.png`、`l13_b02_mid_disaster.png`、`l13_b02_1f_ground.png`）。
- 截圖：[290F 落點](圖片/Level13-溫水煮青蛙/實機畫面/l13_b02_290f_arrival.png)、[277F 長廊](圖片/Level13-溫水煮青蛙/實機畫面/l13_b02_277f_corridor.png)、[283F 套房](圖片/Level13-溫水煮青蛙/實機畫面/l13_b02_283f_bntg.png)、[中段災損帶](圖片/Level13-溫水煮青蛙/實機畫面/l13_b02_mid_disaster.png)、[1F 底層](圖片/Level13-溫水煮青蛙/實機畫面/l13_b02_1f_ground.png)。

### 2026-12-17 B04＋B05＋B06 128/64 labPBR 材質、49 種家具／結構方塊與 7 張還原場景（Antigravity）
- **B04＋B05**：建立 `tools/make_level13_assets.py` 產製 49 種 `l13_*` 方塊之 128px 建築貼圖與 64px 道具貼圖含 labPBR `_n`/`_s`（使用 12 套 ambientCG CC0 材質紋理）；實作 `Level13Blocks.java`、`Level13LampBlock.java`（4 態嵌入式天花板燈＋`Axial`）、`Level13PropBlock.java`、`Level13FridgeBlock.java`（兩格高 90° 可開關四層滿架冰箱，已接軌無實體單機開關）與 `Level13TvBlock.java`。將 `l13_resident_bed`／`l13_bntg_bed` 納入 `tools/make_long_beds.py` 並以 `tools/make_level_block_drops.py` 完成 49 項掉落表與 `level_blocks` 標籤；同步更新 `en_us.json`、`zh_tw.json`、`CREDITS.md`、`level_packs.json`（`pack_001` 擴為 16 層）、`LevelPacksTest`、`LevelAtlasClientTest` 與 `level_atlas.json`。`Level13ChunkGenerator.stateAt` 完整取代原版暫代方塊（保留 `blockAt` 給純單元測試），並預留 `LongBedBlock` 腳格空間。
- **B06**：建立 `Level13Scenes.java`（`S00`～`S06`）、`Level13ScenesTest.java`、`/backrooms l13scene <S00..S06>` 指令與 `tools/make_level13_qc_sheet.py`；在 `Level13ClientTest` 補上 `scenes` 雙模式 1080p 截圖與 `LongBedBlock`＋閃爍燈容許之一致性驗證。
- **目檢與驗證**：
  - `.\gradlew.bat build --no-daemon` 過關（含 `Level13ScenesTest`、`LevelBlocksTest`、`LevelPacksTest`、`ArchitectureGuardTest`）。
  - `.\gradlew.bat runClientGameTest -Plevels=atlas -PwriteAtlas --no-daemon` 過關（`level_13` `0` 借用他層、`0` 紫黑格）。
  - `.\gradlew.bat runClientGameTest -Plevels=13 -Psections=scenes -Pfullres` 與 `-Pshaders`（Iris + ComplementaryUnbound）雙模式 1080p 全過，產出並逐張目檢全部 7 張四聯對照圖（`docs/6-畫面規範/圖片/實機畫面/level13/qc_S00.jpg`～`qc_S06.jpg`），依初版目檢修正 `S00` 頂角線貼牆朝向、`S04` 冰箱牆距及 `S05` 俯仰/FOV（`60°`）完整收入四層冰箱門架。
- 下一步：B07（`Level13Rules`／`Level13Events` 倦怠與清醒數值系統＋強制休眠懲罰）。

### 2026-12-18 B07＋B08＋B09 倦怠系統、四態電梯與出入口、283F B.N.T.G. 據點（Antigravity）
- **B07**：於 `tools/make_level13_assets.py` 新增 64×64 像素食品圖示並實作 `Level13Items.java`（`l13_microwave_meal`、`l13_retro_cola`、`l13_mini_orange_juice`）；完成 `Level13Apathy.java`（`l13_apathy` 0–100 四階段＋`l13_linger` 離層 2 分鐘消沉低語、無人注視下自動補滿空冰箱、滿 100 強制黑屏重扣 35 理智並醒於同層空房）、`Level13FridgeBlock.java`（開門取食與排程補貨）與 `Level13Client.java`（30 以上暖黃暗角）。
- **B08**：實作 `Level13Elevator.java`（正常 277F／283F／290F／144F／1F 巡迴＋蹲下上樓／1F 往 Level 70 下降、停運、亂停跳層與卡死扣理智）與 `Level13Exits.java`（283F B.N.T.G. 往 Level 11 便捷門、走廊往 Level 0／114／327／395／410 異樣門、`235`/`275` 門、真假各半深黃牆 `289`、僅自然生成有效之西洋棋盤 `157`、1F 往下 `70`/`208` 與 290F 往上 `280` 梯井＋極罕見 `387`，並接入 `ExitSigns`）。
- **B09**：實作 `Level13Outpost.java`（283F `Cell (1, 0)` B.N.T.G. 免費住宅計畫據點含 `OutpostDoorBlock.of("bntg")`、再聯盟救護床區、Level 11 門與補貨冰箱，以及 277F `Cell (0, -1)` Michael Corvette 訪談遺址）與 `Level13Residents.java`（`bntg_rep`、`bntg_rehab` 有息硬幣／借款復健＋5 分鐘免疫、`realliance_medic`、`survivor_283` 與一般樓層慵懶／偏執住戶）；同步更新 `bntg.json`、`Level13ChunkGenerator.stateAt`、`/backrooms l13bntg`／`l13apathy` 指令與中英翻譯。
- **目檢與驗證**：
  - 修正實機目檢發現的 `Level13TvBlock.ON` 屬性名稱不一致（`lit` → `on`），消除 `l13_tv` 紫黑破圖。
  - `.\gradlew.bat build --no-daemon`（含 `Level13MechanicsTest`、`ArchitectureGuardTest`、`LevelBlocksTest`、`LevelPacksTest`）與 `.\gradlew.bat runClientGameTest -Plevels=13 -Psections=mechanics -Pfullres --no-daemon` 全過；目檢兩張 1080p 實機圖零紫黑格。
- 截圖：[283F B.N.T.G. 據點](圖片/Level13-溫水煮青蛙/實機畫面/l13_b09_bntg_outpost.png)、[277F Michael 訪談房](圖片/Level13-溫水煮青蛙/實機畫面/l13_b09_michael_277f.png)。
- 下一步：B10（`Level13Events` 10 微小事件、CC0 聲景 `sounds/level13/`、`Evidence` 6 處拍攝地標）。

### 2026-12-18 B10＋B11＋B12 實錄 CC0 聲景、10 微小事件、6 拍攝地標與全段總驗收（Antigravity）
- **B10**：建立 `tools/make_level13_audio.py`（自 Freesound.org 與 Wikimedia Commons 下載並驗證 **10 個音效事件 / 83 支獨立實錄 CC0 1.0 單聲道 `.ogg` 音效，零合成聲**，涵蓋 `l13_corridor_hum` 10 支、`l13_apartment_ambience` 8 支、`l13_fridge_hum` 8 支、`l13_knock_muffled` 9 支、`l13_tv_static` 8 支、`l13_elevator_bell` 8 支、`l13_elevator_move` 6 支、`l13_yellow_buzz` 8 支、`l13_groan` 9 支、`l13_footsteps_above` 9 支）並合併進 `sounds.json`；實作 `Level13Events.java` 涵蓋分區環境低鳴（走廊 vs 公寓）、10 個微事件、6 句專屬低語（`Whispers.ownLines`）與 6 處 `Evidence.registerSceneSpot` 拍攝地標（277F 長廊、144F 暗綠廊、283F B.N.T.G. 據點、補滿冰箱、再聯盟海報牆、277F Michael 訪談房），同步接入 `Level13.java` 與 `Level13Elevator.java`。
- **B11**：同步更新 `CREDITS.md`、`docs/3-合成/各層收集.md`、`roadmap/index.html` 與中英文語系，並於全段實機紀錄核對後修正 `event.noclip_backrooms.l13.elevator_empty_chime` 翻譯鍵。
- **B12 總驗收**：
  - `.\gradlew.bat build --no-daemon`（含 `Level13EventsTest`、`Level13MechanicsTest`、`Level13ScenesTest`、`Level13LayoutTest`、`Level13RichnessGuardTest`、`ArchitectureGuardTest`、`LevelBlocksTest`、`LevelPacksTest`）全過。
  - `.\gradlew.bat runClientGameTest -Plevels=atlas -PwriteAtlas --no-daemon` 全過（`level_13` 單層圖集 `0` 借用他層、`0` 紫黑格）。
  - `.\gradlew.bat runClientGameTest -Plevels=13 -Pfullres --no-daemon` 全段（`core`＋`scenes`＋`mechanics`＋`events`）與 `.\gradlew.bat runClientGameTest -Plevels=13 "-Psections=scenes,events" -Pfullres -Pshaders --no-daemon`（Iris + ComplementaryUnbound）皆過關，7 張四聯對照圖重產與 spot-check 完成。

### 2026-12-18 公寓與公共空間擴充指南 Phase 1（解放 15 種精品方塊＋真正衛浴與公寓房門）
- **解放 15 種現成方塊進一般樓層**：將原本僅出現在 `Level13Scenes`/`Outpost`/`Exits` 的 `l13_tv`、`l13_door_white`（~75% 關閉／~25% 虛掩／重毀區 40% 缺門）、`l13_wall_cabinet_white`、`l13_swing_lamp`、`l13_wicker_lamp`、`l13_tab_curtain`、`l13_laundry_basket`、`l13_black_satchel`、`l13_floor_shoes`、`l13_outlet`、`l13_crown_molding`、`l13_smoke_detector`、`l13_floor_linoleum_white`、`l13_exit_sign_red`、`l13_realliance_poster` 正式接進全 290 層一般走廊與西／東戶公寓，並徹底移除浴室誤放廚房流理台（`l13_kitchenette`）與雙浴缸重複問題。
- **新增 9 種 Phase 1 衛浴與居家方塊**（獨立腳本 `tools/make_level13_upgrade_p1.py`，含雙貼圖與 64px labPBR）：`l13_toilet`、`l13_bath_vanity`、`l13_towel_rack`、`l13_wardrobe_lower`、`l13_wardrobe_upper`、`l13_bookshelf`、`l13_microwave`、`l13_radiator`、`l13_dinette_table`（目前全層 `Level13Blocks` 共 **58 種**方塊）；並補齊西／東戶浴室天花板吸頂燈照明。
- **紅線與守門測試**：`Level13Exits.doorExitKey` 加上 `dy == 1 || dy == 2` 防護並經 `Level13RichnessGuardTest.normalApartmentDoorsNeverTriggerExits` 實證一般房門與內門皆不誤觸發傳送門；`Level13RichnessGuardTest` 同步檢查合法 `DoorBlock`、浴室零流理台＋完整三件衛浴＋牆掛承重＋所有 Phase 1 方塊實際生成。
- **雙模式 QA 與對照回歸**：`.\gradlew.bat test --tests "dev.noclip.backrooms.level13.*"`、`ArchitectureGuardTest`／`LevelBlocksTest`／`LevelPacksTest`、`runClientGameTest -Plevels=atlas -PwriteAtlas`（`level_13` `125` 方塊狀態、`62` 方塊、`0` 借用他層），以及無光影／Complementary Unbound 光影 1080p `-Psections=scenes,upgrade_p1`＋`tools/make_level13_qc_sheet.py`（`qc_S00`～`qc_S06` 零走樣）全數過關與肉眼目檢完成。

### 2026-12-18 公寓與公共空間擴充指南 Phase 2（4 種公寓戶型 × 3 種生活階段敘事變體）
- **4 種平面格局＋鏡像**：於 `Level13Plan` 新增 `AptLayout`（`STANDARD`、`FOYER_CLOSET`、`CRAMPED_STUDIO`、`WIDE_SUITE`）與 `STANDARD` 鏡像配置（固定 `277F Cell (1, 0)` 為基準參考戶型），同步在 `Level13ChunkGenerator` 實作西／東戶差別隔間、玄關衣帽短牆與獨立書房／主臥，並修正 `LongBedBlock` 雙格床頭置放與床尾淨空。
- **3 種生活階段＋4 種叙事道具**：新增 `LifeStage`（`NEWLY_MOVED_IN` 剛搬入、`LANGUISHING` 滯留期、`DECADE_VANISHED` 十年空置消失）與 `l13_meal_clutter`、`l13_tipped_cup`、`l13_old_books_stack`、`l13_wall_calendar`（獨立腳本 `tools/make_level13_upgrade_p2.py`，全層共 62 種 `l13_*` 方塊），並依階段切換室內電視重播與房門虛掩／微調開門比例。
- **驗證與目檢**：新增 `Level13ApartmentsTest` 全數覆蓋 4 戶型 × 3 階段共 12 種組合與三區分房審計，連同 `Level13RichnessGuardTest`、Atlas（`141` 方塊狀態、`66` 方塊、`0` 借用）、與雙模式 1080p `scenes,upgrade_p2`＋`qc_S00`～`qc_S06` 全綠與肉眼確認通過。

### 2026-12-18 公寓與公共空間擴充指南 Phase 3（走廊門牌／電梯指示 ＋ 4 種公共機能室 ＋ 團塊災損層）
- **走廊細節與門牌／電梯面板**：新增 `l13_apt_plate`、`l13_elevator_indicator`（`Level13IndicatorBlock` 依 `ElevatorState` 顯示正常／錯亂／停用三態）、`l13_fire_hose_box`、`l13_trash_chute`、`l13_breaker_panel`，於 `Level13Exits.hintsInChunk` 替每戶與公共間自動產生門牌編號並避開既有出口提示。
- **4 種公寓公共機能室（各 2 變體）**：將約 14.5%（於 `1F GROUND` 與 `283F` 外圍強化信箱廳比例）非核心、非 `Scenes`/`Outpost`/非出口門槽替換為 `LAUNDRY_ROOM`（`l13_washer_dryer` 滾筒機與摺衣桌）、`ICE_VENDING_ALCOVE`（`l13_ice_machine` 與 `l13_vending_machine`，每日限領 3 罐冷飲由 `ServerState.track` 追蹤）、`JANITOR_CLOSET`（`l13_mop_bucket` 與可翻閱 4 則失蹤住戶紀錄的 `l13_registry_ledger`）與 `MAILBOX_LOBBY`（`l13_mailbox_bank` 編號信箱牆）；合計新增 **14 種** `l13_*` 方塊（獨立腳本 `tools/make_level13_upgrade_p3.py`，全層註冊 **76 種 `l13_*` 方塊**／全模組 1620 種方塊）。
- **去網格化團塊災損層與搜救痕跡**：移除 `% 9`／`% 6` 規則洞穴，改由 `Level13Plan.isClusterBreach`／`isClusterDebris` 在 140F–155F 與 283F 外圍形成斜角天花／樓板塌陷與瓦礫團塊，搭配 `l13_rebar_rubble`、`l13_rescue_mark`（再聯盟搜救噴漆）與緊貼門框無碰撞 `l13_caution_tape`；同步修正販賣機取飲提示原誤顯示 `"Air"` 與加寬門牌／貼齊警戒帶。

### 2026-12-18 公寓與公共空間擴充指南 Phase 4 ＋ 最終全量驗收
- **283F 據點延伸、活起來的住戶與高倦怠微異常**：
  - 於 `Level13Outpost` 外緣安全位置（避開 `S04`～`S06` 取景框、總部門、Level 11 便捷門與人員動線）補齊雙層 `l13_mailbox_bank`、書架＋`l13_registry_ledger` 復健名冊、飲水摺疊桌與茶杯、`l13_wall_calendar` 與 `l13_realliance_poster`。
  - 於 `Level13Residents` 新增蹲下右鍵緊閉非出口 `l13_door_white` 的「隔門敲門」機制（播 `l13_knock_muffled` 音效且不推開門扇，傳回 4 句悶在門後的回應）；實作房內住戶自然初始朝向、6 格內緩慢轉頭注視玩家、依玩家 `Level13Apathy` 分段（`< 30` / `30..64` / `>= 65`）切換台詞，以及 283F 據點人員微擺頭與灰字低調交談（全數納入 `ServerState.track` 與既有 `PlayerTicks`）。
  - 於 `Level13Events` 依原文註腳 3＆4 實作依戀期（`apathy >= 65`）房內微異常：對玩家視線後方非關鍵雜物進行低頻置換，並將最近電視開啟、播 `l13_tv_static` 且連續兩次吐出一字不差的「原文重播台詞」。
- **最終全量驗收結果（全部於最終碼狀態重跑過關）**：
  - JUnit 與守門：`.\gradlew.bat test --tests "dev.noclip.backrooms.level13.*" --no-daemon`（含 `Level13LayoutTest` `< 4.0 ms/chunk`、災損比例、樓梯連通、`Level13RichnessGuardTest`、`Level13ApartmentsTest`、`Level13ScenesTest` 等）與 `ArchitectureGuardTest`／`LevelBlocksTest`／`LevelPacksTest` 全數 PASS。
  - Atlas：`.\gradlew.bat runClientGameTest -Plevels=atlas -PwriteAtlas --no-daemon` PASS（`[LevelAtlas] level_13: 177 block states seen, 80 blocks, borrows 0 textures`、`4096x4096`）。
  - 雙模式 1080p Gametest：`.\gradlew.bat runClientGameTest -Plevels=13 -Pfullres --no-daemon` 全區段（`core`、`scenes`、`mechanics`、`events`、`upgrade_p1`～`upgrade_p4`，29 張 1080p 截圖）與 `.\gradlew.bat runClientGameTest -Plevels=13 "-Psections=scenes,events,upgrade_p1,upgrade_p2,upgrade_p3,upgrade_p4" -Pfullres -Pshaders --no-daemon`（22 張光影 1080p 截圖）皆 PASS，且重產並目檢全部 7 張對照四聯圖 `docs/6-畫面規範/圖片/實機畫面/level13/qc_S00.jpg`～`qc_S06.jpg`（零紫黑格、零走樣）。
- **待使用者親手實機試玩點頭**：雙落點體感（Level 12→290F、他層→277F）、倦怠 0–100 階段與高倦怠期視線後方置換＋電視逐字重播、283F 有息硬幣／借款復健、四態電梯巡迴、四種公共機能室互動（販賣機日限／名冊翻閱）、隔門敲門音效與住戶分段對話、140F–155F 團塊災損動線及整體音量平衡。
