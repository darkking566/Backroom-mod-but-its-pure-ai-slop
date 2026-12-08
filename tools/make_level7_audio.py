"""Downloads & builds Level 7 ("Thalassophobia") open-source sound effects
into src/main/resources/assets/noclip_backrooms/sounds/level7/*.ogg.

Downloads & caches verified CC0 1.0 Freesound.org recordings into
tools/.cache/level7_audio/, extracts active segments, filters/blends/normalizes
them to mono 44.1 kHz Ogg Vorbis with ffmpeg, validates every clip via
ffprobe + volumedetect, cleans obsolete .ogg files, and updates sounds.json.

Fail-loud: raises immediately if any download or audio validation check fails
(never falls back to synthetic audio).

Run from repo root:
  C:/Users/dark/miniconda3/python.exe tools/make_level7_audio.py
  C:/Users/dark/miniconda3/python.exe tools/make_level7_audio.py --print-credits
"""
from concurrent.futures import ThreadPoolExecutor, as_completed
import json
import os
from pathlib import Path
import shutil
import struct
import subprocess
import sys
import urllib.request

ROOT = Path(__file__).resolve().parent.parent
CACHE = ROOT / "tools/.cache/level7_audio"
ASSETS = ROOT / "src/main/resources/assets/noclip_backrooms"
OUT = ASSETS / "sounds/level7"
SOUNDS_JSON = ASSETS / "sounds.json"
SR = 44100

FFMPEG = (
    shutil.which("ffmpeg")
    or r"C:\Users\dark\AppData\Local\Microsoft\WinGet\Packages\Gyan.FFmpeg_Microsoft.Winget.Source_8wekyb3d8bbwe\ffmpeg-9.0.2-full_build\bin\ffmpeg.exe"
)
FFPROBE = shutil.which("ffprobe") or str(Path(FFMPEG).with_name("ffprobe.exe"))

# Verified CC0 1.0 Universal (Public Domain) recordings on Freesound.org (checked 2026-12-08).
SOURCES = {
    # Air horn (6)
    "131930": {
        "author": "mcpable",
        "title": "Industrial Air Horn",
        "url": "https://freesound.org/people/mcpable/sounds/131930/",
        "preview": "https://cdn.freesound.org/previews/131/131930_1542102-hq.mp3",
    },
    "346108": {
        "author": "PearceWilsonKing",
        "title": "Boat Horn",
        "url": "https://freesound.org/people/PearceWilsonKing/sounds/346108/",
        "preview": "https://cdn.freesound.org/previews/346/346108_3906011-hq.mp3",
    },
    "437687": {
        "author": "SamsterBirdies",
        "title": "Loud boat horn",
        "url": "https://freesound.org/people/SamsterBirdies/sounds/437687/",
        "preview": "https://cdn.freesound.org/previews/437/437687_5487341-hq.mp3",
    },
    "577494": {
        "author": "TRP",
        "title": "120616 Boat horn, harbour tour, NYC.flac",
        "url": "https://freesound.org/people/TRP/sounds/577494/",
        "preview": "https://cdn.freesound.org/previews/577/577494_97550-hq.mp3",
    },
    "441223": {
        "author": "devy32",
        "title": "Boat Horn.aif",
        "url": "https://freesound.org/people/devy32/sounds/441223/",
        "preview": "https://cdn.freesound.org/previews/441/441223_6072659-hq.mp3",
    },
    "162350": {
        "author": "felix.blume",
        "title": "Boat Horn",
        "url": "https://freesound.org/people/felix.blume/sounds/162350/",
        "preview": "https://cdn.freesound.org/previews/162/162350_1661766-hq.mp3",
    },
    # Hatch shriek (6)
    "828392": {
        "author": "sabrinaaiuijijiji",
        "title": "DOORMet_metal door rusty creak high-pitched long creaking rumbling",
        "url": "https://freesound.org/people/sabrinaaiuijijiji/sounds/828392/",
        "preview": "https://cdn.freesound.org/previews/828/828392_17821889-hq.mp3",
    },
    "637583": {
        "author": "kyles",
        "title": "gate big rusty metal door garage open heavy creak rattle.flac",
        "url": "https://freesound.org/people/kyles/sounds/637583/",
        "preview": "https://cdn.freesound.org/previews/637/637583_612689-hq.mp3",
    },
    "429130": {
        "author": "leonelmail",
        "title": "Spring Loaded Metal Door Creak Open Close 02",
        "url": "https://freesound.org/people/leonelmail/sounds/429130/",
        "preview": "https://cdn.freesound.org/previews/429/429130_4437257-hq.mp3",
    },
    "207993": {
        "author": "unfa",
        "title": "Rusty Metal Creaking",
        "url": "https://freesound.org/people/unfa/sounds/207993/",
        "preview": "https://cdn.freesound.org/previews/207/207993_1038806-hq.mp3",
    },
    "656605": {
        "author": "ME_Studios_Official",
        "title": "Opening Metal Creak mp3",
        "url": "https://freesound.org/people/ME_Studios_Official/sounds/656605/",
        "preview": "https://cdn.freesound.org/previews/656/656605_9454816-hq.mp3",
    },
    "824572": {
        "author": "RICHERlandTV",
        "title": "Rusty Gate",
        "url": "https://freesound.org/people/RICHERlandTV/sounds/824572/",
        "preview": "https://cdn.freesound.org/previews/824/824572_3450800-hq.mp3",
    },
    # Hull knock (6)
    "410362": {
        "author": "BenjaminNelan",
        "title": "Metal Knocking",
        "url": "https://freesound.org/people/BenjaminNelan/sounds/410362/",
        "preview": "https://cdn.freesound.org/previews/410/410362_1196020-hq.mp3",
    },
    "344565": {
        "author": "dster777",
        "title": "Metal Knock 1.wav",
        "url": "https://freesound.org/people/dster777/sounds/344565/",
        "preview": "https://cdn.freesound.org/previews/344/344565_5048307-hq.mp3",
    },
    "344554": {
        "author": "dster777",
        "title": "Metal Knock 2.wav",
        "url": "https://freesound.org/people/dster777/sounds/344554/",
        "preview": "https://cdn.freesound.org/previews/344/344554_5048307-hq.mp3",
    },
    "679321": {
        "author": "gamer500",
        "title": "hard knocking metal door",
        "url": "https://freesound.org/people/gamer500/sounds/679321/",
        "preview": "https://cdn.freesound.org/previews/679/679321_14220036-hq.mp3",
    },
    "561006": {
        "author": "KaBlazik_Samples",
        "title": "KB_MetalKnocking.wav",
        "url": "https://freesound.org/people/KaBlazik_Samples/sounds/561006/",
        "preview": "https://cdn.freesound.org/previews/561/561006_12170839-hq.mp3",
    },
    "104370": {
        "author": "RutgerMuller",
        "title": "Metal Radiator Tapped.aif",
        "url": "https://freesound.org/people/RutgerMuller/sounds/104370/",
        "preview": "https://cdn.freesound.org/previews/104/104370_179538-hq.mp3",
    },
    # Abyss call (6)
    "470167": {
        "author": "Atrius1",
        "title": "35_Ballena1.wav (Whale1)",
        "url": "https://freesound.org/people/Atrius1/sounds/470167/",
        "preview": "https://cdn.freesound.org/previews/470/470167_9982371-hq.mp3",
    },
    "470166": {
        "author": "Atrius1",
        "title": "36_Ballena2.wav(Whale2)",
        "url": "https://freesound.org/people/Atrius1/sounds/470166/",
        "preview": "https://cdn.freesound.org/previews/470/470166_9982371-hq.mp3",
    },
    "470165": {
        "author": "Atrius1",
        "title": "37_Ballena3.wav (whale3)",
        "url": "https://freesound.org/people/Atrius1/sounds/470165/",
        "preview": "https://cdn.freesound.org/previews/470/470165_9982371-hq.mp3",
    },
    "171945": {
        "author": "RebekahDay",
        "title": "LowWhalesong.wav",
        "url": "https://freesound.org/people/RebekahDay/sounds/171945/",
        "preview": "https://cdn.freesound.org/previews/171/171945_3206712-hq.mp3",
    },
    "529388": {
        "author": "DanJFilms",
        "title": "Disturbing Horror Whale Ambiance",
        "url": "https://freesound.org/people/DanJFilms/sounds/529388/",
        "preview": "https://cdn.freesound.org/previews/529/529388_11030713-hq.mp3",
    },
    "563690": {
        "author": "J.R.Mythical",
        "title": "Long howl) whale and monster.wav",
        "url": "https://freesound.org/people/J.R.Mythical/sounds/563690/",
        "preview": "https://cdn.freesound.org/previews/563/563690_12393343-hq.mp3",
    },
    # Deep ambient + ship creaks (8)
    "685733": {
        "author": "xkeril",
        "title": "Drone underwater slow",
        "url": "https://freesound.org/people/xkeril/sounds/685733/",
        "preview": "https://cdn.freesound.org/previews/685/685733_13504080-hq.mp3",
    },
    "567347": {
        "author": "Merrick079",
        "title": "Underwater ambience.wav",
        "url": "https://freesound.org/people/Merrick079/sounds/567347/",
        "preview": "https://cdn.freesound.org/previews/567/567347_12735833-hq.mp3",
    },
    "543005": {
        "author": "Bigelowed",
        "title": "Submerged",
        "url": "https://freesound.org/people/Bigelowed/sounds/543005/",
        "preview": "https://cdn.freesound.org/previews/543/543005_4551835-hq.mp3",
    },
    "773947": {
        "author": "GirlWithSoundRecorder",
        "title": "Below the Sea Underwater Soundscape Korcula, Croatia",
        "url": "https://freesound.org/people/GirlWithSoundRecorder/sounds/773947/",
        "preview": "https://cdn.freesound.org/previews/773/773947_7834424-hq.mp3",
    },
    "31574": {
        "author": "Walter_Odington",
        "title": "ship_creak.mp3",
        "url": "https://freesound.org/people/Walter_Odington/sounds/31574/",
        "preview": "https://cdn.freesound.org/previews/31/31574_48671-hq.mp3",
    },
    "393819": {
        "author": "Kinoton",
        "title": "Underwater Ambience",
        "url": "https://freesound.org/people/Kinoton/sounds/393819/",
        "preview": "https://cdn.freesound.org/previews/393/393819_2247456-hq.mp3",
    },
    "113361": {
        "author": "deleted_user_1371021",
        "title": "shipcreaks1.wav",
        "url": "https://freesound.org/people/deleted_user_1371021/sounds/113361/",
        "preview": "https://cdn.freesound.org/previews/113/113361_1371021-hq.mp3",
    },
    "867644": {
        "author": "bassimat",
        "title": "Deep Ocean Rumble - Dark Sea Ambience",
        "url": "https://freesound.org/people/bassimat/sounds/867644/",
        "preview": "https://cdn.freesound.org/previews/867/867644_15636277-hq.mp3",
    },
    # Pressure ring: tinnitus + underwater heartbeat (9)
    "210533": {
        "author": "Sclolex",
        "title": "tinnitus.wav",
        "url": "https://freesound.org/people/Sclolex/sounds/210533/",
        "preview": "https://cdn.freesound.org/previews/210/210533_985466-hq.mp3",
    },
    "377205": {
        "author": "tnturner",
        "title": "tinnitus.wav",
        "url": "https://freesound.org/people/tnturner/sounds/377205/",
        "preview": "https://cdn.freesound.org/previews/377/377205_6972315-hq.mp3",
    },
    "456698": {
        "author": "deleted_user_9482149",
        "title": "Ear Ringing Long (Extended Falloff)",
        "url": "https://freesound.org/people/deleted_user_9482149/sounds/456698/",
        "preview": "https://cdn.freesound.org/previews/456/456698_9482149-hq.mp3",
    },
    "188201": {
        "author": "SpliceSound",
        "title": "Ringing loop.wav",
        "url": "https://freesound.org/people/SpliceSound/sounds/188201/",
        "preview": "https://cdn.freesound.org/previews/188/188201_1480854-hq.mp3",
    },
    "455304": {
        "author": "Klangkobold",
        "title": "Tinnitus",
        "url": "https://freesound.org/people/Klangkobold/sounds/455304/",
        "preview": "https://cdn.freesound.org/previews/455/455304_6229882-hq.mp3",
    },
    "425144": {
        "author": "HoBoTrails",
        "title": "Walking a Heartbeat Underwater",
        "url": "https://freesound.org/people/HoBoTrails/sounds/425144/",
        "preview": "https://cdn.freesound.org/previews/425/425144_6842851-hq.mp3",
    },
    "382025": {
        "author": "bfederi1",
        "title": "Heartbeat Drone.wav",
        "url": "https://freesound.org/people/bfederi1/sounds/382025/",
        "preview": "https://cdn.freesound.org/previews/382/382025_7039112-hq.mp3",
    },
    "482826": {
        "author": "craigsmith",
        "title": "R15-45-Heart Beat.wav",
        "url": "https://freesound.org/people/craigsmith/sounds/482826/",
        "preview": "https://cdn.freesound.org/previews/482/482826_2524442-hq.mp3",
    },
    "794470": {
        "author": "WatermelonDreams",
        "title": "Lo-Fi Heartbeat",
        "url": "https://freesound.org/people/WatermelonDreams/sounds/794470/",
        "preview": "https://cdn.freesound.org/previews/794/794470_17081855-hq.mp3",
    },
    # Valve turn: rusted metal squeak + water drain (10)
    "807417": {
        "author": "Lynxmoth",
        "title": "squeaky valve thing",
        "url": "https://freesound.org/people/Lynxmoth/sounds/807417/",
        "preview": "https://cdn.freesound.org/previews/807/807417_4567997-hq.mp3",
    },
    "534362": {
        "author": "Defaultv",
        "title": "Spring_metal_grind_squeak.mp3",
        "url": "https://freesound.org/people/Defaultv/sounds/534362/",
        "preview": "https://cdn.freesound.org/previews/534/534362_11867884-hq.mp3",
    },
    "758862": {
        "author": "Alex_hears_things",
        "title": "Creaky Metal Door in Underground Car Park",
        "url": "https://freesound.org/people/Alex_hears_things/sounds/758862/",
        "preview": "https://cdn.freesound.org/previews/758/758862_2309965-hq.mp3",
    },
    "570830": {
        "author": "rj13",
        "title": "Industry City - Gate",
        "url": "https://freesound.org/people/rj13/sounds/570830/",
        "preview": "https://cdn.freesound.org/previews/570/570830_8473513-hq.mp3",
    },
    "754343": {
        "author": "SoundsofTheMachine",
        "title": "Motors_1920s_Drivebelt_Spin_Squeel",
        "url": "https://freesound.org/people/SoundsofTheMachine/sounds/754343/",
        "preview": "https://cdn.freesound.org/previews/754/754343_7602203-hq.mp3",
    },
    "452312": {
        "author": "kyles",
        "title": "water drain from large metal sink gurgle pipe.flac",
        "url": "https://freesound.org/people/kyles/sounds/452312/",
        "preview": "https://cdn.freesound.org/previews/452/452312_612689-hq.mp3",
    },
    "461221": {
        "author": "15GPanskaSupsakPatrik",
        "title": "11_Water_Drain.wav",
        "url": "https://freesound.org/people/15GPanskaSupsakPatrik/sounds/461221/",
        "preview": "https://cdn.freesound.org/previews/461/461221_9672278-hq.mp3",
    },
    "834145": {
        "author": "JW_Audio",
        "title": "WATRDran_Delph Reservoir, Bolton, Vertical Drain, Water Flow, Recording_01_JW Audio",
        "url": "https://freesound.org/people/JW_Audio/sounds/834145/",
        "preview": "https://cdn.freesound.org/previews/834/834145_13183432-hq.mp3",
    },
    "683761": {
        "author": "dbache",
        "title": "Water Draining Sink.wav",
        "url": "https://freesound.org/people/dbache/sounds/683761/",
        "preview": "https://cdn.freesound.org/previews/683/683761_2290525-hq.mp3",
    },
    "191875": {
        "author": "zachrau",
        "title": "Water in drain",
        "url": "https://freesound.org/people/zachrau/sounds/191875/",
        "preview": "https://cdn.freesound.org/previews/191/191875_676927-hq.mp3",
    },
    # Safe open (8)
    "678254": {
        "author": "Pixeliota",
        "title": "Bank Vault Combination Lock Sound - V6",
        "url": "https://freesound.org/people/Pixeliota/sounds/678254/",
        "preview": "https://cdn.freesound.org/previews/678/678254_7806746-hq.mp3",
    },
    "115528": {
        "author": "packer7497",
        "title": "Combination_Lock_Packer7497.wav",
        "url": "https://freesound.org/people/packer7497/sounds/115528/",
        "preview": "https://cdn.freesound.org/previews/115/115528_2004654-hq.mp3",
    },
    "439641": {
        "author": "jzielke011",
        "title": "Combination Lock Sounds",
        "url": "https://freesound.org/people/jzielke011/sounds/439641/",
        "preview": "https://cdn.freesound.org/previews/439/439641_4535165-hq.mp3",
    },
    "708579": {
        "author": "Group39",
        "title": "SFX-Int.-Combination Lock",
        "url": "https://freesound.org/people/Group39/sounds/708579/",
        "preview": "https://cdn.freesound.org/previews/708/708579_15367714-hq.mp3",
    },
    "362052": {
        "author": "kyles",
        "title": "safe deposit box door open close squeak various lock unlock.flac",
        "url": "https://freesound.org/people/kyles/sounds/362052/",
        "preview": "https://cdn.freesound.org/previews/362/362052_612689-hq.mp3",
    },
    "734641": {
        "author": "Vrymaa",
        "title": "Lock - strong door",
        "url": "https://freesound.org/people/Vrymaa/sounds/734641/",
        "preview": "https://cdn.freesound.org/previews/734/734641_13973196-hq.mp3",
    },
    "448415": {
        "author": "LordForklift",
        "title": "Bolt Lock 6",
        "url": "https://freesound.org/people/LordForklift/sounds/448415/",
        "preview": "https://cdn.freesound.org/previews/448/448415_2294740-hq.mp3",
    },
    "445774": {
        "author": "DDT197",
        "title": "Bolt lock.WAV",
        "url": "https://freesound.org/people/DDT197/sounds/445774/",
        "preview": "https://cdn.freesound.org/previews/445/445774_8292592-hq.mp3",
    },
    # Thing roar (6)
    "345736": {
        "author": "noahpardo",
        "title": "NPX Deep Roar Echo 1.wav",
        "url": "https://freesound.org/people/noahpardo/sounds/345736/",
        "preview": "https://cdn.freesound.org/previews/345/345736_6246023-hq.mp3",
    },
    "469123": {
        "author": "Manim8",
        "title": "Demon_Lion_Monster_Growl_Roar",
        "url": "https://freesound.org/people/Manim8/sounds/469123/",
        "preview": "https://cdn.freesound.org/previews/469/469123_4996003-hq.mp3",
    },
    "222523": {
        "author": "uagadugu",
        "title": "Deep Monster Growl",
        "url": "https://freesound.org/people/uagadugu/sounds/222523/",
        "preview": "https://cdn.freesound.org/previews/222/222523_255863-hq.mp3",
    },
    "354182": {
        "author": "Jofae",
        "title": "Creature Roar",
        "url": "https://freesound.org/people/Jofae/sounds/354182/",
        "preview": "https://cdn.freesound.org/previews/354/354182_6512973-hq.mp3",
    },
    "267240": {
        "author": "zerokingfull",
        "title": "Monster roar.mp3",
        "url": "https://freesound.org/people/zerokingfull/sounds/267240/",
        "preview": "https://cdn.freesound.org/previews/267/267240_4450479-hq.mp3",
    },
    "869056": {
        "author": "SignatureSoundsOrg",
        "title": "Monster_Growls_Grunts_10",
        "url": "https://freesound.org/people/SignatureSoundsOrg/sounds/869056/",
        "preview": "https://cdn.freesound.org/previews/869/869056_19205925-hq.mp3",
    },
    # Thing snap (7)
    "467701": {
        "author": "LucasDuff",
        "title": "monster bite",
        "url": "https://freesound.org/people/LucasDuff/sounds/467701/",
        "preview": "https://cdn.freesound.org/previews/467/467701_8272463-hq.mp3",
    },
    "445987": {
        "author": "Breviceps",
        "title": "Horror / Zombie - Biting on bones",
        "url": "https://freesound.org/people/Breviceps/sounds/445987/",
        "preview": "https://cdn.freesound.org/previews/445/445987_9159316-hq.mp3",
    },
    "588724": {
        "author": "c64cosmin",
        "title": "monster attacking 0",
        "url": "https://freesound.org/people/c64cosmin/sounds/588724/",
        "preview": "https://cdn.freesound.org/previews/588/588724_7834773-hq.mp3",
    },
    "655707": {
        "author": "Zott820",
        "title": "Wet Crunching 2",
        "url": "https://freesound.org/people/Zott820/sounds/655707/",
        "preview": "https://cdn.freesound.org/previews/655/655707_2558531-hq.mp3",
    },
    "816237": {
        "author": "qubodup",
        "title": "Crunch",
        "url": "https://freesound.org/people/qubodup/sounds/816237/",
        "preview": "https://cdn.freesound.org/previews/816/816237_71257-hq.mp3",
    },
    "528962": {
        "author": "steenish",
        "title": "Crunch",
        "url": "https://freesound.org/people/steenish/sounds/528962/",
        "preview": "https://cdn.freesound.org/previews/528/528962_11720698-hq.mp3",
    },
    "124544": {
        "author": "cubix",
        "title": "underwater explosion.wav",
        "url": "https://freesound.org/people/cubix/sounds/124544/",
        "preview": "https://cdn.freesound.org/previews/124/124544_276157-hq.mp3",
    },
    # Phonograph (7)
    "609698": {
        "author": "Johnnie_Holiday",
        "title": "Old Gramophone Melody 100bpm.wav",
        "url": "https://freesound.org/people/Johnnie_Holiday/sounds/609698/",
        "preview": "https://cdn.freesound.org/previews/609/609698_4819210-hq.mp3",
    },
    "449750": {
        "author": "RutgerMuller",
        "title": "Detuned_Piano_CrappyWaltz.wav",
        "url": "https://freesound.org/people/RutgerMuller/sounds/449750/",
        "preview": "https://cdn.freesound.org/previews/449/449750_179538-hq.mp3",
    },
    "194577": {
        "author": "cosmician",
        "title": "Old Gramophone.flac",
        "url": "https://freesound.org/people/cosmician/sounds/194577/",
        "preview": "https://cdn.freesound.org/previews/194/194577_2863054-hq.mp3",
    },
    "18627": {
        "author": "Walter_Odington",
        "title": "78 rpm.aif",
        "url": "https://freesound.org/people/Walter_Odington/sounds/18627/",
        "preview": "https://cdn.freesound.org/previews/18/18627_48671-hq.mp3",
    },
    "274379": {
        "author": "Modification1089",
        "title": "creepy music box.wav",
        "url": "https://freesound.org/people/Modification1089/sounds/274379/",
        "preview": "https://cdn.freesound.org/previews/274/274379_3201756-hq.mp3",
    },
    "616831": {
        "author": "TRP",
        "title": "Gramophone, old record player, motor noise, surface static, start stop scratches, pops (2012).wav",
        "url": "https://freesound.org/people/TRP/sounds/616831/",
        "preview": "https://cdn.freesound.org/previews/616/616831_97550-hq.mp3",
    },
    "719879": {
        "author": "TheSurfboardingGiraffe",
        "title": "Old Vinyl Record Film Optical White Background Noise",
        "url": "https://freesound.org/people/TheSurfboardingGiraffe/sounds/719879/",
        "preview": "https://cdn.freesound.org/previews/719/719879_7597896-hq.mp3",
    },
    # Ocean swell (5)
    "859143": {
        "author": "CVLTIV8R",
        "title": "Raging Ocean from the Cliffside in Big Lagoon, CA 2",
        "url": "https://freesound.org/people/CVLTIV8R/sounds/859143/",
        "preview": "https://cdn.freesound.org/previews/859/859143_2520418-hq.mp3",
    },
    "450634": {
        "author": "kyles",
        "title": "waves ocean crash on beach nearby wide big metallic sound.flac",
        "url": "https://freesound.org/people/kyles/sounds/450634/",
        "preview": "https://cdn.freesound.org/previews/450/450634_612689-hq.mp3",
    },
    "546862": {
        "author": "FunnyVoices",
        "title": "waves crashing into shore parkdale beach.wav",
        "url": "https://freesound.org/people/FunnyVoices/sounds/546862/",
        "preview": "https://cdn.freesound.org/previews/546/546862_12187251-hq.mp3",
    },
    "620213": {
        "author": "uniuniversal",
        "title": "Waves_Crashing_Rocks_IT.wav",
        "url": "https://freesound.org/people/uniuniversal/sounds/620213/",
        "preview": "https://cdn.freesound.org/previews/620/620213_13601611-hq.mp3",
    },
    "847909": {
        "author": "richwise",
        "title": "Waves crashing into sea wall, Freshwater Bay, Isle of Wight",
        "url": "https://freesound.org/people/richwise/sounds/847909/",
        "preview": "https://cdn.freesound.org/previews/847/847909_1481531-hq.mp3",
    },
    # Thing wake (5)
    "336470": {
        "author": "csaszi",
        "title": "Underwater_rumble_CsG.wav",
        "url": "https://freesound.org/people/csaszi/sounds/336470/",
        "preview": "https://cdn.freesound.org/previews/336/336470_1147184-hq.mp3",
    },
    "875512": {
        "author": "loganzsound",
        "title": "Ambient Deep Bubbly Rumble Loop",
        "url": "https://freesound.org/people/loganzsound/sounds/875512/",
        "preview": "https://cdn.freesound.org/previews/875/875512_16682330-hq.mp3",
    },
    "366159": {
        "author": "DCSFX",
        "title": "Underwater [Loop] AMB.wav",
        "url": "https://freesound.org/people/DCSFX/sounds/366159/",
        "preview": "https://cdn.freesound.org/previews/366/366159_6725579-hq.mp3",
    },
    "195509": {
        "author": "cubicApocalypse",
        "title": "underwater_loop1.wav",
        "url": "https://freesound.org/people/cubicApocalypse/sounds/195509/",
        "preview": "https://cdn.freesound.org/previews/195/195509_3616592-hq.mp3",
    },
    "448460": {
        "author": "psiboy123",
        "title": "Underwater White Noise.wav",
        "url": "https://freesound.org/people/psiboy123/sounds/448460/",
        "preview": "https://cdn.freesound.org/previews/448/448460_9094364-hq.mp3",
    },
    # Mirror reflection eerie whispers (5)
    "515239": {
        "author": "danlucaz",
        "title": "Creepy Whispering #1",
        "url": "https://freesound.org/people/danlucaz/sounds/515239/",
        "preview": "https://cdn.freesound.org/previews/515/515239_9996727-hq.mp3",
    },
    "194628": {
        "author": "qubodup",
        "title": "Ghostly Whispering",
        "url": "https://freesound.org/people/qubodup/sounds/194628/",
        "preview": "https://cdn.freesound.org/previews/194/194628_71257-hq.mp3",
    },
    "856169": {
        "author": "brktkrgll",
        "title": "Spectral Ghost Whisper Breeze Whoosh",
        "url": "https://freesound.org/people/brktkrgll/sounds/856169/",
        "preview": "https://cdn.freesound.org/previews/856/856169_18901108-hq.mp3",
    },
    "656439": {
        "author": "IENBA",
        "title": "Ghost Whispers",
        "url": "https://freesound.org/people/IENBA/sounds/656439/",
        "preview": "https://cdn.freesound.org/previews/656/656439_9616576-hq.mp3",
    },
    "341841": {
        "author": "IanStarGem",
        "title": "whisper.wav",
        "url": "https://freesound.org/people/IanStarGem/sounds/341841/",
        "preview": "https://cdn.freesound.org/previews/341/341841_4965320-hq.mp3",
    },
    # Mirror reflection surface shatter (5)
    "272489": {
        "author": "Ferguido",
        "title": "Glass_breaking_with_water_layered.wav",
        "url": "https://freesound.org/people/Ferguido/sounds/272489/",
        "preview": "https://cdn.freesound.org/previews/272/272489_2696471-hq.mp3",
    },
    "701710": {
        "author": "egeexyz",
        "title": "Big Mirror Crashing in Other Room",
        "url": "https://freesound.org/people/egeexyz/sounds/701710/",
        "preview": "https://cdn.freesound.org/previews/701/701710_12034339-hq.mp3",
    },
    "702905": {
        "author": "FALL-E",
        "title": "Glass, break, smash, shatte, crash.wav",
        "url": "https://freesound.org/people/FALL-E/sounds/702905/",
        "preview": "https://cdn.freesound.org/previews/702/702905_15101941-hq.mp3",
    },
    "806423": {
        "author": "Sanderboah",
        "title": "Car windshield crack",
        "url": "https://freesound.org/people/Sanderboah/sounds/806423/",
        "preview": "https://cdn.freesound.org/previews/806/806423_13017680-hq.mp3",
    },
    "258354": {
        "author": "alienistcog",
        "title": "pool-cover-ice.aiff",
        "url": "https://freesound.org/people/alienistcog/sounds/258354/",
        "preview": "https://cdn.freesound.org/previews/258/258354_296888-hq.mp3",
    },
}


# Clip provenance record: list of (out_ogg_name, [source_ids]) populated during build.
CLIP_CREDITS: list[tuple[str, list[str], str]] = []


def download_cached(sid: str) -> Path:
    info = SOURCES[sid]
    dst = CACHE / f"{sid}_raw.mp3"
    if dst.exists() and dst.stat().st_size > 2000:
        return dst
    req = urllib.request.Request(info["preview"], headers={"User-Agent": "Mozilla/5.0"})
    data = urllib.request.urlopen(req, timeout=30).read()
    if len(data) < 2000:
        raise RuntimeError(f"Preview too small for {sid} ({info['url']}): {len(data)} B")
    dst.write_bytes(data)
    return dst


def run_ffmpeg(args: list[str]) -> None:
    proc = subprocess.run(
        [FFMPEG, "-y", "-hide_banner", "-loglevel", "error", *args],
        capture_output=True,
        text=True,
    )
    if proc.returncode != 0:
        raise RuntimeError(f"ffmpeg failed: {proc.stderr}")


def find_active_start(
    mp3_path: Path,
    window_s: float,
    min_start: float = 0.0,
    pre_roll: float = 0.10,
) -> float:
    """Finds the start offset (seconds) of the highest-energy window of length window_s.

    Decodes at most the first 90s to 22.05 kHz mono float32 PCM (fast & captures
    tinnitus/creak harmonics) so long Freesound recordings don't yield silence.
    """
    scan_sr = 22050
    proc = subprocess.run(
        [
            FFMPEG, "-v", "error", "-t", "90", "-i", str(mp3_path),
            "-ac", "1", "-ar", str(scan_sr), "-f", "f32le", "-",
        ],
        capture_output=True,
        check=True,
    )
    raw = proc.stdout
    total_samples = len(raw) // 4
    if total_samples == 0:
        return min_start
    # Downsample to 20 ms energy frames (441 samples per frame)
    hop = scan_sr // 50
    n_frames = total_samples // hop
    win_frames = max(1, int(window_s * 50))
    if n_frames <= win_frames:
        return 0.0
    energies: list[float] = []
    unpack = struct.Struct(f"<{hop}f").unpack_from
    for i in range(n_frames):
        frame = unpack(raw, i * hop * 4)
        energies.append(sum(x * x for x in frame))

    start_frame = min(int(min_start * 50), max(0, n_frames - win_frames))
    cur = sum(energies[start_frame : start_frame + win_frames])
    best_sum = cur
    best_frame = start_frame
    for f in range(start_frame + 1, n_frames - win_frames + 1):
        cur += energies[f + win_frames - 1] - energies[f - 1]
        if cur > best_sum:
            best_sum = cur
            best_frame = f
    return round(max(min_start, best_frame / 50.0 - pre_roll), 3)


def make_ogg_from_filter(inputs: list[Path], filter_complex: str, out_path: Path) -> None:
    args: list[str] = []
    for inp in inputs:
        args.extend(["-i", str(inp)])
    args.extend([
        "-filter_complex", filter_complex,
        "-map", "[out]",
        "-ac", "1", "-ar", str(SR), "-c:a", "libvorbis", "-q:a", "5",
        str(out_path),
    ])
    run_ffmpeg(args)


def probe_audio(path: Path) -> dict:
    proc = subprocess.run(
        [
            FFPROBE, "-v", "error", "-select_streams", "a:0",
            "-show_entries", "stream=codec_name,channels,sample_rate",
            "-show_entries", "format=duration",
            "-of", "json", str(path),
        ],
        capture_output=True,
        text=True,
        check=True,
    )
    info = json.loads(proc.stdout)
    stream = info["streams"][0]
    dur = float(info["format"]["duration"])
    vproc = subprocess.run(
        [
            FFMPEG, "-i", str(path), "-af", "volumedetect", "-f", "null",
            "NUL" if os.name == "nt" else "/dev/null",
        ],
        capture_output=True,
        text=True,
    )
    mean_db = -91.0
    max_db = -91.0
    for line in vproc.stderr.splitlines():
        if "mean_volume:" in line:
            mean_db = float(line.split("mean_volume:")[1].split("dB")[0].strip())
        elif "max_volume:" in line:
            max_db = float(line.split("max_volume:")[1].split("dB")[0].strip())
    return {
        "codec": stream["codec_name"],
        "channels": int(stream["channels"]),
        "sample_rate": int(stream["sample_rate"]),
        "duration": round(dur, 3),
        "mean_db": mean_db,
        "max_db": max_db,
        "size": path.stat().st_size,
    }


def validate_ogg(path: Path) -> dict:
    stats = probe_audio(path)
    assert stats["codec"] == "vorbis", f"{path.name}: bad codec {stats}"
    assert stats["channels"] == 1, f"{path.name}: expected mono, got {stats}"
    assert stats["sample_rate"] == SR, f"{path.name}: expected {SR} Hz, got {stats}"
    assert stats["duration"] >= 0.35, f"{path.name}: too short {stats}"
    assert stats["mean_db"] > -38.0, f"{path.name}: too quiet/silent {stats}"
    assert stats["max_db"] > -14.0, f"{path.name}: peak too low {stats}"
    assert stats["size"] > 2048, f"{path.name}: file too small {stats}"
    return stats


def update_sounds_json(entries: dict) -> None:
    data = json.loads(SOUNDS_JSON.read_text(encoding="utf-8")) if SOUNDS_JSON.exists() else {}
    for old_key in [k for k in data if k.startswith("level7.") or k.startswith("l7_sfx_")]:
        del data[old_key]
    data.update(entries)
    SOUNDS_JSON.write_text(json.dumps(data, indent=2, ensure_ascii=False) + "\n", encoding="utf-8")


def register_credits(out_name: str, sids: list[str], note: str = "") -> None:
    CLIP_CREDITS.append((out_name, sids, note))


def format_credits_markdown() -> str:
    lines = [
        "### Level 7 audio (`sounds/level7/`)",
        "",
        f"All {len(CLIP_CREDITS)} sound files in `src/main/resources/assets/noclip_backrooms/sounds/level7/` are processed and normalized by `tools/make_level7_audio.py` from verified **CC0 1.0 Public Domain** recordings on Freesound.org:",
        "",
    ]
    for out_name, sids, note in CLIP_CREDITS:
        if len(sids) == 1:
            info = SOURCES[sids[0]]
            suffix = f" ({note})" if note else ""
            lines.extend([
                f"- `{out_name}`",
                f"  - Source: *{info['title']}* by **{info['author']}**{suffix}",
                f"  - URL: {info['url']}",
                "  - License: CC0 1.0 (Public Domain)",
                "",
            ])
        else:
            parts = []
            for sid in sids:
                info = SOURCES[sid]
                parts.append(f"*{info['title']}* by **{info['author']}** ({info['url']}, CC0 1.0)")
            joined = "; ".join(parts)
            suffix = f" — {note}" if note else ""
            lines.extend([
                f"- `{out_name}`",
                f"  - Source: Blended from {joined}{suffix}",
                "  - License: CC0 1.0 (Public Domain)",
                "",
            ])
    return "\n".join(lines)


def build_manifest_and_run(render_audio: bool = True) -> dict[str, dict]:
    OUT.mkdir(parents=True, exist_ok=True)
    CACHE.mkdir(parents=True, exist_ok=True)
    CLIP_CREDITS.clear()

    downloaded: dict[str, Path] = {}
    if render_audio:
        with ThreadPoolExecutor(max_workers=8) as pool:
            futures = {pool.submit(download_cached, sid): sid for sid in SOURCES}
            for fut in as_completed(futures):
                sid = futures[fut]
                downloaded[sid] = fut.result()
        print(f"Freesound CC0 downloads ready: {len(downloaded)}/{len(SOURCES)}", flush=True)

    produced_files: set[str] = set()
    stats_map: dict[str, dict] = {}

    def single(
        out_name: str,
        sid: str,
        dur: float,
        start_s: float | None = None,
        min_start: float = 0.0,
        strip_silence: bool = True,
        fade_in: float = 0.04,
        fade_out: float = 0.25,
        target_i: int = -16,
        extra: str = "",
        note: str = "",
    ) -> None:
        produced_files.add(out_name)
        register_credits(out_name, [sid], note)
        if not render_audio:
            return
        src = downloaded[sid]
        st = find_active_start(src, dur, min_start=min_start) if start_s is None else start_s
        sil = "silenceremove=start_periods=1:start_duration=0.02:start_threshold=-50dB," if strip_silence else ""
        ex = f",{extra}" if extra else ""
        fc = (
            f"[0:a]atrim=start={st}:duration={dur + 6.0},asetpts=PTS-STARTPTS,"
            f"{sil}atrim=duration={dur},asetpts=PTS-STARTPTS{ex},"
            f"afade=t=in:st=0:d={fade_in},"
            f"areverse,afade=t=in:st=0:d={fade_out},areverse,"
            f"loudnorm=I={target_i}:TP=-1.5[out]"
        )
        out = OUT / out_name
        make_ogg_from_filter([src], fc, out)
        stats_map[out_name] = validate_ogg(out)

    def blend(
        out_name: str,
        sid1: str,
        sid2: str,
        dur1: float,
        dur2: float,
        start1: float | None = None,
        start2: float | None = None,
        min_start1: float = 0.0,
        min_start2: float = 0.0,
        delay2_ms: int = 0,
        w1: float = 1.0,
        w2: float = 0.65,
        amix_duration: str = "first",
        fade_in: float = 0.20,
        fade_out: float = 0.35,
        target_i: int = -16,
        extra1: str = "",
        extra2: str = "",
        extra_mix: str = "",
        note: str = "",
    ) -> None:
        produced_files.add(out_name)
        register_credits(out_name, [sid1, sid2], note)
        if not render_audio:
            return
        src1, src2 = downloaded[sid1], downloaded[sid2]
        st1 = find_active_start(src1, dur1, min_start=min_start1) if start1 is None else start1
        st2 = find_active_start(src2, dur2, min_start=min_start2) if start2 is None else start2
        ex1 = f",{extra1}" if extra1 else ""
        ex2 = f",{extra2}" if extra2 else ""
        exm = f",{extra_mix}" if extra_mix else ""
        delay_f = f",adelay={delay2_ms}|{delay2_ms}" if delay2_ms > 0 else ""
        fc = (
            f"[0:a]atrim=start={st1}:duration={dur1},asetpts=PTS-STARTPTS{ex1}[a0];"
            f"[1:a]atrim=start={st2}:duration={dur2},asetpts=PTS-STARTPTS{ex2}{delay_f}[a1];"
            f"[a0][a1]amix=inputs=2:duration={amix_duration}:weights='{w1} {w2}':normalize=0{exm},"
            f"afade=t=in:st=0:d={fade_in},"
            f"areverse,afade=t=in:st=0:d={fade_out},areverse,"
            f"loudnorm=I={target_i}:TP=-1.5[out]"
        )
        out = OUT / out_name
        make_ogg_from_filter([src1, src2], fc, out)
        stats_map[out_name] = validate_ogg(out)

    # 1. Air horn (6 variants)
    for idx, (sid, dur) in enumerate([
        ("131930", 2.1),
        ("346108", 2.3),
        ("437687", 2.2),
        ("577494", 2.4),
        ("441223", 2.3),
        ("162350", 2.4),
    ], start=1):
        single(f"air_horn_{idx}.ogg", sid, dur, fade_in=0.02, fade_out=0.18, target_i=-14)

    # 2. Hatch shriek (6 variants)
    for idx, (sid, dur) in enumerate([
        ("828392", 2.4),
        ("637583", 2.3),
        ("429130", 2.2),
        ("207993", 2.4),
        ("656605", 2.2),
        ("824572", 2.4),
    ], start=1):
        single(f"hatch_shriek_{idx}.ogg", sid, dur, fade_in=0.03, fade_out=0.22, target_i=-15)

    # 3. Hull knock (6 variants, submerged lowpass)
    for idx, (sid, dur) in enumerate([
        ("410362", 1.1),
        ("344565", 1.0),
        ("344554", 1.1),
        ("679321", 1.1),
        ("561006", 1.2),
        ("104370", 1.1),
    ], start=1):
        single(f"hull_knock_{idx}.ogg", sid, dur, fade_in=0.01, fade_out=0.15, target_i=-15, extra="lowpass=f=1500")

    # 4. Abyss call (6 variants)
    for idx, (sid, dur, extra) in enumerate([
        ("470167", 4.6, "asetrate=44100*0.86,aresample=44100,lowpass=f=1600"),
        ("470166", 4.6, "asetrate=44100*0.86,aresample=44100,lowpass=f=1600"),
        ("470165", 4.4, "asetrate=44100*0.86,aresample=44100,lowpass=f=1600"),
        ("171945", 4.5, "lowpass=f=1800"),
        ("529388", 4.6, "lowpass=f=1800"),
        ("563690", 4.5, "lowpass=f=1800"),
    ], start=1):
        single(f"abyss_call_{idx}.ogg", sid, dur, fade_in=0.25, fade_out=0.55, target_i=-16, extra=extra)

    # 5. Deep ambient (6 variants: 4 underwater drones/soundscapes + 2 ship creak/abyss blends)
    for idx, sid in enumerate(["685733", "567347", "543005", "773947"], start=1):
        single(f"deep_ambient_{idx}.ogg", sid, 6.0, strip_silence=False, fade_in=0.50, fade_out=0.60, target_i=-19)
    blend("deep_ambient_5.ogg", "393819", "31574", 6.0, 5.5,
          w1=0.75, w2=0.85, fade_in=0.45, fade_out=0.55, target_i=-19,
          extra2="lowpass=f=900")
    blend("deep_ambient_6.ogg", "867644", "113361", 5.8, 4.8,
          w1=0.75, w2=0.85, delay2_ms=400, fade_in=0.45, fade_out=0.55, target_i=-19,
          extra2="lowpass=f=900")

    # 6. Pressure ring (5 variants: tinnitus + muffled underwater heartbeat)
    for idx, (tin_sid, hb_sid, hb_min_start) in enumerate([
        ("210533", "425144", 0.0),
        ("377205", "382025", 0.0),
        ("456698", "482826", 0.0),
        ("188201", "794470", 0.0),
        ("455304", "425144", 6.0),
    ], start=1):
        blend(f"pressure_ring_{idx}.ogg", tin_sid, hb_sid, 2.8, 2.8,
              min_start2=hb_min_start, w1=0.35, w2=0.95,
              fade_in=0.30, fade_out=0.50, target_i=-18,
              extra1="lowpass=f=4800", extra2="lowpass=f=240")

    # 7. Valve turn (5 variants: metal valve creak -> water drain rush)
    for idx, (squeak_sid, drain_sid) in enumerate([
        ("807417", "452312"),
        ("534362", "461221"),
        ("758862", "834145"),
        ("570830", "683761"),
        ("754343", "191875"),
    ], start=1):
        blend(f"valve_turn_{idx}.ogg", squeak_sid, drain_sid, 1.4, 2.0,
              delay2_ms=350, w1=0.90, w2=0.75, amix_duration="longest",
              fade_in=0.03, fade_out=0.28, target_i=-15)

    # 8. Safe open (5 variants: vault combo lock + heavy bolt unlocks)
    single("safe_open_1.ogg", "678254", 2.0, fade_in=0.02, fade_out=0.18, target_i=-15)
    blend("safe_open_2.ogg", "115528", "734641", 1.2, 1.4,
          delay2_ms=700, w1=0.85, w2=1.0, amix_duration="longest",
          fade_in=0.02, fade_out=0.18, target_i=-15)
    blend("safe_open_3.ogg", "439641", "448415", 1.2, 1.2,
          delay2_ms=700, w1=0.85, w2=1.0, amix_duration="longest",
          fade_in=0.02, fade_out=0.18, target_i=-15)
    blend("safe_open_4.ogg", "708579", "445774", 1.3, 1.3,
          delay2_ms=700, w1=0.85, w2=1.0, amix_duration="longest",
          fade_in=0.02, fade_out=0.18, target_i=-15)
    single("safe_open_5.ogg", "362052", 2.0, fade_in=0.02, fade_out=0.18, target_i=-15)

    # 9. Thing roar (6 variants, deep underwater pitch & lowpass)
    for idx, (sid, dur) in enumerate([
        ("345736", 3.2),
        ("469123", 3.2),
        ("222523", 3.4),
        ("354182", 2.8),
        ("267240", 3.2),
        ("869056", 3.4),
    ], start=1):
        single(f"thing_roar_{idx}.ogg", sid, dur, fade_in=0.08, fade_out=0.40, target_i=-14,
               extra="asetrate=44100*0.85,aresample=44100,lowpass=f=1800")

    # 10. Thing snap (5 variants: jaw bite/crunch + underwater boom)
    for idx, (bite_sid, dur) in enumerate([
        ("467701", 1.1),
        ("445987", 0.9),
        ("588724", 1.2),
        ("655707", 1.2),
    ], start=1):
        blend(f"thing_snap_{idx}.ogg", bite_sid, "124544", dur, 1.1,
              w1=1.0, w2=0.75, amix_duration="longest",
              fade_in=0.01, fade_out=0.18, target_i=-14,
              extra2="lowpass=f=450")

    # thing_snap_5: concat Crunch (816237) + Crunch (528962) mixed with underwater boom (124544)
    produced_files.add("thing_snap_5.ogg")
    register_credits("thing_snap_5.ogg", ["816237", "528962", "124544"])
    if render_audio:
        s_c1 = find_active_start(downloaded["816237"], 0.40, pre_roll=0.02)
        s_c2 = find_active_start(downloaded["528962"], 0.40, pre_roll=0.02)
        s_boom = find_active_start(downloaded["124544"], 1.1, pre_roll=0.03)
        fc_snap5 = (
            f"[0:a]atrim=start={s_c1}:duration=0.42,asetpts=PTS-STARTPTS[c1];"
            f"[1:a]atrim=start={s_c2}:duration=0.42,asetpts=PTS-STARTPTS[c2];"
            f"[c1][c2]concat=n=2:v=0:a=1[bites];"
            f"[2:a]atrim=start={s_boom}:duration=1.1,asetpts=PTS-STARTPTS,lowpass=f=450[boom];"
            f"[bites][boom]amix=inputs=2:duration=longest:weights='1.0 0.75':normalize=0,"
            f"afade=t=in:st=0:d=0.01,areverse,afade=t=in:st=0:d=0.18,areverse,"
            f"loudnorm=I=-14:TP=-1.5[out]"
        )
        out_s5 = OUT / "thing_snap_5.ogg"
        make_ogg_from_filter([downloaded["816237"], downloaded["528962"], downloaded["124544"]], fc_snap5, out_s5)
        stats_map["thing_snap_5.ogg"] = validate_ogg(out_s5)

    # 11. Phonograph (5 variants: antique horn EQ + vintage gramophone/waltz/crackle)
    horn_eq = "highpass=f=320,lowpass=f=3100"
    blend("phonograph_1.ogg", "609698", "616831", 6.2, 6.2,
          w1=1.0, w2=0.35, fade_in=0.25, fade_out=0.50, target_i=-17, extra1=horn_eq)
    blend("phonograph_2.ogg", "449750", "616831", 6.2, 6.2,
          w1=1.0, w2=0.35, fade_in=0.25, fade_out=0.50, target_i=-17, extra1=horn_eq)
    single("phonograph_3.ogg", "194577", 6.2, fade_in=0.25, fade_out=0.50, target_i=-17, extra=horn_eq)
    single("phonograph_4.ogg", "18627", 6.2, fade_in=0.25, fade_out=0.50, target_i=-17, extra=horn_eq)
    blend("phonograph_5.ogg", "274379", "719879", 6.0, 6.0,
          w1=1.0, w2=0.30, fade_in=0.25, fade_out=0.50, target_i=-17, extra1=horn_eq)

    # 12. Ocean swell (5 variants)
    for idx, (sid, dur) in enumerate([
        ("859143", 3.5),
        ("450634", 3.5),
        ("546862", 3.5),
        ("620213", 3.4),
        ("847909", 3.5),
    ], start=1):
        single(f"ocean_swell_{idx}.ogg", sid, dur, strip_silence=False, fade_in=0.20, fade_out=0.55, target_i=-15,
               extra="lowpass=f=3200")

    # 13. Thing wake (5 variants)
    for idx, (sid, dur, extra) in enumerate([
        ("336470", 3.6, ""),
        ("875512", 3.6, ""),
        ("366159", 3.6, ""),
        ("195509", 3.6, ""),
        ("448460", 3.6, "lowpass=f=650"),
    ], start=1):
        single(f"thing_wake_{idx}.ogg", sid, dur, strip_silence=False, fade_in=0.35, fade_out=0.55, target_i=-16,
               extra=extra)

    # 14. Mirror eerie (5 variants)
    for idx, (sid, dur) in enumerate([
        ("515239", 3.4),
        ("194628", 3.6),
        ("856169", 2.9),
        ("656439", 3.5),
        ("341841", 3.5),
    ], start=1):
        single(f"mirror_eerie_{idx}.ogg", sid, dur, fade_in=0.25, fade_out=0.55, target_i=-16,
               extra="lowpass=f=2400")

    # 15. Mirror shatter (5 variants)
    for idx, (sid, dur) in enumerate([
        ("272489", 1.8),
        ("701710", 1.8),
        ("702905", 1.8),
        ("806423", 1.6),
        ("258354", 1.8),
    ], start=1):
        single(f"mirror_shatter_{idx}.ogg", sid, dur, fade_in=0.01, fade_out=0.28, target_i=-14)

    if not render_audio:
        return {}

    # Remove stale legacy .ogg files (e.g. old procedural clips) so sounds/level7/ is spotless.
    removed = []
    for existing in OUT.glob("*.ogg"):
        if existing.name not in produced_files:
            existing.unlink()
            removed.append(existing.name)
    if removed:
        print(f"Removed {len(removed)} obsolete .ogg files: {sorted(removed)}", flush=True)

    def sref(clip_stem: str, dist: int, vol: float, pitch: float) -> dict:
        return {
            "name": f"noclip_backrooms:level7/{clip_stem}",
            "attenuation_distance": dist,
            "volume": vol,
            "pitch": pitch,
        }

    pitches_6 = [1.0, 0.96, 1.03, 0.98, 1.02, 0.95]
    pitches_5 = [1.0, 0.96, 1.03, 0.98, 1.02]

    entries = {
        "l7_sfx_air_horn": {
            "subtitle": "subtitles.noclip_backrooms.level7.air_horn",
            "sounds": [sref(f"air_horn_{i}", 48, 0.95, pitches_6[i - 1]) for i in range(1, 7)],
        },
        "l7_sfx_hatch_shriek": {
            "subtitle": "subtitles.noclip_backrooms.level7.hatch_shriek",
            "sounds": [sref(f"hatch_shriek_{i}", 40, 0.95, pitches_6[i - 1]) for i in range(1, 7)],
        },
        "l7_sfx_hull_knock": {
            "subtitle": "subtitles.noclip_backrooms.level7.hull_knock",
            "sounds": [sref(f"hull_knock_{i}", 24, 0.90, pitches_6[i - 1]) for i in range(1, 7)],
        },
        "l7_sfx_abyss_call": {
            "subtitle": "subtitles.noclip_backrooms.level7.abyss_call",
            "sounds": [sref(f"abyss_call_{i}", 64, 0.95, pitches_6[i - 1]) for i in range(1, 7)],
        },
        "l7_sfx_deep_ambient": {
            "subtitle": "subtitles.noclip_backrooms.level7.deep_ambient",
            "sounds": [sref(f"deep_ambient_{i}", 24, 0.72, pitches_6[i - 1]) for i in range(1, 7)],
        },
        "l7_sfx_pressure_ring": {
            "subtitle": "subtitles.noclip_backrooms.level7.pressure_ring",
            "sounds": [sref(f"pressure_ring_{i}", 16, 0.75, pitches_5[i - 1]) for i in range(1, 6)],
        },
        "l7_sfx_valve_turn": {
            "subtitle": "subtitles.noclip_backrooms.level7.valve_turn",
            "sounds": [sref(f"valve_turn_{i}", 32, 0.90, pitches_5[i - 1]) for i in range(1, 6)],
        },
        "l7_sfx_safe_open": {
            "subtitle": "subtitles.noclip_backrooms.level7.safe_open",
            "sounds": [sref(f"safe_open_{i}", 16, 0.95, pitches_5[i - 1]) for i in range(1, 6)],
        },
        "l7_sfx_thing_roar": {
            "subtitle": "subtitles.noclip_backrooms.level7.thing_roar",
            "sounds": [sref(f"thing_roar_{i}", 64, 1.00, pitches_6[i - 1]) for i in range(1, 7)],
        },
        "l7_sfx_thing_snap": {
            "subtitle": "subtitles.noclip_backrooms.level7.thing_snap",
            "sounds": [sref(f"thing_snap_{i}", 32, 0.95, pitches_5[i - 1]) for i in range(1, 6)],
        },
        "l7_sfx_phonograph": {
            "subtitle": "subtitles.noclip_backrooms.level7.phonograph",
            "sounds": [sref(f"phonograph_{i}", 20, 0.85, pitches_5[i - 1]) for i in range(1, 6)],
        },
        "l7_sfx_ocean_swell": {
            "subtitle": "subtitles.noclip_backrooms.level7.ocean_swell",
            "sounds": [sref(f"ocean_swell_{i}", 32, 0.90, pitches_5[i - 1]) for i in range(1, 6)],
        },
        "l7_sfx_thing_wake": {
            "subtitle": "subtitles.noclip_backrooms.level7.thing_wake",
            "sounds": [sref(f"thing_wake_{i}", 48, 0.85, pitches_5[i - 1]) for i in range(1, 6)],
        },
        "l7_sfx_mirror_eerie": {
            "subtitle": "subtitles.noclip_backrooms.level7.mirror_eerie",
            "sounds": [sref(f"mirror_eerie_{i}", 48, 0.85, pitches_5[i - 1]) for i in range(1, 6)],
        },
        "l7_sfx_mirror_shatter": {
            "subtitle": "subtitles.noclip_backrooms.level7.mirror_shatter",
            "sounds": [sref(f"mirror_shatter_{i}", 48, 0.95, pitches_5[i - 1]) for i in range(1, 6)],
        },
    }
    update_sounds_json(entries)

    total_kb = sum(s["size"] for s in stats_map.values()) / 1024.0
    print(f"Validated {len(stats_map)} mono 44.1 kHz Ogg Vorbis clips across {len(entries)} events ({total_kb:.1f} KiB)")
    return stats_map


def main() -> None:
    if "--print-credits" in sys.argv:
        build_manifest_and_run(render_audio=False)
        print(format_credits_markdown())
        return
    build_manifest_and_run(render_audio=True)


if __name__ == "__main__":
    main()
