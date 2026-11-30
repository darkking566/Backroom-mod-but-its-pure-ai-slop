# 專案規範（Claude、Antigravity 共用）

這裡只放長期有效的規則、環境、踩雷與定案方向。現況、待辦與試玩方法在 `tasks/todo.md`；逐次細節（改了哪些檔、跑了哪些測試）在 `git log`。本檔維持 100 行內，過時的刪掉。

## 協作規則

- 大家（Claude、Antigravity）都在同一個資料夾輪流工作；同一時間只由一邊修改或執行 Gradle，避免互相覆蓋或鎖檔
- 動手前先看 `git status`、本檔與 `tasks/todo.md`；每完成一項只提交自己的改動，現況或待辦有變就更新 `tasks/todo.md`
- 不改寫歷史、不強制覆蓋、不發布；推送前先抓 GitHub 合併朋友的進度，經使用者同意才推
- 不碰 `run/saves`，不代為同意 EULA
- 程式和資源照樓層分資料夾（`level0`、`level1`、……），跨樓層共用的放 `core`，怪物放 `monsters`；什麼放哪見 `README.md`
- 做樓層畫面、方塊、道具、模型時照 `docs/6-畫面規範/風格規範.md`（整格的面 128、道具 64、labPBR、CC0、髒舊變體編號、燈的四種狀態、光影設定）與 `docs/6-畫面規範/每層流程.md`（每層的步驟與驗收）
- 企劃書全部在 `docs/`（總目錄 `docs/README.md`）：1 遊戲玩法、2 玩家能力值、3 合成、4 怪物、5 樓層；新企劃寫進對應章節，不要在 `docs/` 底下另開企劃檔；6 畫面規範不是企劃、是做東西要照的規範；文件的檔名與資料夾用中文（章節目錄頁 `README.md` 與圖片檔名除外）；樓層每層一個檔 `docs/5-樓層/<三位數序號>-Level<編號>-<中文名>.md`（序號＝閱讀順序，附件加括號接在後面），圖片放 `docs/5-樓層/圖片/<層>/`
- 外部素材（音效、照片材質、模型）的出處與授權一律寫進 `CREDITS.md`
- 分工（2026-11-26 起，細節見 `docs/README.md` 的「分工」）：
  - 朋友（GitHub）：Level 0 與之後的新樓層
  - Claude：物件建模（先做各層會敲掉變資源的家具與物品，之後才是武器、醫療）、物品在世界裡的分布與擺放（2026-11-27 起）、跨樓層出口、怪物 AI 與生怪、測試
  - Antigravity（Gemini）：合成系統、物品、工具、武器、寶箱、怪物模型

## 環境

- Fabric・Minecraft 26.2・Java 25・模組代號 `noclip_backrooms`
- 專案在兩台電腦上出現過：`Desktop\Backroom` 與 `D:\Workspace\Personal_Project\Backroom-mod-but-its-pure-ai-slop`，路徑以當下那台為準
- Java 25：`D:\Workspace` 這台是 `C:/Program Files/Eclipse Adoptium/jdk-25.0.5.10002-hotspot`（`JAVA_HOME` 已設）；`Desktop\Backroom` 那台最後記的是 `C:/Program Files/Microsoft/jdk-25.0.5.102-hotspot`
- Blender 5.3：`Desktop\Backroom` 那台在 `E:/SteamLibrary/steamapps/common/Blender/blender.exe`（`D:\Workspace` 這台沒找到）；使用者開著的那個連著 MCP，自己用背景模式另開，不動它
- 使用者本機 `run/` 開著 Iris＋Complementary Unbound（後室版）；推薦設定在 `docs/6-畫面規範/光影設定/`，光影包授權不允許修改或散佈
- `-Pshaders` 要 `run/mods` 有 Iris、Sodium，且光影包在 `run/shaderpacks/` 是**解壓後的資料夾**、名字跟 `docs/6-畫面規範/光影設定/` 的 `.txt` 一樣（`ComplementaryUnbound_r5.10_Backrooms`），放 zip 會「Pack is not valid」退回無光影；`D:\Workspace` 這台 2026-11-28 已從 Modrinth 補齊
- 照片材質一律 ambientCG CC0，快取在 `tools/.cache/`（不進 git）

## 測試開關

- `gradlew build`：單元測試；`runClientGameTest -Plevels=0,1,0.1,2,3,4,look,horror,floors,field,frontrooms,film,props,story,atlas,tape`（依套件挑測試類別）
- 實機測試預設 854×480、30 fps（省電腦效能）；要看畫面品質的截圖加 `-Pfullres` 回到 1920×1080
- `-PwriteAtlas`：`-Plevels=atlas` 把重算的各層借用貼圖寫回 `level_atlas.json`（新樓層或新借方塊後跑一次；平常只檢查，漏了就失敗）
- `-Psections=a,b`：只跑某層的指定段落（Level 0.1、1、3 有分段；Level 2 有 `boiler`）；`-Pshaders`：測試時複製 `run/` 的 Iris、Sodium、光影包並套推薦設定
- 舊的環境變數 `NOCLIP_TEST`、`NOCLIP_ONLY` 仍可用
- 已知偶發：Level 0 隨機事件檢查（黑影時有怪物、卡住的落點）、Level 1 `hounds`／`secrets` 段、Level 1 開頭閃爍牆；重跑通常會過

## 踩雷（會重犯的）

- **兩邊同時跑 Gradle 會弄壞 `build/`**（EOFException、`build/run` 被清掉、編譯讀到寫一半的類別）：一次只一邊跑；要截圖先複製出來
- **實體要先放進世界、再加標籤**：否則會被「讀檔時清掉舊實體」的事件當場刪掉（巡邏隊、微笑者、手臂、黑影都犯過）
- `run/mods` 的 Continuity 跟「分層重拼方塊貼圖」不相容：重拼失敗時這次遊戲自動停用分層（日誌有 `Re-stitching ... failed`）
- **方塊 ID 全站共用**：新方塊先查有沒有撞名（`corridor_floor`、`supply_crate`、`emergency_light`、`abandoned_car` 都撞過）
- 產生工具不要整支重跑：`make_level1.py` 已跟手放的素材脫節、`make_level0p1.py` 會重畫全部貼圖、`make_manila.py` 有路徑問題、`make_level0_realistic.py` 會覆寫 `pack.mcmeta`；只跑新函式或專用的小工具（如 `make_level1_texture_fixes.py`）
- 寫實貼圖規格：整格的面 128、道具 64（含 `_n`／`_s`）；朋友新加的 512 要用 `tools/resize_realistic.py` 縮
- **新增各層方塊後跑 `py -I tools/make_level_block_drops.py`**（可重跑）：它把新方塊加進 `level_blocks` 標籤並寫材料掉落；床、櫃、桌椅、箱子、電器這類要讓玩家帶走的先加進工具裡的 `KEEP`。沒跑的話 `gradlew build` 的 `LevelBlocksTest` 會失敗；借了別層方塊再跑 `-Plevels=atlas -PwriteAtlas`
- **後室樓層皆為動態維度（內嵌 Fantasy）**：不放靜態 `data/noclip_backrooms/dimension/level_*.json`（只留 `frontrooms.json` 與各層 `dimension_type/`、`worldgen/biome/`），新層用 `BackroomsDimensions.registerSpec(...)` 註冊；判斷或取得樓層一律用 `LevelN.is(...)`／`open(...)`／`active(...)`，禁止寫死 `server.getLevel(LevelN.LEVEL_N)` 或 `== LevelN.LEVEL_N`
- 世界生成只放方塊狀態不建方塊實體：靠方塊實體畫的家具會隱形 → `BackroomsProps.register` 在區塊載入時補建
- 重生事件裡新身體的附加資料可能還沒複製：判斷「進過後室」要看舊身體
- Minecraft 26.2：彩色方塊 `Blocks.BED.yellow()`、創造分頁 `CreativeModeTabEvents`、開畫面 `client.gui.setScreen`；後製濾鏡讀不到深度（畫手前被清、且深度是反的），遠處變暗改用霧
- 物品模型長度上限 3 格（超過就縮小再用 display 放大）；實體繪製一次吃四點，三角形要送成重複第三點的四邊形；第三人稱握法冷兵器 `[-90,0,0]`、槍 `[-90,180,0]`
- Windows 寫檔偶爾 Errno 22，加重試；shell 指令裡的反引號會被當成指令執行
- Complementary 的彩色光只認它自己列出的方塊，本模組的紅燈、綠燈不會投出彩色光；要改得修改光影包，授權不允許，所以不做

## 使用者定下的方向

- 遊戲大方向（2026-11-25 起）：恐怖、逃離後室；玩家是掉進後室的 M.E.G. 調查員（企劃全在 `docs/`）
- 建模順序：先做每層會敲掉變資源的物件（Level 0 先，以電影版為主），再做武器、醫療；合成表等建模定了再整個重做
- 物品風格：已移除 `realistic_items` 武器寫實材質包與 `ItemLook`（2026-11-28），武器與家具改回直接使用 Blender 模型
- 血量與理智：進過後室的人 10 血（主世界同），後室吃飽回血 ×0.25；基礎理智上限 100（與飽食度同寬），掉進後室先扣 5 點，無事件且亮處緩慢回升；每 5 級 +2 血、+10 理智；根治藥只補滿血，不把上限調回 20（2026-11-28）
- 企劃書與遊戲對不上時（2026-11-28 審查）：理智扣的速度照企劃書（數字是每秒）；派遣條件、怪物傷害、前室圍牆照遊戲；Level 0 EXIT 門照企劃書（程式已是每 8 區一扇，區從 560 格變 600 格是因為 `CELL` 從 7 改 10）
- 委託與配額方向（2026-11-28 改版定案）：取消返家自動開始 5 日配額／信用分催繳（保留 `/backrooms quota start` 手動指令），改為返抵 M.E.G. 研究所後由白色腳邊引導線與發光指揮官導向大廳櫃檯觸發劇情接取任務；第一次穿過纜線盡頭的門回來時（2026-11-29）改成過場：門的白光、醒來站在指揮官面前、他講完劇情後第一個任務（第 0 層勘查）直接指派、不能自選（`frontrooms/Briefing`）；第一趟就死掉的人由 M.E.G. 救回研究所、播救援版開場；第 1 個任務帶回來後兌換員走過來介紹通用貨幣，配額從這時開始；出發時可開新的一片（獨立維度）或加入隊友已開的那一片；任務要全隊都離開後室才結算；之後的任務（2026-11-29）改成 M.E.G. 一個接一個指派、不能選或放棄（`core/story/MissionChain`，10 個，每層 1～2 個，第 10 個之後等主樓層做完再加）：回到研究所自動結算、指揮官只給每個隊員經驗不給錢（錢只能靠賣東西給 M.E.G.），指揮官的話顯示在頭上和聊天欄（不播過場），講完全隊跳出下一個任務；打怪任務不寫「懸賞」；任務紀錄未來的顯示 ？？？（多人每名隊員皆發拍立得，背包設「任務」分頁檢視進度）
- 錢與配額（2026-11-29，使用者與朋友定；細節見 `docs/1-遊戲玩法/README.md`「後室通用貨幣、信用點與配額」）：後室裡只用「後室通用貨幣」（物品），信用點只在 M.E.G. 的人那裡用，唯一兌換是 M.E.G. 兌換員 1 枚＝10 點；配額恢復，改成每 5 天交通用貨幣（第一期 10 枚、每期 ×1.3），從第 1 個指派任務帶回來後開始；基礎物資便宜、合成品值錢；槍與模組武器之後才開放，軍需官先賣原版武器
- NPC 與地圖視覺規範（2026-11-28）：各樓層 NPC 具備巡遊／崗位互動／對話／偽裝者行為；Level 1 棄置車輛改為等比大型多格載具；導引紅線比照原版紅石 4 向自動相連並發光
- 第一趟地上電纜（2026-11-29 方案 A）：`tools/make_story.py` 升級 `guide_cable` 為 `64×64` labPBR 貼圖（`_n`/`_s` 含微光 LED）與 11 款 C1 平滑斜切雙線束靜態方塊模型（含銀灰大力膠帶、黃黑警戒膠帶、護線槽、線夾與防水接頭盒）
- 前室研究所取代石造公會（舊公會在舊存檔自動拆除）；前室外是原版自然地形；Level 0 綠色 EXIT 門很稀有（每 8 區一扇，見上一條）；撤離可在任何組織的據點
- Gamma 狙擊手一槍 14 傷（大於 10 血），使用者決定維持
- 被慢慢拉進後室的機制先不加；地表不要變地毯
- Level 0 每張地圖（300×300 的 Stage，一直重複）每種結構都要有，寧可放大地圖也不要缺（2026-11-29）：已改成每張都有馬尼拉房間、通往 0.1 的白色艙門、一扇綠色 EXIT 門、Hub 門與派對門；10 種區、非門出口本來就保證；樓梯間與中庭的機率高到等於保證
- 多人任務（2026-11-29，選 B）：目標隨人數增加——擊殺每多一人 +2、拍照每人一張（同一人重拍不算）、操作設施每多一人 +1、帶回物資乘人數、抵達不變；人數照派任務當下在線、進過後室的人
- 寶箱（2026-11-29）：後室裡的寶箱與箱子都不能敲掉、只能打開（`core/Treasure`）；目前樓層還淺，寶箱不出模組的武器、法杖、防具（軍械箱改出原版石劍、鐵劍等），槍和法杖之後再放到特定樓層
- 難度以原版亮度為準（光影版整體暗 30–40% 是光影包的曝光）
- 做到 200 層以上（2026-11-29 已實裝，細節見 `docs/5-樓層/README.md` 的「做到 200 層以上的技術規劃」）：方塊貼圖維持 128／64，換層只載當層貼圖（`LevelAtlas`），各層方塊敲掉掉材料（`LevelBlocks`），樓層分包下載（`LevelPacks`、`gradlew buildSplitPacks`）；樓層維度用到才建、全員離開 5 秒自動刪除（內嵌 Fantasy，`BackroomsDimensions`）；狐霖式死亡（`BackroomsDeath`：有活隊友不噴裝觀戰、隊友到下一層放煙火復活、單人死或整隊全滅才噴裝回 M.E.G.，安頓不設重生點僅供撤離）；「樓層工具包」是備用企劃，等使用者問過朋友才定
