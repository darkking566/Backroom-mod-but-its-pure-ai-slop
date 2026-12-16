"""Names of Level 11's blocks and props, written into lang/en_us.json and lang/zh_tw.json (only the l11_ keys and
Level 11's messages; everything else in those files is left as it is).

Run after make_level11_assets.py and make_level11_props.py (rerunnable):  py -I tools/make_level11_lang.py
"""
import json
import re
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
LANG = ROOT / "src/main/resources/assets/noclip_backrooms/lang"
JAVA = ROOT / "src/main/java/dev/noclip/backrooms/level11/L11.java"
PROPS = ROOT / "src/main/resources/data/noclip_backrooms/level11/props.json"

ZH = {
    # materials
    "foundation": "城市地基", "asphalt": "柏油路面", "asphalt_cracked": "龜裂柏油", "lane_white": "白色標線", "lane_yellow": "黃色標線",
    "crosswalk": "斑馬線", "road_mark": "路面箭頭", "sidewalk": "人行道", "curb": "路緣石", "pavers": "廣場地磚", "grass": "草皮",
    "dead_grass": "枯草皮", "soil": "泥土", "gravel": "碎石", "canal_stone": "運河石岸", "tree_log": "行道樹幹", "leaves": "行道樹葉",
    "dead_leaves": "枯葉", "shrub": "灌木", "dry_shrub": "枯灌木", "tall_grass": "雜草", "concrete": "混凝土外牆", "concrete_dark": "深色混凝土",
    "concrete_raw": "清水模", "cliff": "混凝土峭壁", "mirror": "鏡面玻璃", "curtain_blue": "藍色帷幕玻璃", "curtain_green": "綠色帷幕玻璃",
    "curtain_grey": "灰色帷幕玻璃", "window": "窗戶", "window_old": "髒污窗戶", "spandrel": "帷幕牆層間板", "mullion": "帷幕牆豎框",
    "brick_red": "紅磚牆", "brick_brown": "褐磚牆", "brick_raw": "舊磚牆", "stone_beige": "米色石材", "stone_grey": "灰色石材", "stucco": "灰泥牆",
    "panel_grey": "灰色預鑄板", "panel_colour": "彩色預鑄板", "tile_tan": "褐色外牆磁磚", "tile_white": "白色外牆磁磚", "metal_panel": "金屬板",
    "cornice": "簷口", "awning": "遮雨棚", "storefront": "店面櫥窗", "shutter": "鐵捲門", "parapet": "女兒牆", "slab_concrete": "樓板",
    "carpet": "辦公室地毯", "floor_tile": "地磚", "floor_wood": "木地板", "floor_vinyl": "塑膠地板", "floor_dark_wood": "深色木地板",
    "floor_terrazzo": "磨石子地板", "drywall": "石膏板牆", "wall_tile": "浴室磁磚", "wall_wood": "木牆板", "wallpaper": "壁紙",
    "ceiling_tile": "天花板", "ceiling_raw": "裸露天花板", "core_wall": "核心筒牆", "partition_glass": "玻璃隔間", "column": "柱子",
    "stairs_concrete": "混凝土樓梯", "stair_landing": "樓梯平台", "railing": "欄杆", "door_office": "辦公室門", "door_apartment": "公寓門",
    "door_fire": "防火門", "door_glass": "玻璃門", "elevator_door": "電梯門", "elevator_panel": "電梯按鈕", "shaft": "電梯井",
    "light_panel": "日光燈盤", "light_panel_glow": "日光燈盤（不照明）", "exit_button": "電梯按鈕", "exit_arcade": "街機", "exit_poster": "徵兵海報", "exit_sign": "Level 115 路標", "exit_timetable": "時刻表", "exit_valve": "供水閥", "exit_bus": "147 路站牌", "bed_double": "雙人床", "bed_single": "單人床", "bed_hotel": "飯店客房床", "bed_hospital": "病床", "light_tube_dark": "壞掉的燈盤", "street_lamp_pole": "路燈桿", "street_lamp_head": "路燈",
    "traffic_pole": "號誌桿", "traffic_light": "紅綠燈", "bollard": "車阻", "fence_metal": "鐵絲網", "scaffold": "鷹架", "rail_track": "軌道",
    "roof_gravel": "屋頂碎石", "roof_tar": "屋頂瀝青", "water_tank": "水塔", "ac_unit": "冷氣室外機", "vent": "通風口", "manhole": "人孔蓋",
    "neon": "霓虹燈", "billboard": "廣告看板", "billboard_alt": "褪色廣告看板", "billboard_glitch": "亂碼看板",
    "car_sedan": "廢棄轎車", "car_taxi": "廢棄計程車", "car_van": "廢棄廂型車", "painting_1790": "古沙漠畫作", "facade_tile": "外牆小磁磚",
    "plaster_old": "斑駁灰泥", "cobble": "鵝卵石", "dead_log": "枯樹幹", "unrendered": "未渲染區塊",
    "ladder": "梯子", "sand": "沙",
    # props
    "desk_wood": "木書桌", "desk_white": "白色辦公桌", "desk_grey": "灰色辦公桌", "desk_dark": "深色書桌", "desk_corner": "L 型辦公桌",
    "bench_desk": "長條辦公桌", "office_chair": "辦公椅", "office_chair_black": "黑色辦公椅", "executive_chair": "主管椅", "visitor_chair": "訪客椅",
    "meeting_table": "會議桌", "meeting_table_white": "白色會議桌", "meeting_chair": "會議椅", "cubicle_panel": "隔板", "cubicle_panel_glass": "玻璃隔板",
    "filing_cabinet": "鐵製檔案櫃", "filing_cabinet_beige": "米色檔案櫃", "bookshelf_office": "辦公書櫃", "binder_shelf": "文件架", "monitor": "螢幕",
    "monitor_crt": "映像管螢幕", "laptop": "筆電", "computer_tower": "電腦主機", "desk_lamp": "檯燈", "keyboard_mouse": "鍵盤滑鼠", "phone_desk": "桌上電話",
    "paper_stack": "一疊文件", "binders": "資料夾", "printer": "印表機", "photocopier": "影印機", "water_cooler": "飲水機", "whiteboard": "白板",
    "notice_board": "布告欄", "wall_clock": "掛鐘", "plant_tall": "高盆栽", "plant_small": "小盆栽", "plant_ficus": "榕樹盆栽", "trash_bin": "垃圾桶",
    "coffee_machine": "咖啡機", "vending_machine": "販賣機", "reception_desk": "接待櫃檯", "lobby_sofa_l": "大廳沙發（左）", "lobby_sofa_m": "大廳沙發（中）",
    "lobby_sofa_r": "大廳沙發（右）", "lobby_armchair": "大廳單人椅", "coffee_table_glass": "玻璃茶几", "server_rack": "伺服器機櫃",
    "fire_extinguisher": "滅火器", "coat_rack": "衣帽架", "projector_screen": "投影幕", "mail_cart": "郵件推車", "office_safe": "保險箱",
    "ceiling_projector": "投影機", "partition_screen": "屏風", "sofa_l": "沙發（左）", "sofa_m": "沙發（中）", "sofa_r": "沙發（右）", "armchair": "單人沙發",
    "armchair_leather": "皮製單人沙發", "coffee_table": "茶几", "dining_table": "餐桌", "dining_table_dark": "深色餐桌", "side_table": "邊桌",
    "dining_chair": "餐椅", "dining_chair_dark": "深色餐椅", "kitchen_stool": "吧台椅", "tv_stand": "電視櫃", "tv_flat": "液晶電視", "tv_crt": "老電視",
    "kitchen_counter": "流理台", "kitchen_counter_top": "流理台面", "kitchen_sink": "水槽", "stove": "爐台", "fridge": "冰箱", "microwave": "微波爐",
    "toaster_kettle": "烤麵包機與熱水壺", "wardrobe": "衣櫃", "dresser": "五斗櫃", "nightstand": "床頭櫃", "bedside_lamp": "床頭燈", "floor_lamp": "立燈",
    "bookshelf_home": "家用書櫃", "rug": "地毯", "washing_machine": "洗衣機", "toilet": "馬桶", "bathroom_sink": "洗手台", "bathtub": "浴缸",
    "shower": "淋浴間", "mirror_cabinet": "鏡櫃", "moving_boxes": "搬家紙箱", "laundry_basket": "洗衣籃", "kids_desk": "兒童書桌", "toy_box": "玩具箱",
    "upright_piano": "直立式鋼琴", "shoe_rack": "鞋櫃", "fan_standing": "電風扇", "radiator": "暖氣片", "wall_shelf": "壁架", "picture_frame": "相框",
    "ironing_board": "燙衣板", "hotel_desk": "飯店書桌", "luggage_rack": "行李架", "suitcase": "行李箱", "minibar": "迷你吧", "room_service_cart": "客房餐車",
    "lounge_chair": "休閒椅", "bellhop_cart": "行李推車", "hotel_counter": "飯店櫃檯", "bell_desk": "服務鈴", "housekeeping_cart": "房務推車",
    "store_shelf": "空貨架", "store_shelf_stocked": "貨架", "store_shelf_cans": "罐頭貨架", "checkout_counter": "結帳櫃檯", "cash_register": "收銀機",
    "fridge_display": "冷藏櫃", "clothes_rack": "衣架", "mannequin": "假人模特兒", "magazine_rack": "雜誌架", "shopping_cart": "購物車",
    "basket_stack": "購物籃", "bakery_case": "麵包櫃", "cafe_table": "咖啡桌", "cafe_chair": "咖啡椅", "bar_stool": "高腳椅", "booth_seat": "卡座",
    "menu_board": "菜單板", "bar_counter": "吧檯", "drink_fridge": "飲料冰箱", "pharmacy_counter": "藥局櫃檯", "atm": "提款機",
    "hospital_curtain": "病床隔簾", "iv_stand": "點滴架", "medical_cart": "醫療推車", "wheelchair": "輪椅", "exam_table": "診療床",
    "medicine_cabinet": "藥品櫃", "patient_monitor": "生理監視器", "waiting_chairs": "候診椅", "school_desk": "課桌", "school_chair": "學生椅",
    "teacher_desk": "講桌", "blackboard": "黑板", "locker": "置物櫃", "globe": "地球儀", "lab_bench": "實驗桌", "boiler": "鍋爐", "pipe_bundle": "管線",
    "electrical_panel": "配電箱", "generator_mech": "發電機", "pump": "幫浦", "duct": "風管", "tool_cabinet": "工具櫃", "workbench": "工作台",
    "crate": "木箱", "crate_small": "小木箱", "barrel": "鐵桶", "pallet": "棧板", "pallet_leaning": "斜靠棧板", "cable_reel": "電纜捲盤", "paint_buckets": "油漆桶",
    "construction_barrier": "施工圍欄", "cement_bags": "水泥袋", "rubble_pile": "瓦礫堆", "plank_stack": "木板堆", "rebar_bundle": "鋼筋",
    "wheelbarrow": "手推車", "traffic_cone": "三角錐", "ladder_step": "A 字梯", "park_bench": "公園長椅", "street_bin": "街頭垃圾桶",
    "newspaper_box": "報紙販賣箱", "fire_hydrant": "消防栓", "bus_stop_sign": "公車站牌", "mailbox": "郵筒", "phone_booth": "電話亭", "planter": "花台",
    "bike_rack": "腳踏車架", "parking_meter": "停車收費表", "utility_box": "電箱", "street_sign": "路牌", "bus_shelter_bench": "候車亭",
    "debris_paper": "散落的紙", "debris_glass": "碎玻璃", "broken_chair": "壞掉的椅子", "fallen_ceiling_tile": "掉落的天花板", "dust_pile": "灰塵堆",
    "withered_plant": "枯死的盆栽", "checkout_register": "結帳櫃檯（收銀機）",
}
# what is on a composite, after its base's name
ON = {"pc": "電腦", "crt": "老電腦", "laptop": "筆電", "papers": "文件", "lamp": "檯燈", "binders": "資料夾", "register": "收銀機", "full": "",
      "microwave": "微波爐", "kettle": "熱水壺", "coffee": "咖啡機", "flat": "液晶電視", "bell": "服務鈴", "paper": "文件", "frame": "相框",
      "paint": "油漆桶"}

MESSAGES = {
    "message.noclip_backrooms.level11.lift_top": ("The lift goes no higher.", "電梯到頂了。"),
    "message.noclip_backrooms.level11.lift_bottom": ("The lift goes no lower.", "電梯到底了。"),
    # the bases (B14–B17): who works there, their stalls, the rations and U.E.C.'s gate
    "resident.noclip_backrooms.l11_food": ("Food Stall Keeper", "熟食攤老闆"),
    "resident.noclip_backrooms.l11_goods": ("Sundries Seller", "雜貨攤販"),
    "resident.noclip_backrooms.l11_ration": ("Ration Clerk", "免費物資登記員"),
    "resident.noclip_backrooms.l11_foreman": ("Remodeling Co. Foreman", "裝修公司工頭"),
    "resident.noclip_backrooms.l11_resident": ("Capital Resident", "首都居民"),
    "resident.noclip_backrooms.l11_meg_quartermaster": ("Beta Base Quartermaster", "Beta 基地軍需官"),
    "resident.noclip_backrooms.l11_meg_guard": ("Beta Base Guard", "Beta 基地守衛"),
    "resident.noclip_backrooms.l11_meg_sorter": ("Salvage Sorter", "物資分揀員"),
    "resident.noclip_backrooms.l11_meg_medic": ("Beta Base Medic", "Beta 基地醫護"),
    "resident.noclip_backrooms.l11_amber_teacher": ("Amber Camp Teacher", "琥珀營老師"),
    "resident.noclip_backrooms.l11_amber_newcomer": ("New Arrival", "新來的人"),
    "resident.noclip_backrooms.l11_amber_cook": ("Amber Camp Cook", "琥珀營廚工"),
    "resident.noclip_backrooms.l11_bntg_guard": ("Square Gate Guard", "廣場入口守衛"),
    "resident.noclip_backrooms.l11_bntg_stall": ("Square Stall Keeper", "廣場攤販"),
    "resident.noclip_backrooms.l11_uec_guard": ("Thebes Gate Guard", "底比斯守衛"),
    "resident.noclip_backrooms.l11_uec_farmer": ("Thebes Farmer", "底比斯農人"),
    "resident.noclip_backrooms.l11_uec_smith": ("Thebes Smith", "底比斯工匠"),
    "guild.noclip_backrooms.role.l11_food": ("Food Stall", "熟食攤"),
    "guild.noclip_backrooms.role.l11_goods": ("Sundries Stall", "雜貨攤"),
    "guild.noclip_backrooms.role.l11_ration": ("Free Rations", "免費物資點"),
    "message.noclip_backrooms.npc_life.role.l11_food": ("[Food] Bread, potatoes, something hot. The city never runs out, nobody knows why. Right-click me.",
                                                        "［熟食］麵包、馬鈴薯、熱的東西。這城市的吃的從來不會斷，沒人知道為什麼。右鍵找我。"),
    "message.noclip_backrooms.npc_life.role.l11_goods": ("[Sundries] Torches, paper, string, batteries. Right-click me.",
                                                         "［雜貨］火把、紙、繩子、電池。右鍵找我。"),
    "message.noclip_backrooms.npc_life.role.l11_ration": ("[Free rations] Once a day, food for everyone, a shirt if you have none. Right-click me.",
                                                          "［免費物資］每人每天一份吃的，沒衣服的給件衣服。右鍵找我。"),
    "message.noclip_backrooms.l11.ration.given": ("The clerk writes your name down and hands over today's share. \"Same time tomorrow.\"",
                                                  "登記員寫下你的名字，遞給你今天那份。「明天同一時間再來。」"),
    "message.noclip_backrooms.l11.ration.again": ("\"You've had today's. Everyone gets one.\"", "「你今天領過了。每個人一份。」"),
    "book.noclip_backrooms.l11_handbook.title": ("Living in the Capital", "首都生活須知"),
    "book.noclip_backrooms.l11_handbook.page1": ("Welcome to the capital. The lights here stay on and the food never runs out. Come to the clerk at the market gate once a day for your free share.",
                                                 "歡迎來到首都。這裡的燈不會熄，吃的不會斷。每天到市場入口找登記員，領一份免費的。"),
    "book.noclip_backrooms.l11_handbook.page2": ("Work gets you a bed. The boards have jobs. Don't walk alone into blocks the lights don't reach after dark.",
                                                 "有工作就有床睡。公告欄上有委託。天黑以後，不要一個人走進燈照不到的街區。"),
    "book.noclip_backrooms.l11_handbook.page3": ("Footsteps behind you: don't turn round, walk to where the people are. The streets change when nobody looks. Learn your way back.",
                                                 "聽到身後有腳步聲，別回頭，往人多的地方走。沒人看的時候，街會變。記住回來的路。"),
    "message.noclip_backrooms.l11.uec.turned_away": ("The guards walk you back out of the gate. \"Not M.E.G. Not here.\"",
                                                     "守衛把你架出大門。「M.E.G. 的人，這裡不收。」"),
    # B21: cars
    "message.noclip_backrooms.l11.car.empty_tank": ("The tank is dry. No fuel from anywhere works here. (Sneak and right-click to push.)",
                                                    "油箱是空的。加哪一層的油都發不動。（蹲下右鍵可推車。）"),
    "message.noclip_backrooms.l11.car.pushed": ("You take off the handbrake and shove the car a block forward.", "鬆開手剎，把車往前推了一格。"),
    "message.noclip_backrooms.l11.car.blocked": ("Something is in the way; the car won't budge.", "前面被擋住了，推不動。"),
    # B22: dead city
    "message.noclip_backrooms.l11.dead.lost_bearing": ("The needle spins in circles. There is no sense of direction left out here.",
                                                       "指針一直在亂轉，這裡已經沒有方向感了。"),
    "message.noclip_backrooms.l11.dead.pollution": ("The air tastes of exhaust and old ash. Your chest feels tight.",
                                                  "空氣裡滿是廢氣和灰燼味，胸口有點悶。"),
    "message.noclip_backrooms.field.beacon_jammed": ("The beacon sputters out—this deep in the dead city, nothing maps.",
                                                     "信標閃了兩下就熄了——死城深處沒辦法測繪。"),
    # B26: whispers, capital, micro-events
    "whisper.noclip_backrooms.level11.0": ("Keep to the lit blocks after sunset.", "天黑以後待在有燈的街區。"),
    "whisper.noclip_backrooms.level11.1": ("Don't touch doors with handwritten notes over them.", "上面有手寫字條的門別亂碰。"),
    "whisper.noclip_backrooms.level11.2": ("Wasn't that blue car parked across the street a minute ago?", "那台藍色的車剛才是不是停在對面？"),
    "whisper.noclip_backrooms.level11.3": ("Nobody lives on the fourth floor. Nobody answers there.", "四樓沒人住，敲門也不會有人應。"),
    "whisper.noclip_backrooms.level11.4": ("Follow the chalk arrows—until they stop making sense.", "照著地上的白線走——直到它們開始亂指。"),
    "whisper.noclip_backrooms.level11.5": ("The rumble under your boots isn't always a train.", "腳底的震動不一定都是地鐵。"),
    "whisper.noclip_backrooms.level11.6": ("Work keeps the bed warm in the capital.", "有工作，首都的床就永遠為你留著。"),
    "whisper.noclip_backrooms.level11.7": ("Don't stare back at the ones in suits.", "別盯著穿西裝的傢伙看太久。"),
    "scene.noclip_backrooms.l11_exit": ("Level 11 Exit Marker", "Level 11 出口線索"),
    "item.noclip_backrooms.l11_outpost_receipt": ("Outpost Delivery Receipt", "前哨站簽收單"),
    "item.noclip_backrooms.l11_stamped_coin": ("B.N.T.G. Stamped Coin", "B.N.T.G. 壓印幣"),
    "org.noclip_backrooms.l11_capital": ("Capital Notice Board", "首都公告欄"),
    "org.noclip_backrooms.l11_capital.about": ("A corkboard near the capital market pinned with delivery slips and camera bounties.",
                                               "掛在首都市場旁的布告欄，貼滿跑腿簽收與拍照懸賞的字條。"),
    "org.noclip_backrooms.l11_capital.specialty": ("Odd jobs only—no membership, no favor, paid straight in common currency.",
                                                   "只發跑腿與拍照散工——不屬任何派系、不算好感度，直接付通用貨幣。"),
    "org.noclip_backrooms.l11_capital.desc": ("Odd jobs in the capital—no faction ties, paid in common currency.",
                                              "首都的散工委託——不屬任何組織，只發通用貨幣。"),
    "org.noclip_backrooms.l11_capital.job.deliver_outpost": ("Outpost Dispatch", "前哨站送信件"),
    "org.noclip_backrooms.l11_capital.job.photo_exit": ("Photograph an Exit", "拍攝出口線索"),
    "message.noclip_backrooms.l11.capital.rested": ("You catch your breath in the capital's room. Your head clears a little.",
                                                    "在首都的房間裡歇了一會兒，腦袋清醒了些。"),
    "message.noclip_backrooms.l11.capital.rest_cd": ("You only just rested; walk around a bit first.", "剛休息過沒多久，先出去走走吧。"),
    "message.noclip_backrooms.l11.capital.receipt_got": ("The outpost clerk stamps your delivery receipt.", "前哨站人員幫你在簽收單上蓋了章。"),
    "message.noclip_backrooms.l11.capital.missing_header": ("[Capital Missing Persons Board]", "【首都失蹤者名單】"),
    "message.noclip_backrooms.l11.bntg.stamped_coin": ("The stall keeper tosses you a plastic B.N.T.G. stamped coin as a discount keepsake.",
                                                       "攤販順手塞給你一枚塑膠「壓印幣」當折扣紀念。"),
    "message.noclip_backrooms.l11.amber.tip.0": ("Amber Camp: \"Watch the windows at night. If an entire block goes dark at once, cross the street.\"",
                                                 "琥珀營：「注意看晚上的窗戶。如果整條街同時熄燈，換到對面走。」"),
    "message.noclip_backrooms.l11.amber.tip.1": ("Amber Camp: \"Cars here have no gas, but you can still push them out of a doorway.\"",
                                                 "琥珀營：「這裡的車沒油，不過蹲下來還是推得動，別被擋住路。」"),
    "message.noclip_backrooms.l11.amber.tip.2": ("Amber Camp: \"Hounds and Facelings leave you alone unless you swing first—or stare too close.\"",
                                                 "琥珀營：「獵犬跟無面靈通常不主動咬人，除非你先動手——或靠太近一直盯著看。」"),
    "message.noclip_backrooms.l11.amber.tip.3": ("Amber Camp: \"Keep walking away from the lights and the streets will turn grey and quiet. Don't lose your bearings there.\"",
                                                 "琥珀營：「一直往燈火照不到的方向走，城市會變灰變安靜。別在那裡迷路。」"),
    "book.noclip_backrooms.l11_maltose_note.title": ("Crumpled Note", "揉皺的紙條"),
    "book.noclip_backrooms.l11_maltose_note.page1": ("For whoever needs it more. Share what you can spare, and watch the exits.\n— M.M.",
                                                     "給更不幸的人。有多餘的就分出去，小心那些出口。\n——麥芽糖市場"),
    "message.noclip_backrooms.l11.micro.subway": ("The pavement hums under your soles, like a train passing far below.",
                                                "腳下的柏油微微震動，像是地底深處有列車經過。"),
    "message.noclip_backrooms.l11.micro.disappear": ("Someone down the street stepped into a doorway—and never came back out.",
                                                   "街那頭有個人走進一扇門裡，再也沒有出來。"),
    "message.noclip_backrooms.l11.micro.airdrop": ("A crate sits neatly on the sidewalk with a note taped to the lid.",
                                                 "人行道上不知何時多了一箱物資，蓋子上貼著字條。"),
}


def zh_name(name):
    if name in ZH:
        return ZH[name]
    if name.endswith("_top") and name[:-4] in ZH:
        return ZH[name[:-4]]
    for suffix, label in ON.items():
        for top in ("", "_top"):
            end = "_" + suffix + top
            if name.endswith(end) and name[:-len(end)] in ZH:
                base = ZH[name[:-len(end)]]
                return base if not label else f"{base}（{label}）"
    raise KeyError(f"no Chinese name for l11_{name}")


EN = {"exit_button": "Lift Button", "exit_arcade": "Arcade Machine", "exit_poster": "Recruitment Poster", "exit_sign": "Level 115 Sign",
      "exit_timetable": "Timetable", "exit_valve": "Water Valve", "exit_bus": "Bus Stop 147"}

# The words by Level 11's ways out (core.ExitSigns; 主檔第五節 2, rewritten): key -> (en, zh)
HINTS = {
    "10": ("The asphalt ends here.\nDirt road from here on.", "柏油到這裡就沒了。\n再往前是土路。"),
    "690": ("(the road sign is painted over)\n— km", "（路牌被塗掉了）\n——公里"),
    "2": ("It's pipes down there.", "下面是管子。"),
    "34": ("WORKS IN PROGRESS\nKEEP AWAY", "施工中\n請勿靠近"),
    "218": ("Don't look down.", "不要往下看。"),
    "75": ("This bit isn't drawn yet.", "這裡還沒畫好。"),
    "63": ("Don't get too close to the bushes.", "不要靠灌木太近。"),
    "12": ("That window is watching you.", "那扇窗在看你。"),
    "33": ("SHOPPING CENTRE\nexit inside", "購物中心\n出口在裡面"),
    "122": ("MALL — OPEN\n(always)", "商場 營業中\n（一直都是）"),
    "159": ("DEPARTMENT STORE\nentrance this way", "百貨公司\n請由此進入"),
    "808": ("ARCADE\ntokens inside", "遊樂場\n代幣兌換處"),
    "126": ("MR. HOLLOWAY'S GRAND EXHIBITION\nopen today", "Holloway 先生的盛大展覽\n今日開放"),
    "20": ("ENTERTAINMENT ZONE", "娛樂區"),
    "232": ("CASSIPIAN ANTIQUES", "卡西皮安古董行"),
    "458": ("PEDRO PAPA'S PIZZERIA", "佩德羅帕帕披薩舖"),
    "213": ("Today's special", "今日特餐"),
    "214": ("Fresh flowers", "鮮花"),
    "304": ("Baked this morning", "今天早上現烤"),
    "370": ("BAR — open", "酒吧 營業中"),
    "900": ("MATTRESS SALE", "床墊大特價"),
    "55": ("FRIVOLOUS FRANK'S FABULOUS FROZEN FOODS", "Frivolous Frank 的絕佳冷凍食品"),
    "179": ("Leave donations at the door", "捐贈物品請放門口"),
    "603": ("Work stopped. Waiting on parts.", "停工待料"),
    "713": ("UNSAFE BUILDING\nKEEP OUT", "危險建築\n禁止進入"),
    "990": ("(ivy over the doorway)", "（門口長滿了藤蔓）"),
    "901": ("MACHINERY RUNNING\nKEEP CLEAR", "機械運轉中\n請勿靠近"),
    "740": ("DANGER: HIGH VOLTAGE", "高壓危險"),
    "109": ("Something's wrong with this hospital.", "這間醫院不對勁。"),
    "247": ("Automatic doors →", "自動門 →"),
    "325": ("BUILDING SITE\nauthorised personnel only", "工地危險\n非工作人員勿入"),
    "998": ("DON'T PRESS.", "不要按。"),
    "25": ("Insert coin: just one", "投幣口：一枚就好"),
    "49": ("YOUR CITY NEEDS YOU", "你的城市需要你"),
    "115": ("Level 115 →\nM.E.G.", "Level 115 →\nM.E.G."),
    "158": ("Next train: ??:??", "下一班：？？：？？"),
    "119": ("Water valve\nstaff only", "供水閥\n非專業人員勿動"),
    "147": ("Route 147", "147 路"),
    "exit_street": ("EXIT ZONE\nDO NOT ENTER", "出口區\n勿入"),
    "memorial": ("We remember.\n(a long list of names, some washed off by the rain)", "我們記得。\n（一長串名字，有些已經被雨水洗掉）"),
}
OMENS = {
    "164": ("That building seems a little nearer than it was.", "那棟樓好像比剛才近了一點。"),
    "178": ("The floor gives under you, just slightly.", "腳下的地板軟了一下。"),
    "470": ("You've been in here too long. The walls aren't quite the colour they were.", "你在這裡待太久了。牆的顏色好像不太一樣了。"),
    "402": ("The door handle is warm in your hand.", "門把手在你手裡是溫的。"),
}


def en_name(name):
    if name in EN:
        return EN[name]
    if name.endswith("_top"):
        name = name[:-4]
    return " ".join(w.capitalize() for w in name.split("_")).replace("Pc", "PC").replace("Tv", "TV").replace("Crt", "CRT").replace("Atm", "ATM")


def main():
    src = JAVA.read_text(encoding="utf-8")
    body = src[src.index("public enum Mat {"):src.index("public final Shape shape;")]
    names = [m.lower() for m, shape in re.findall(r"([A-Z_0-9]+)\(Shape\.([A-Z]+)\)", body) if shape not in ("AIR", "WATER", "OUTPOST") and m != "BEDROCK"]
    names += [p["name"] for p in json.loads(PROPS.read_text(encoding="utf-8"))]
    for lang, pick in (("en_us", 0), ("zh_tw", 1)):
        path = LANG / f"{lang}.json"
        data = json.loads(path.read_text(encoding="utf-8"))
        for n in names:
            data[f"block.noclip_backrooms.l11_{n}"] = en_name(n) if pick == 0 else zh_name(n)
        for k, v in MESSAGES.items():
            data[k] = v[pick]
        for k, v in HINTS.items():
            data[f"graffiti.noclip_backrooms.exit.l11.{k}"] = v[pick]
        for k, v in OMENS.items():
            data[f"message.noclip_backrooms.l11.omen.{k}"] = v[pick]
        path.write_text(json.dumps(data, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")
    print(f"{len(names)} Level 11 names")


if __name__ == "__main__":
    main()
