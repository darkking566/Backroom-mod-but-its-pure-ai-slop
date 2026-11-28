# 畫面風格：寫實材質與攝影機濾鏡

所有人做畫面要照的規則在 [風格規範.md](風格規範.md)，每一層的步驟在 [每層流程.md](每層流程.md)，光影包的推薦設定在 [shaders/](光影設定/)。

目標是「找到的錄影帶」那種寫實後室畫面（使用者參考的是 CurseForge 模組包 Into The Backrooms - Found Footage，核心是 SpacePotato 的 Minecraft Backrooms Found Footage：https://modrinth.com/mod/minecraft-found-footage）。
那個模組是 GPL 授權、又只能跑在 1.20.1，所以一律自己做，不搬它的素材或程式。

看過它的遊戲截圖後的結論：它的方塊模型其實跟我們一樣是方塊，真正的差別在**光**——燈很少、光只照到燈附近、背光面和遠處是全黑、天花板磚比方塊小。所以這裡做的主要是「暗」和「藏住方塊格線」。

## 兩個部分，都可以關掉

| 部分 | 在哪 | 怎麼關 |
|---|---|---|
| 寫實材質包（Level 0、0.1、1、2、3、4） | `src/main/resources/resourcepacks/realistic/`，由 `core/look/Look` 登記成內建資源包，預設開啟 | 選項 → 資源包 → 關掉「後室：寫實材質」，就回到原本畫的貼圖 |
| 攝影機濾鏡（鏡頭變形、色差、泛光、偏黃褪色的錄影機色調、暗角、雜訊、掃描線、偶爾滾過的訊號線）與 REC 畫面字，加上「暗」：遠處沉進黑色、光只照到燈附近 | `post_effect/camcorder.json`、`shaders/post/camcorder.fsh`、`core/look/CamcorderOverlay`、`mixin/client/FogRendererDarkness`、`mixin/client/LightmapFalloff` | F7（控制設定裡的「後室 → 攝影機濾鏡」）；只在後室各層開，回主世界自動關 |

- 資源包是「同名覆蓋」：原本 `make_textures.py` 畫的貼圖和工具都沒動，關掉資源包就回到原樣。
- 濾鏡用的是原版的 post effect（跟旁觀苦力怕時的濾鏡同一套）。post effect 讀不到遊戲時間，所以 `Look` 每 tick 把時間寫進一張 1×1 的貼圖（`textures/effect/camcorder_clock.png`），濾鏡從那裡讀，雜訊才會動。
- 打開 GameRenderer 的 post effect 要用 mixin（`mixin/client/GameRendererAccess`）。
- 「暗」不在濾鏡裡做，而是改遊戲本身的兩個數值（只在濾鏡開著、人在後室時）：
  - 霧：`FogRendererDarkness` 把霧改成近乎全黑、從幾格外開始（Level 0 是 6～30 格），遠處就沉進黑暗。原本朋友的 Level 0 霧是黃色、12 格外才開始。
  - 光的衰減：`LightmapFalloff` 把光照表的「亮度設定」改成負的，暗的光被壓得比亮的多，燈附近亮、燈之間暗；濾鏡再補一點曝光。
  - 每層的強弱在 `Look.Mood`：現在的值（`core/look/Look.java`）：Level 0 霧 6～30 格、衰減 0.16；Level 3 是 6～32、0.12（Gamma 基地裡 20～90、0.03）；Level 4 是 16～62、0.05；天頂站 24～320、0.11；前室 398 的夜晚 4～34、0.14；其他層 9～44、0.11。
  - Level 0 的燈本身也減少了（`Maze.lampWorks`，朋友的程式，使用者同意後改）：各區大約一半的燈亮，其餘掛著壞掉的燈。
  - 為什麼不用深度在濾鏡裡做：遊戲畫手之前會清掉深度，濾鏡在那之後才跑，讀到的深度全是空的。另外 26.2 的深度是反的（近處 1、遠處 0）。

## 材質怎麼做

`py tools/make_level0_realistic.py` 會先畫 512 像素的彩色貼圖和 labPBR 的 `_n`、`_s`，存完自動交給 `tools/resize_realistic.py` 縮成規格書的尺寸（整格的面 128、道具 64）（裝 Iris 光影時才看得到），以及新舊對照 `docs/6-畫面規範/圖片/寫實材質對照/level0_realistic.png`。

- 照片材質來自 ambientCG（全部 CC0，可用在不公開原始碼、商業的作品）：地毯 Carpet016、髒污 Fabric028、紙紋 Wallpaper001A、水漬與霉 Wallpaper002A/B/C。第一次跑會自動下載到 `tools/.cache/ambientcg/`（不進 git）。
- 程式自己畫的：壁紙印花（照 Level 0 原始照片：細珠鍊直線之間是疊起來的 V 形，隔一欄錯開半格）、天花板礦纖板（針孔、細裂紋、斜邊；一格方塊四片，跟真的 60 公分磚差不多大，不再跟著方塊格線）、燈板（稜鏡擴散板、燈管、死蟲）、踢腳板、烤漆金屬。
- 模型：資源包也覆蓋三種日光燈的模型（`models/block/level0/fluorescent_light` 等），從「整塊發亮的方塊」改成「嵌在半格裡的燈具」，另一半是普通天花板磚；燈面用 `light_emission` 自己發亮。
- 不裝光影時遊戲不會用法線貼圖，所以凸起、凹陷的明暗（氣泡、天花板斜邊）也畫進彩色貼圖裡。
- 每種變體的意思跟原本的一樣（水漬、滴痕、霉、補丁、氣泡、破洞……），只是做成寫實的樣子；原本的出現機率也不變。
- `_n` 會稍微柔化並降低精度，不然照片的雜訊會讓檔案大一倍。

其他樓層各有一支工具，都沿用 `make_level2_realistic.py` 下載好的 ambientCG CC0 照片：`make_level0p1_realistic.py`、`make_level2_realistic.py`、`make_level1_realistic.py`（停車場 238 張，依名稱分成水泥、鋼、烤漆、木、布、磚、鏽或保留原畫；水泥只取照片的細紋、每張貼圖用照片不同的位置，避免整片地板重複同一塊斑；會動的閃爍壁紙不做；對照圖 `docs/6-畫面規範/圖片/寫實材質對照/level1_realistic.png`）、`make_level4_realistic.py`（辦公室，對照圖 `docs/6-畫面規範/圖片/寫實材質對照/level4_realistic.png`）、`make_level3_realistic.py`（發電站 86 張，紅磚與褐磚沿用 `brick_substrate` 順砌磚＋`Concrete034` 細紋，對照圖 `docs/6-畫面規範/圖片/寫實材質對照/level3_realistic.png`、`docs/6-畫面規範/圖片/實機畫面/level3_ingame.jpg`）。

## 看效果

`.\gradlew.bat runClientGameTest -Plevels=look`：進 Level 0，同樣幾個角度各拍三張（原本的貼圖／寫實材質／寫實材質＋濾鏡），截圖在 `build/run/clientGameTest/screenshots/`。

## 之後

這是試做。使用者看過、確定方向後，再決定：要不要全部樓層都換、資源包預設開或關、濾鏡預設開或關、Level 0 是朋友負責的（要先跟他說）。

## 寫實物品（2026-11-25 起）

物品、武器、裝備、家具改成跟樓層一樣舊舊髒髒的風格，放在內建資源包「後室：寫實物品」（`resourcepacks/realistic_items/`，預設開啟；關掉就回到 Gemini 原本的模型）。規範與做法見 [`寫實物品.md`](寫實物品.md)；工具 `tools/make_realistic_items.py`；比較圖在 `docs/6-畫面規範/圖片/物品比較圖/`；實機測試 `gradlew runClientGameTest -Plevels=itemlook`。
