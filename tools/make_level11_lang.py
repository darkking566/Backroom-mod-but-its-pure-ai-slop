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
    "light_panel": "日光燈盤", "light_panel_glow": "日光燈盤（不照明）", "bed_double": "雙人床", "bed_single": "單人床", "bed_hotel": "飯店客房床", "bed_hospital": "病床", "light_tube_dark": "壞掉的燈盤", "street_lamp_pole": "路燈桿", "street_lamp_head": "路燈",
    "traffic_pole": "號誌桿", "traffic_light": "紅綠燈", "bollard": "車阻", "fence_metal": "鐵絲網", "scaffold": "鷹架", "rail_track": "軌道",
    "roof_gravel": "屋頂碎石", "roof_tar": "屋頂瀝青", "water_tank": "水塔", "ac_unit": "冷氣室外機", "vent": "通風口", "manhole": "人孔蓋",
    "neon": "霓虹燈", "billboard": "廣告看板", "plaster_old": "斑駁灰泥", "cobble": "鵝卵石", "dead_log": "枯樹幹", "unrendered": "未渲染區塊",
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
    "crate": "木箱", "crate_small": "小木箱", "barrel": "鐵桶", "pallet": "棧板", "cable_reel": "電纜捲盤", "paint_buckets": "油漆桶",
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


def en_name(name):
    if name.endswith("_top"):
        name = name[:-4]
    return " ".join(w.capitalize() for w in name.split("_")).replace("Pc", "PC").replace("Tv", "TV").replace("Crt", "CRT").replace("Atm", "ATM")


def main():
    src = JAVA.read_text(encoding="utf-8")
    body = src[src.index("public enum Mat {"):src.index("public final Shape shape;")]
    names = [m.lower() for m, shape in re.findall(r"([A-Z_0-9]+)\(Shape\.([A-Z]+)\)", body) if shape not in ("AIR", "WATER") and m != "BEDROCK"]
    names += [p["name"] for p in json.loads(PROPS.read_text(encoding="utf-8"))]
    for lang, pick in (("en_us", 0), ("zh_tw", 1)):
        path = LANG / f"{lang}.json"
        data = json.loads(path.read_text(encoding="utf-8"))
        for n in names:
            data[f"block.noclip_backrooms.l11_{n}"] = en_name(n) if pick == 0 else zh_name(n)
        for k, v in MESSAGES.items():
            data[k] = v[pick]
        path.write_text(json.dumps(data, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")
    print(f"{len(names)} Level 11 names")


if __name__ == "__main__":
    main()
