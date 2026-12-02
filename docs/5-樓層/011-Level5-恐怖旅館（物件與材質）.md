# Level 5 物件與材質（企劃，部分已實作）

回到 [Level 5](011-Level5-恐怖旅館.md)。ID 是暫定，一律 `hotel_`／`beverly_`／`boiler_` 開頭。

- 整格方塊 128、道具 64，都要 `_n`／`_s`；照片素材只用 CC0。
- **髒舊變體只做鍋爐房**。主廳與貝弗莉室照原文要乾淨，改用「花色變體」避免重複感（風格規範的 9 種髒舊編號在主廳不用，這是本層例外）。
- Blender 3D 物件各自一張貼圖、不佔方塊大圖；方塊貼圖要控制在大圖 8192 以內（目標 150 張左右）。

## 一、方塊材質（52 種）

### 牆（14）
| ID | 名稱 | 長相 |
|---|---|---|
| `hotel_damask_red` | 紅金大馬士革壁紙 | 主走廊；深紅底暗金花紋，4 個花色變體 |
| `hotel_damask_green` | 墨綠金紋壁紙 | 圖書館、撞球室 |
| `hotel_damask_cream` | 米金條紋壁紙 | 客房區 |
| `hotel_damask_face` | 人臉壁紙 | 紅金壁紙的稀有版，花紋拼成一張臉，靠近才看得出 |
| `hotel_wainscot` | 紅木腰板 | 牆下半截，凹凸方框 |
| `hotel_wood_panel` | 整面紅木飾板 | 大廳、辦公室 |
| `hotel_gilded_molding` | 描金線板 | 牆頂飾條 |
| `hotel_marble_red` | 深紅紋大理石 | 柱身 |
| `hotel_marble_white_wall` | 白大理石牆 | 浴室、電梯廳 |
| `beverly_wall` | 象牙白描金牆板 | 舞廳 |
| `beverly_mirror_panel` | 古鏡牆板 | 舞廳；斑駁暗鏡 |
| `boiler_brick` | 燻黑紅磚 | 鍋爐房，9 髒舊變體 |
| `boiler_plaster` | 剝落白灰牆 | 鍋爐房員工區 |
| `boiler_riveted_plate` | 鉚釘鋼板 | 氣閘、爐區 |

### 地板（12）
| ID | 名稱 | 長相 |
|---|---|---|
| `hotel_carpet_scarlet` | 紅金地毯 | 走廊中央帶 |
| `hotel_carpet_border` | 地毯鑲邊 | 直邊與轉角，跟中央帶拼接 |
| `hotel_carpet_sage` | 米綠紅邊花毯 | 大廳（照片那款） |
| `hotel_carpet_fan` | 扇形 Art Deco 地毯 | 客房 |
| `hotel_walnut_floor` | 黑胡桃木地板 | 高反光 |
| `hotel_parquet` | 人字拼木地板 | 圖書館、客房 |
| `hotel_marble_white` | 白大理石 | 大廳，高反光 |
| `hotel_marble_checker` | 黑白棋盤大理石 | 電梯廳、浴室 |
| `beverly_dancefloor` | 放射紋舞池拼花 | 舞廳中央，多格拼成一個太陽紋 |
| `boiler_concrete` | 油污水泥地 | 9 髒舊變體 |
| `boiler_checker_plate` | 花紋鋼板 | 機台周圍 |
| `boiler_green_walkway` | 綠漆鐵走道 | 照片那款窄走道 |

### 天花板（8）
| ID | 名稱 | 長相 |
|---|---|---|
| `hotel_ceiling_ochre` | 橘黃灰泥天花 | 樑與樑之間 |
| `hotel_beam_painted` | 描金彩繪木樑 | 直、十字交會兩種 |
| `hotel_coffer` | 方格藻井 | 餐廳、圖書館 |
| `hotel_plaster_rosette` | 吊燈圓形灰泥花 | 吊燈底座 |
| `beverly_ceiling_gold` | 金箔天花 | 舞廳 |
| `beverly_skylight` | 彩繪玻璃假天窗 | 發微光，後面什麼都沒有 |
| `boiler_ceiling_slab` | 裸混凝土樓板 | 鍋爐房 |
| `boiler_ceiling_grate` | 頂部鐵格柵 | 上面看得到更多管線 |

### 管線與結構（10）
| ID | 名稱 | 長相／用途 |
|---|---|---|
| `boiler_pipe_lagged` | 布包保溫管（粗） | 米白；直、彎、三通 |
| `boiler_pipe_rust` | 鏽橘大管 | 直、彎 |
| `boiler_pipe_brass` | 黃銅細管束 | 沿牆 |
| `boiler_pipe_gas` | 黃色瓦斯管 | 沿地 |
| `boiler_pipe_leak` | 漏杏仁水的管 | 滴水粒子；空瓶可接（限次） |
| `boiler_railing` | 黑鐵欄杆 | 走道兩側 |
| `boiler_floor_grate` | 排水格柵 | 看得到下面的蒸汽 |
| `hotel_banister` | 紅木樓梯扶手 | 大樓梯、迴廊 |
| `hotel_brass_gate` | 黃銅伸縮柵門 | 電梯 |
| `hotel_arched_glass` | 拱形格窗玻璃 | 透白光但看不到外面 |

### 門與燈（8）
| ID | 名稱 | 長相／用途 |
|---|---|---|
| `hotel_room_door` | 客房門 | 深紅木、金色房號牌；鎖／開兩態 |
| `hotel_double_door` | 雙開拱形玻璃門 | 大廳 |
| `hotel_dark_door` | 深色木門 | 往 9 的出口 |
| `boiler_iron_door` | 鐵製防火門 | 貝弗莉室與鍋爐房之間 |
| `hotel_sconce` | 燭台壁燈 | 亮／昏／閃／壞四態 |
| `hotel_chandelier_iron` | 鐵藝蠟燭吊燈 | 四態 |
| `boiler_cage_lamp` | 鐵籠工作燈 | 四態 |
| `hotel_exit_light` | 銅框指示燈 | 電梯樓層指針燈 |

## 二、3D 物件（72 件）

「變體」欄的「完壞穿」＝完好／損壞／穿模三種（可帶走的物件照規範做）。尺寸單位是格（寬×深×高）。現成能直接用的：`vintage_chandelier`、`film_coat_rack`、`film_armoire`、`film_dresser`、`film_nightstand`（風格偏新，擺之前先比對）。

### 大廳與走廊（16）
| # | ID | 名稱 | 尺寸 | 互動／掉落 | 變體 |
|---|---|---|---|---|---|
| 1 | `hotel_front_desk` | 弧形接待櫃檯 | 3×1×1.2 | 抽屜房卡 | |
| 2 | `hotel_key_rack` | 鑰匙格櫃 | 2×0.3×1.5 | 拿房卡；缺哪把、哪間房就開著 | |
| 3 | `hotel_service_bell` | 服務鈴 | 小 | 按下：某扇門解鎖，也可能引來東西 | |
| 4 | `hotel_guest_book` | 住客登記簿 | 小 | 翻到自己的名字扣理智 | |
| 5 | `hotel_luggage_cart` | 黃銅行李推車 | 1×2×2 | 可推 | 完壞穿 |
| 6 | `hotel_suitcase` | 皮箱 | 1×0.5×0.5 | 容器 | 完壞穿 |
| 7 | `hotel_trunk` | 大旅行箱 | 1.5×1×1 | 容器 | 完壞 |
| 8 | `hotel_chesterfield` | 拉扣絨布沙發 | 3×1×1 | 可坐 | 完壞穿 |
| 9 | `hotel_striped_settee` | 條紋雙人沙發 | 2×1×1 | 可坐 | 完壞穿 |
| 10 | `hotel_wingback` | 高背翼椅 | 1×1×1.5 | 可坐 | 完壞穿 |
| 11 | `hotel_pedestal_table` | 單腳圓邊桌 | 1.5×1.5×0.8 | 上面放花 | 完壞穿 |
| 12 | `hotel_flower_vase` | 瓷花瓶蘭花 | 小 | 花永遠不謝 | 完壞 |
| 13 | `hotel_potted_palm` | 銅盆棕櫚 | 1×1×2 | | |
| 14 | `hotel_grandfather_clock` | 落地鐘 | 1×0.5×2.5 | 整點敲鐘（引怪） | 完壞穿 |
| 15 | `hotel_portrait` | 老畫像（6 款） | 1～2 寬 | 部分眼睛跟著轉 | 含空畫框 |
| 16 | `hotel_frame_cluster` | 小畫框牆 | 2×1.5 | 一張是出口線索 | |

### 客房（14）
| # | ID | 名稱 | 尺寸 | 互動／掉落 | 變體 |
|---|---|---|---|---|---|
| 17 | `hotel_brass_bed` | 黃銅床 | 2×3×1.2 | 休息 | 完壞穿 |
| 18 | `hotel_vanity` | 梳妝台＋橢圓鏡 | 1.5×0.5×1.7 | 照鏡事件 | 完壞穿 |
| 19 | `hotel_writing_desk` | 掀蓋寫字桌 | 1.5×1×1.3 | 信件、藍圖頁 | 完壞 |
| 20 | `hotel_banker_lamp` | 綠罩檯燈 | 小 | 開關 | 完壞 |
| 21 | `hotel_rotary_phone` | 轉盤電話 | 小 | 偶爾響起 | 完壞穿 |
| 22 | `hotel_radio_cabinet` | 木殼真空管收音機 | 1×0.5×1.2 | 失真廣播 | 完壞穿 |
| 23 | `hotel_wardrobe` | 雕花衣櫃 | 2×1×2.2 | 可躲一人 | 完壞穿 |
| 24 | `hotel_folding_screen` | 三折屏風 | 2×0.3×2 | 擋視線 | 完壞 |
| 25 | `hotel_clawfoot_tub` | 獅爪浴缸 | 2×1×0.8 | 裝水；有時是杏仁水 | |
| 26 | `hotel_pedestal_sink` | 立柱洗臉盆 | 1×0.5×1 | 水龍頭 | 完壞 |
| 27 | `hotel_steam_radiator` | 鑄鐵暖氣片 | 1×0.3×0.8 | 敲了引遠處回應 | |
| 28 | `hotel_hatbox_stack` | 帽盒堆 | 1×1×1 | 容器 | 完壞 |
| 29 | `hotel_room_safe` | 壁櫃保險箱 | 0.7×0.7×0.7 | 房卡或撬棍開 | |
| 30 | `hotel_breakfast_cart` | 客房服務餐車 | 1.5×1×1 | 銀蓋下是食物或空盤 | 完壞 |

### 圖書館、娛樂室、餐廳（16）
| # | ID | 名稱 | 尺寸 | 互動／掉落 | 變體 |
|---|---|---|---|---|---|
| 31 | `hotel_bookcase` | 頂天書櫃 | 2×0.5×3 | 抽書；一本是暗門把手 | 完壞穿 |
| 32 | `hotel_rolling_ladder` | 滑軌書梯 | 1×1×3 | 爬 | |
| 33 | `hotel_globe` | 落地地球儀 | 1×1×1.3 | 轉開藏物 | 完壞 |
| 34 | `hotel_map_table` | 手繪地圖桌 | 2×1.5×0.8 | 顯示附近興趣點方向 | |
| 35 | `hotel_card_catalog` | 卡片目錄櫃 | 1×0.7×1.2 | 查情報 | 完壞 |
| 36 | `hotel_phonograph` | 喇叭留聲機 | 1×1×1.5 | 停／換唱片；爵士音源 | 完壞穿 |
| 37 | `hotel_record_crate` | 唱片箱 | 小 | 唱片收藏品 | 完壞 |
| 38 | `hotel_wall_horn` | 黃銅壁掛喇叭 | 小 | 爵士與廣播音源 | |
| 39 | `hotel_grand_piano` | 平台鋼琴 | 3×2×1.5 | 自己彈；拆出鋼弦 | 完壞穿 |
| 40 | `hotel_billiard_table` | 撞球桌 | 3×2×1 | 8 號球可拿 | 完壞 |
| 41 | `hotel_bar_counter` | 酒吧吧台（可接長） | N×1×1.2 | 右鍵調一杯 | |
| 42 | `hotel_bottle_shelf` | 酒瓶牆 | 2×0.3×2 | 空瓶、酒精 | 完壞 |
| 43 | `hotel_dining_table` | 白桌巾圓桌 | 2×2×1 | 桌下可躲 | 完壞穿 |
| 44 | `hotel_dining_chair` | 曲木餐椅 | 1×1×1.2 | 可坐 | 完壞穿 |
| 45 | `hotel_silver_cloche` | 銀餐蓋 | 小 | 掀開 | |
| 46 | `hotel_kitchen_range` | 鑄鐵爐灶 | 2×1×1.5 | 烤肉（餵薩曼莎用） | 完壞 |

### 貝弗莉室（10）
| # | ID | 名稱 | 尺寸 | 互動／掉落 | 變體 |
|---|---|---|---|---|---|
| 47 | `beverly_grand_chandelier` | 巨型水晶吊燈 | 5×5×4 | 地標，不可拆 | |
| 48 | `beverly_mahjong_table` | 打到一半的麻將桌 | 1.5×1.5×1 | 推開玩家；拍照目標 | 不可拆 |
| 49 | `beverly_drink_glasses` | 沒喝完的酒杯 | 小 | 喝了回血扣理智 | |
| 50 | `beverly_velvet_chair` | 金漆絨布椅 | 1×1×1.2 | 可坐 | 完壞穿 |
| 51 | `beverly_curtain` | 厚絨垂幔（可拼接） | 1×N | 後面可能藏門 | |
| 52 | `beverly_bandstand` | 樂隊台與譜架 | 4×2×1.5 | 樂器自己響 | |
| 53 | `beverly_double_bass` | 低音提琴 | 1×0.7×2 | 拆出弦與木料 | 完壞 |
| 54 | `beverly_microphone` | 復古立式麥克風 | 小 | 對著講話有回聲 | 完壞 |
| 55 | `beverly_silver_plaque` | 「貝弗莉室」銀牌 | 1×0.5 | 認路 | |
| 56 | `beverly_giant_door` | 巨大木門 | 3×1×4 | 往 84 的出口 | |

### 鍋爐房（16）
| # | ID | 名稱 | 尺寸 | 互動／掉落 | 變體 |
|---|---|---|---|---|---|
| 57 | `boiler_horizontal` | 臥式鍋爐 | 3×5×3 | 發熱；拆出 `thermal_core`（25%） | 完壞 |
| 58 | `boiler_upright` | 立式熱水爐 | 2×2×3 | 發熱 | 完壞 |
| 59 | `boiler_furnace` | 鑄鐵熔爐 | 2×1×2 | 開爐門；低語 | |
| 60 | `boiler_tank_yellow` | 黃色儲槽 | 2×4×2 | 敲聽回音 | |
| 61 | `boiler_handwheel` | 大手輪閥 | 1×1 | 轉：開關某段蒸汽 | |
| 62 | `boiler_relief_valve` | 排氣閥 | 小 | 定時噴汽 | |
| 63 | `boiler_gauge_board` | 壓力表板 | 2×0.3×1.5 | 紅區＝快爆管 | 完壞 |
| 64 | `boiler_control_box` | 灰色控制箱 | 1×0.5×1 | 開關本區燈 | 完壞 |
| 65 | `boiler_pump` | 馬達泵組 | 2×1×1 | 拆出馬達 | 完壞 |
| 66 | `boiler_coal_pile` | 煤堆與鐵鏟 | 2×2×1 | 撿煤；鏟子 | |
| 67 | `boiler_toolbench` | 修理工作台 | 2×1×1 | 零件 | 完壞穿 |
| 68 | `boiler_locker` | 員工鐵櫃 | 1×0.5×2 | 容器、可躲 | 完壞穿 |
| 69 | `boiler_arcade` | 街機台 | 1×1×2 | 往 40 的出口 | 完壞穿 |
| 70 | `boiler_airlock` | 氣閘大門 | 3×1×3 | 往 78 的出口 | |
| 71 | `boiler_moth_nest` | 飛蛾巢（蛹殼與卵） | 1～3 | 打破驚動飛蛾；掉幾丁質 | 大中小 |
| 72 | `boiler_service_lift` | 維修吊籠 | 2×2×3 | 原文不建議用：有機率卡在黑暗中 | |

## 三、模型製作順序

1. **第一批（骨架就要）**：壁燈、兩種吊燈、客房門、黃銅柵門、鐵欄杆、管線組、籠燈。
2. **第二批（大廳與客房）**：#1～30。
3. **第三批（貝弗莉室與鍋爐房）**：#47～72。
4. **第四批（圖書館娛樂餐廳）**：#31～46。

家具歸 Claude 建模、道具與怪物模型歸 Antigravity（`CLAUDE.md` 分工）。物品模型長度上限 3 格；超過的大物件（鍋爐、儲槽、大吊燈）做成多格方塊，像 Level 1 的車。

## 四、真實旅館後場與機能空間擴充（2026-12-01 第一步已做）

為補足「主廳 → 鍋爐房」之間的真實 1920～30 年代大飯店機能空間（員工走廊、房務布草室、公共洗手間、飯店大廚房、大型洗衣房、行李寄放室、失物招領與總機室），已新增 10 種 128px labPBR 建築方塊與 9 款 Blender 3D 多格物件（`tools/make_level5_hotel_spaces.py`、`tools/blender_level5_hotel_props.py`、`Level5BlenderPropBlock`＋`Level5PropRenderer`）：

- **建築與表面方塊（10）**：`hotel_tile_white`（白瓷磚牆）、`hotel_tile_wainscot`（綠邊瓷磚腰牆）、`hotel_kitchen_floor`（廚房紅褐防滑磚）、`hotel_service_wall`（員工走廊雙色油漆牆）、`hotel_terrazzo_floor`（後場磨石子地）、`hotel_freezer_wall`（冷藏庫結霜金屬牆）、`hotel_hanging_sheet`（可穿行垂掛白床單布簾）、`hotel_key_rack`（房門鑰匙牆）、`hotel_staff_sign`（員工專用黃銅門牌）、`hotel_bulkhead_lamp`（後場防潮壁燈）。
- **Blender 3D 多格物件（9）**：`hotel_housekeeping_cart`（1×2×2 房務清潔推車）、`hotel_linen_shelf`（2×1×2 布草層架）、`hotel_kitchen_stove`（2×1×2 鑄鐵大灶台含銅鍋與爐火）、`hotel_prep_island`（2×1×1 備餐中島含砧板與銀盤罩）、`hotel_dumbwaiter`（1×1×2 嵌入式送餐菜梯）、`hotel_vintage_washer`（2×1×2 復古滾筒洗衣機）、`hotel_vanity_sink`（1×1×1 大理石洗手台）、`hotel_vintage_toilet`（1×1×1 復古陶瓷馬桶）、`hotel_switchboard`（2×1×2 1930 年代插線式電話總機台）。
