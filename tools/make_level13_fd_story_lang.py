#!/usr/bin/env python3
"""Adds full rewritten bilingual story books, environmental inscriptions, poem fragments,
and story-echo messages for Level 13_fd ("The Illusion Greenhouse").

All prose is 100% original literary rewrite inspired by the structure and motifs of:
- Dr. Ingram's toxin & Phyllodoce field notes (3 pages)
- Prof. S. D. Holmes's 1997-05-31 "Personal Perspective" (5 pages)
- James-H.'s 1981-09-17 "After Day Zero" (5 pages)
- 10-line greenhouse poem split across 5 two-line environmental inscriptions

Safely re-runnable; merges keys into assets/noclip_backrooms/lang/en_us.json and zh_tw.json.

Usage:
    py -I tools/make_level13_fd_story_lang.py
"""
from __future__ import annotations

import json
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
LANG_EN = ROOT / "src/main/resources/assets/noclip_backrooms/lang/en_us.json"
LANG_ZH = ROOT / "src/main/resources/assets/noclip_backrooms/lang/zh_tw.json"

EN_KEYS = {
    # Book item names
    "item.noclip_backrooms.l13f_book.0": "Ingram's Field Notes: Greenhouse Toxin",
    "item.noclip_backrooms.l13f_book.1": "Personal Perspective (S. D. Holmes, 1997)",
    "item.noclip_backrooms.l13f_book.2": "After Day Zero (James-H., 1981)",
    "message.noclip_backrooms.l13f.book_kept": "You fold the damp pages carefully and tuck a copy into your pocket.",

    # One-time Show-Don't-Tell echoes
    "message.noclip_backrooms.l13f.story.day_zero_echo": "A chair lies knocked back beside a half-eaten plate still exhaling faint warmth.",
    "message.noclip_backrooms.l13f.story.holmes_echo": "The unplugged radio coughs static once beside a stack of blank survey sheets.",

    # Dr. Ingram's Field Notes (3 pages)
    "book.noclip_backrooms.l13f.0.p1": (
        "INGRAM — TOXICOLOGY LOG\n"
        "Specimen: Greenhouse flora & banquet leftovers.\n\n"
        "Every petal, berry, and half-empty plate here holds a delayed compound "
        "I am provisionally calling omega-amygdalin. It carries no bitterness at all."
    ),
    "book.noclip_backrooms.l13f.0.p2": (
        "For roughly ninety minutes after swallowing, volunteers reported feeling "
        "mildly fed and calm. Then nausea hits without warning, vision flickers, "
        "limbs turn leaden, and the heart begins to misfire.\n\n"
        "Almond water barely slows it. Milk clears it."
    ),
    "book.noclip_backrooms.l13f.0.p3": (
        "ADDENDUM — PHYLLODOCE\n"
        "The green worms tucked inside deep soil beds eat these blooms unharmed.\n\n"
        "An accidental step only makes them shrink back. Hurt one badly, and it "
        "goes dead still for three seconds. That silence is your only warning to run."
    ),

    # Prof. S. D. Holmes — Personal Perspective (5 pages, 1997-05-31)
    "book.noclip_backrooms.l13f.1.p1": (
        "PERSONAL PERSPECTIVE\n"
        "Prof. Sherwood D. Holmes\n"
        "May 31, 1997\n\n"
        "People ask why a room full of flowers, soft rain, and party lights "
        "unsettles veterans worse than a dark hall. You only understand once "
        "the door shuts behind you alone."
    ),
    "book.noclip_backrooms.l13f.1.p2": (
        "I think of this greenhouse as a floating island wrapped in clear glass. "
        "Every corridor is dressed for a wedding nobody ever reached. "
        "The chairs face inward as if waiting for guests whose names "
        "the air politely erased."
    ),
    "book.noclip_backrooms.l13f.1.p3": (
        "If Level 0 strips you bare and Level 6 blinds you, this place works "
        "with gentler hands. It builds a quiet graveyard out of bright memories "
        "and asks you to stare through the pane until you remember how small "
        "a single person really is."
    ),
    "book.noclip_backrooms.l13f.1.p4": (
        "We are fishermen stranded on a rock above an ocean of fog. "
        "We cast lines into the white below, tell ourselves the orange dusk "
        "means morning is coming soon, and pretend the humming behind the boards "
        "is a harbor boat turning back."
    ),
    "book.noclip_backrooms.l13f.1.p5": (
        "If you find this outpost, do not look for footprints. Nobody lived here. "
        "The room only copied the shape of hope.\n\n"
        "Step into the windowless wood rooms when the glass grows too large. "
        "Keep your eyes off the fog."
    ),

    # James-H. — After Day Zero (5 pages, 1981-09-17)
    "book.noclip_backrooms.l13f.2.p1": (
        "AFTER DAY ZERO\n"
        "James-H.\n"
        "September 17, 1981\n\n"
        "I stopped counting corridors after the third banquet hall. "
        "My pack is heavy with tools that cannot scratch a single pane of glass, "
        "and my boots still slip on these crooked gray stones."
    ),
    "book.noclip_backrooms.l13f.2.p2": (
        "Every hour the rain drums softly overhead, carrying that sweet almond "
        "smell you never quite trust. I pressed my palm to the roof seam once. "
        "Not a crack. Not a drop. Just a cold vibration humming through the frame."
    ),
    "book.noclip_backrooms.l13f.2.p3": (
        "When the white haze abruptly burned deep orange, distant music drifted "
        "down the hallway — slow, brassy, almost familiar. "
        "My tape recorder caught every note, though the dial on my radio "
        "refused to stop screaming static."
    ),
    "book.noclip_backrooms.l13f.2.p4": (
        "In the third hall a half-eaten plate still steamed on the white cloth. "
        "I sat across from it, listening to the storm, wondering who rose "
        "mid-bite and left their chair tilted back. My mouth watered "
        "more than I care to admit."
    ),
    "book.noclip_backrooms.l13f.2.p5": (
        "Then I caught myself staring past the glass. The fog peeled open "
        "for a breath, and something vast waited outside.\n\n"
        "I knocked the chair back, left the plate untouched, and walked. "
        "Whatever you do, keep moving past the table."
    ),

    # Environmental wall/floor inscriptions
    "graffiti.noclip_backrooms.exit.l13f.story_day_zero": "Still warm.\nDon't sit back down.\n— J.H., 1981",
    "graffiti.noclip_backrooms.exit.l13f.story_holmes_1": "No one lived here.\nOnly a copy of waiting.",
    "graffiti.noclip_backrooms.exit.l13f.story_holmes_2": "A castaway staring out\nat a sea of glass.",
    "graffiti.noclip_backrooms.exit.l13f.story_ingram": "No bitterness.\n90 min delay.",

    # 10-line greenhouse poem split across 5 two-line inscriptions
    "graffiti.noclip_backrooms.exit.l13f.poem_0": "Soft breeze down an endless aisle,\nClear walls that never crack.",
    "graffiti.noclip_backrooms.exit.l13f.poem_1": "White fog swallows floor and pillar,\nNo stone holds up the glass.",
    "graffiti.noclip_backrooms.exit.l13f.poem_2": "Every sign forgets its letters,\nEvery bloom recalls a face.",
    "graffiti.noclip_backrooms.exit.l13f.poem_3": "An orange sky forgets the hour,\nSweet rain falls out of reach.",
    "graffiti.noclip_backrooms.exit.l13f.poem_4": "Close the eyes before it wakes,\nWalk the stone until it fades.",
}

ZH_KEYS = {
    # Book item names
    "item.noclip_backrooms.l13f_book.0": "《植物毒理觀察手記》（Ingram）",
    "item.noclip_backrooms.l13f_book.1": "《個人看法》（Holmes 教授，1997）",
    "item.noclip_backrooms.l13f_book.2": "《零日後》（詹姆斯-H.，1981）",
    "message.noclip_backrooms.l13f.book_kept": "你把受潮的紙頁小心折好，收了一份進口袋。",

    # One-time Show-Don't-Tell echoes
    "message.noclip_backrooms.l13f.story.day_zero_echo": "一張折疊椅被猛地推倒在長桌旁，桌上半盤殘羹還散著微弱的熱氣。",
    "message.noclip_backrooms.l13f.story.holmes_echo": "沒接電的無線電忽然沙響了一聲，旁邊整齊疊著一疊空白的測繪紙。",

    # Dr. Ingram's Field Notes (3 pages)
    "book.noclip_backrooms.l13f.0.p1": (
        "【植物毒理觀察手記】\n"
        "記錄者：Dr. Ingram\n\n"
        "此層鮮豔花瓣與宴會餐盤裡的剩菜，皆驗出一種延遲性毒素，暫稱 ω-苦杏仁苷。"
        "入口時完全沒有苦味，甚至讓人覺得溫和甘甜。"
    ),
    "book.noclip_backrooms.l13f.0.p2": (
        "吞下後的前九十分鐘，身體幾乎不會有任何異狀，甚至能暫時止飢。"
        "但時間一到，噁心與眩暈會突然襲來，四肢發沉，最後拖垮心律。\n\n"
        "杏仁水幾乎無效，只有牛奶能洗去餘毒。"
    ),
    "book.noclip_backrooms.l13f.0.p3": (
        "【附記：溫室葉須蟲】\n"
        "深花槽土裡的綠色長蟲對這種毒素免疫。\n\n"
        "不小心踩到牠只會退縮；但若故意重傷牠，牠會當場像死掉一樣靜止三秒——"
        "那段死寂是你唯一能轉身逃命的訊號。"
    ),

    # Prof. S. D. Holmes — Personal Perspective (5 pages, 1997-05-31)
    "book.noclip_backrooms.l13f.1.p1": (
        "【個人看法】\n"
        "Prof. Sherwood D. Holmes\n"
        "1997 年 5 月 31 日\n\n"
        "常有人問我，為什麼一片開滿花、下著柔和細雨、還掛著彩燈的溫室，"
        "會比漆黑長廊更讓老探險者發冷。唯有獨自被關進來一次，你才會明白。"
    ),
    "book.noclip_backrooms.l13f.1.p2": (
        "我把這座建築當成一座浮在高空中的玻璃孤島。"
        "每條走廊都像剛佈置好卻沒人到場的婚禮現場，白色摺疊椅全朝內擺著，"
        "彷彿還在等一群早就被大霧抹去名字的賓客。"
    ),
    "book.noclip_backrooms.l13f.1.p3": (
        "如果說最初的黃色長廊剝光了方向、黑暗層奪走了視覺，"
        "那麼這裡的手段要溫柔得多——它用你捨不得忘的繁華記憶堆成一座墓園，"
        "再誘導你盯著窗外，提醒你一個人是何等渺小。"
    ),
    "book.noclip_backrooms.l13f.1.p4": (
        "我們就像受困在荒島礁石上的漁夫，對著無邊白霧拋下沒有餌的釣線。"
        "天空無端染橙，我們安慰自己很快就要天亮；"
        "木牆後頭傳來嗡鳴，我們假裝那是返航的船聲。"
    ),
    "book.noclip_backrooms.l13f.1.p5": (
        "如果你走進了這座前哨站，別再找人住過的痕跡了。這裡從沒有人駐守，"
        "它只是溫室照著記憶臨摹出的空殼。\n\n"
        "窗外的風景大得讓人窒息時，退回沒有玻璃的木屋吧。"
    ),

    # James-H. — After Day Zero (5 pages, 1981-09-17)
    "book.noclip_backrooms.l13f.2.p1": (
        "【零日後】\n"
        "詹姆斯-H.\n"
        "1981 年 9 月 17 日\n\n"
        "經過第三座宴會廳後，我便不再數走廊了。"
        "背包塞滿了撬不開半片玻璃的工具，靴底依舊在高低不平的灰石板上打滑。"
    ),
    "book.noclip_backrooms.l13f.2.p2": (
        "每隔一小時，細雨就會準時敲打玻璃穹頂，飄出一股像杏仁水般的甜香。"
        "我曾伸手去摸天花板的接縫——沒有裂痕，沒有滲水，只有微弱又頑固的振動。"
    ),
    "book.noclip_backrooms.l13f.2.p3": (
        "白霧毫無預警染成濃橙時，走廊深處漂來一段柔和的派對樂聲，"
        "像是隔著幾道牆的老唱片。我的錄音機把每個音符都收了進去，"
        "唯有手上的無線電怎麼調都只剩刺耳白噪。"
    ),
    "book.noclip_backrooms.l13f.2.p4": (
        "第三座大廳的白桌布上，擺著半盤還冒著熱氣的剩菜。"
        "我坐在對面聽雨聲看了很久，猜不透前一個人為什麼吃到一半就離席。"
        "飢餓讓喉嚨發緊，我差點伸出了手。"
    ),
    "book.noclip_backrooms.l13f.2.p5": (
        "就在那時，餘光掃過玻璃之外。白霧裂開一瞬，遠處龐大得不像真實的世界正靜靜望著我。\n\n"
        "我猛地推倒椅子，沒有碰那盤菜。無論你多餓，別在桌邊停下來。"
    ),

    # Environmental wall/floor inscriptions
    "graffiti.noclip_backrooms.exit.l13f.story_day_zero": "菜還是溫的。\n別再坐下。\n— J.H. 1981",
    "graffiti.noclip_backrooms.exit.l13f.story_holmes_1": "沒人在這裡住過。\n只是等待的副本。",
    "graffiti.noclip_backrooms.exit.l13f.story_holmes_2": "受困孤島的漁夫，\n望著玻璃外的白海。",
    "graffiti.noclip_backrooms.exit.l13f.story_ingram": "入口不苦，\n九十分鐘後發作。",

    # 10-line greenhouse poem split across 5 two-line inscriptions
    "graffiti.noclip_backrooms.exit.l13f.poem_0": "微風吹過無盡長廊，\n透明高牆從不裂開。",
    "graffiti.noclip_backrooms.exit.l13f.poem_1": "白霧吞沒腳底與樑柱，\n無物托住這座玻璃。",
    "graffiti.noclip_backrooms.exit.l13f.poem_2": "每塊牌子忘了字跡，\n每朵花都像某個舊臉。",
    "graffiti.noclip_backrooms.exit.l13f.poem_3": "橙色天空忘了晝夜，\n杏仁甜雨碰觸不到。",
    "graffiti.noclip_backrooms.exit.l13f.poem_4": "趁溫室甦醒前別回頭，\n沿著石板一路走下去。",
}


def merge_lang(path: Path, additions: dict[str, str]) -> None:
    data = json.loads(path.read_text(encoding="utf-8"))
    for k, v in additions.items():
        data[k] = v
    path.write_text(json.dumps(data, indent=2, ensure_ascii=False) + "\n", encoding="utf-8")


def main() -> None:
    merge_lang(LANG_EN, EN_KEYS)
    merge_lang(LANG_ZH, ZH_KEYS)
    print(f"Merged {len(EN_KEYS)} EN and {len(ZH_KEYS)} ZH story book/inscription keys.")


if __name__ == "__main__":
    main()
