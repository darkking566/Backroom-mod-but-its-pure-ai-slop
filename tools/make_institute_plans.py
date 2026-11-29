"""The floor plans of the M.E.G. institute in the Frontrooms (docs/1-遊戲玩法/README.md, "研究所改版"), drawn
with rectangles and written out as InstitutePlans.java (one string a row, one character a block column). The building
itself (walls, windows, stairs, the atrium, the facade) is made from these by frontrooms/InstituteLayout.java.

The look follows the research facility at the end of the film (A24's Backrooms, 2026): white walls over a mustard
wainscot, dark observation windows, a hospital wing with mint walls; around it a grand atrium three floors high.

Legend (also in InstituteLayout):
  E outside wall   # inside wall   . floor   , work area (players may build)   ; floor of a dark room (no lights)
  + floor of the medical wing (mint walls)   _ atrium floor (open up to the skylight)   ' ' the atrium's void (upper floors)
  c the specimen chamber   v railing   s stairs (see InstituteLayout.FLIGHTS)   P pillar   w glass   W observation window
  o doorway in glass   g main gate   1 3 5 blast doors   a arrivals   k y u n q people   B S C M Q counters   L lockers
  r weapon lockers   b f bed head and foot   D B1 pads   d lobby pad   h hatch   l ladder   H shelves   F files
  T K V A R X N Y U Z workstations (V the workshop bench)

Run: python tools/make_institute_plans.py   (prints the plans; --write also writes the Java file)
"""
import sys
from pathlib import Path

W, D, MX, MZ = 96, 72, -48, -36
JAVA = Path(__file__).resolve().parent.parent / "src/main/java/dev/noclip/backrooms/frontrooms/InstitutePlans.java"


def new(ch="#"):
    return [[ch] * W for _ in range(D)]


def rect(p, x0, z0, x1, z1, ch):
    for z in range(z0, z1 + 1):
        for x in range(x0, x1 + 1):
            p[z - MZ][x - MX] = ch


def put(p, x, z, ch):
    p[z - MZ][x - MX] = ch


def get(p, x, z):
    return p[z - MZ][x - MX]


def outline(p, x0, z0, x1, z1, ch):
    for x in range(x0, x1 + 1):
        put(p, x, z0, ch)
        put(p, x, z1, ch)
    for z in range(z0, z1 + 1):
        put(p, x0, z, ch)
        put(p, x1, z, ch)


def outside(p):
    outline(p, MX, MZ, MX + W - 1, MZ + D - 1, "E")


# Ground floor ----------------------------------------------------------------------------------------------------------

def ground():
    p = new()
    outside(p)
    # The atrium hall: a ring of terrazzo around the atrium, the specimen chamber in the middle.
    rect(p, -24, -24, 23, 23, ".")
    rect(p, -12, -12, 11, 11, "_")
    rect(p, -4, -4, 3, 3, "c")
    for x, z in ((-18, -18), (17, -18), (-18, 17), (17, 17)):
        put(p, x, z, "P")
    # Pillars framing the two-storey hall south of the atrium (InstituteLayout.hall).
    for x in (-13, 12):
        for z in (13, 21):
            put(p, x, z, "P")
    # Reception: the commander behind a long desk, facing the way in.
    rect(p, -4, 15, 3, 15, "C")
    put(p, 0, 14, "k")
    # The buyer's and the supplier's windows on either side of the atrium.
    rect(p, -19, -4, -19, 3, "B")
    put(p, -20, 0, "y")
    rect(p, 18, -4, 18, 3, "S")
    put(p, 19, 0, "u")
    # The pad back to Level 0.
    rect(p, -9, 19, -8, 20, "d")
    # Stairs up on both sides (InstituteLayout.FLIGHTS): the first flight rises north from z 10 to z 5.
    rect(p, -24, 5, -22, 10, "s")
    rect(p, 21, 5, 23, 10, "s")
    # The entrance hall and the main gate.
    rect(p, -10, 24, 9, 34, ".")
    rect(p, -3, 35, 2, 35, "g")

    # West wing ------------------------------------------------------------------------------------------------
    rect(p, -47, -2, -25, 1, ".")                      # corridor into the atrium hall
    rect(p, -47, -35, -26, -15, ",")                   # the work area
    for i, ch in enumerate("TKVAR"):
        put(p, -45 + 3 * i, -35, ch)
    rect(p, -25, -20, -25, -17, ".")                   # its door onto the atrium hall
    # Dormitories off the corridor: glass fronts, two beds each.
    for x0, x1 in ((-47, -43), (-41, -37), (-35, -31), (-29, -26)):
        rect(p, x0, -13, x1, -4, ".")
        for x in range(x0, x1 + 1):
            put(p, x, -3, "w")
        put(p, x0 + 2, -3, "o")
        for bx in (x0 + 1, x0 + 3):
            if bx <= x1:
                put(p, bx, -13, "b")
                put(p, bx, -12, "f")
    # The locker room, south of the corridor.
    rect(p, -47, 3, -26, 12, ".")
    rect(p, -36, 2, -35, 2, ".")
    for z in range(4, 12):
        put(p, -47, z, "L")
    for x in range(-46, -38):
        put(p, x, 12, "L")
    put(p, -47, 12, "L")
    # The receiving room (where people arrive, as in the film: white over mustard, a one-way window) and the dark
    # observation room behind its glass.
    rect(p, -40, 14, -26, 33, ".")
    rect(p, -47, 14, -42, 33, ";")
    for z in range(15, 33):
        put(p, -41, z, "W")
    put(p, -33, 24, "a")
    put(p, -30, 13, ".")                               # door to the locker room
    rect(p, -25, 28, -25, 29, ".")                     # door to the waiting room
    # The waiting room between the receiving room and the entrance hall.
    rect(p, -24, 25, -12, 34, ".")
    rect(p, -11, 27, -11, 30, ".")

    # East wing ------------------------------------------------------------------------------------------------
    rect(p, 24, -2, 46, 1, ".")
    # The medical wing (one quota): mint walls, the medic's counter, beds in glass bays.
    rect(p, 25, 3, 46, 34, "+")
    rect(p, 34, 2, 35, 2, "1")
    rect(p, 31, 7, 38, 7, "M")
    put(p, 35, 8, "n")
    for x in (29, 33, 37, 41):
        for z in range(28, 34):
            put(p, x, z, "w")
    for x in (27, 31, 35, 39, 43):
        put(p, x, 33, "b")
        put(p, x, 32, "f")
    put(p, 46, 4, "A")
    put(p, 46, 5, "Y")
    put(p, 30, 18, "P")
    put(p, 40, 18, "P")
    # The staff lounge south of the atrium hall, off the entrance hall.
    rect(p, 11, 25, 23, 34, ".")
    rect(p, 10, 27, 10, 30, ".")
    # The armoury and workshop (three quotas).
    rect(p, 25, -35, 46, -4, ".")
    rect(p, 25, -35, 46, -22, ",")
    for i, ch in enumerate("XNVK"):
        put(p, 28 + 4 * i, -35, ch)
    rect(p, 34, -3, 35, -3, "3")
    rect(p, 31, -8, 38, -8, "Q")
    put(p, 35, -9, "q")
    for z in range(-20, -9):
        put(p, 46, z, "r")

    # North: the deep wing (five quotas) and the stairs down to B1 ----------------------------------------------
    rect(p, -24, -35, 23, -26, ".")
    rect(p, 6, -25, 7, -25, "5")
    rect(p, -9, -30, 0, -27, "s")
    for x in range(-9, 1):
        put(p, x, -31, "v")
        put(p, x, -26, "v")
    for z in range(-31, -25):
        put(p, -10, z, "v")
    return p


# B1 and B2 -------------------------------------------------------------------------------------------------------------

def b1():
    p = new()
    # The transport hall, under the north half of the building; the stairs come down from the east.
    rect(p, -22, -34, 21, 8, ".")
    rect(p, -9, -30, 0, -27, "s")
    for x0 in (-11, -1, 9):
        rect(p, x0, -8, x0 + 1, -7, "D")
    for x, z in ((-16, -20), (15, -20), (-16, 2), (15, 2)):
        put(p, x, z, "P")
    put(p, -22, -20, "U")
    put(p, -22, -16, "Z")
    # The containment cells behind their observation windows (M.E.G.'s secret: empty for now).
    for x in range(-22, 22):
        put(p, x, 9, "W")
    for x0 in range(-22, 20, 7):
        rect(p, x0, 10, min(x0 + 5, 21), 17, ";")
    # The alcove of the hatch down to B2.
    rect(p, 22, -6, 28, 0, ".")
    put(p, 27, -3, "h")
    return p


def b2():
    p = new()
    rect(p, 18, -14, 36, 6, ";")
    put(p, 27, -3, "l")
    put(p, 27, -4, "#")
    for x in range(19, 36, 2):
        put(p, x, -14, "H")
    for x, z in ((21, -8), (25, -8), (31, -8), (21, 2), (25, 2), (33, 3)):
        put(p, x, z, "F")
    return p


# Upper floors ----------------------------------------------------------------------------------------------------------

def upper(level):
    """Floors 2 and 3: balconies round the atrium; offices, labs and a control room in the wings."""
    p = new()
    outside(p)
    rect(p, -24, -24, 23, 23, ".")
    outline(p, -13, -13, 12, 12, "v")
    rect(p, -12, -12, 11, 11, " ")
    for x, z in ((-18, -18), (17, -18), (-18, 17), (17, 17)):
        put(p, x, z, "P")
    if level == 2:
        # No floor over the hall south of the atrium: railed on three sides, open to the atrium.
        outline(p, -13, 13, 12, 22, "v")
        rect(p, -12, 12, 11, 21, " ")
        for x in (-13, 12):
            for z in (13, 21):
                put(p, x, z, "P")
        # The first flight arrives here at z 5; its opening is fenced on the open sides.
        for x0 in (-24, 21):
            rect(p, x0, 6, x0 + 2, 10, "s")
            rail = x0 + 3 if x0 < 0 else x0 - 1
            for z in range(6, 12):
                put(p, rail, z, "v")
            for x in range(x0, x0 + 3):
                put(p, x, 11, "v")
            # The second flight rises north from z -1 to z -6.
            rect(p, x0, -6, x0 + 2, -1, "s")
    else:
        for x0 in (-24, 21):
            rect(p, x0, -5, x0 + 2, -1, "s")
            rail = x0 + 3 if x0 < 0 else x0 - 1
            for z in range(-5, 1):
                put(p, rail, z, "v")
            for x in range(x0, x0 + 3):
                put(p, x, 0, "v")
    # The wings: a corridor down the middle, rooms with glass fronts either side.
    for sign in (-1, 1):
        x_in, x_out = (-26, -47) if sign < 0 else (25, 46)
        lo, hi = min(x_in, x_out), max(x_in, x_out)
        rect(p, lo, -2, hi, 1, ".")
        wall = -25 if sign < 0 else 24
        rect(p, wall, -1, wall, 0, ".")
        split = -37 if sign < 0 else 36
        for z0, z1, front in ((-35, -4, -3), (3, 34, 2)):
            dark = level == 3 and z0 > 0
            rect(p, lo, z0, hi, z1, ";" if dark else ".")
            for z in range(z0, z1 + 1):
                put(p, split, z, "#")
            for x in range(lo, hi + 1):
                put(p, x, front, "W" if dark else "w")
            for x in (lo + 4, hi - 4):
                put(p, x, front, "o")
        if level == 2:
            for x in range(lo, hi + 1):
                put(p, x, 18, "#")
            put(p, lo + 5, 18, ".")
            put(p, hi - 5, 18, ".")
    # North: the control room; south: the conference rooms over the entrance hall.
    rect(p, -24, -35, 23, -26, ".")
    rect(p, -1, -25, 0, -25, ".")
    rect(p, -24, 25, 23, 34, ".")
    rect(p, -1, 24, 0, 24, ".")
    for x in range(-24, 24):
        put(p, x, 29 if level == 2 else 30, "w")
    for x in (-16, -1, 0, 15):
        put(p, x, 29 if level == 2 else 30, "o")
    if level == 2:
        # No floor over the entrance hall either: a bridge (z 22..24) stays between the two halls, railed on both
        # sides; the conference rooms are cut back to glass walls beside the void, with their own doors off the bridge.
        rect(p, -10, 25, 9, 34, " ")
        rect(p, -11, 24, 10, 24, "v")
        rect(p, -11, 25, -11, 34, "w")
        rect(p, 10, 25, 10, 34, "w")
        for x in (-18, -17, 15, 16):
            put(p, x, 24, ".")
    return p


PLANS = {"B2": b2(), "B1": b1(), "F1": ground(), "F2": upper(2), "F3": upper(3)}
FLOOR_INDEX = {"B2": 0, "B1": 1, "F1": 2, "F2": 3, "F3": 4}

# Furnishing ------------------------------------------------------------------------------------------------------------
# The institute's objects (tools/film/institute_list.py): where each stands, which way its front looks (S W N E, the
# Minecraft way: a multi-block prop grows to its right and backwards from the master block). Walls take wall props.

sys.path.insert(0, str(Path(__file__).resolve().parent / "film"))
from institute_list import LIGHT as PROP_LIGHT, PROPS as PROP_LIST  # noqa: E402

SIZES = {pid: (size, mount) for pid, size, mount, *_ in PROP_LIST}
STEP = {"S": (0, 1), "W": (-1, 0), "N": (0, -1), "E": (1, 0)}
RIGHT = {"S": "W", "W": "N", "N": "E", "E": "S"}
BACK = {"S": "N", "W": "E", "N": "S", "E": "W"}
FLOOR_CHARS = ".+;_,"
PLACES = []


def cells(pid, x, z, facing):
    (w, h, d), mount = SIZES[pid]
    if mount != "multi":
        return [(x, z)]
    rx, rz = STEP[RIGHT[facing]]
    bx, bz = STEP[BACK[facing]]
    return [(x + i * rx + j * bx, z + i * rz + j * bz) for i in range(w) for j in range(d)]


def place(floor, pid, x, z, facing):
    plan = PLANS[floor]
    for cx, cz in cells(pid, x, z, facing):
        ch = get(plan, cx, cz)
        if ch not in FLOOR_CHARS:
            raise SystemExit(f"{pid} at {floor} {x},{z} {facing} lands on {ch!r} at {cx},{cz}")
        for other in PLACES:
            if other[0] == floor and (cx, cz) in cells(other[1], other[2], other[3], other[4]):
                raise SystemExit(f"{pid} at {floor} {x},{z} overlaps {other}")
    if SIZES[pid][1] == "wall":
        bx, bz = STEP[BACK[facing]]
        behind = get(plan, x + bx, z + bz)
        if behind not in "#EW":
            raise SystemExit(f"{pid} at {floor} {x},{z} hangs on {behind!r}")
    PLACES.append((floor, pid, x, z, facing))


def desk_with_chair(floor, x, z, facing="S"):
    place(floor, "inst_office_desk", x, z, facing)
    fx, fz = STEP[facing]
    place(floor, "inst_stacking_chair", x + fx, z + fz, BACK[facing])


def furnish():
    # The receiving room: the interview table, the gurney, the X-ray viewer, a wheelchair, something wrapped in plastic.
    place("F1", "inst_interview_table", -34, 20, "S")
    place("F1", "inst_stacking_chair", -34, 19, "S")
    place("F1", "inst_stacking_chair", -35, 21, "N")
    place("F1", "inst_gurney", -28, 15, "S")
    place("F1", "inst_iv_stand", -29, 14, "S")
    place("F1", "inst_wrapped_equipment", -27, 33, "N")
    place("F1", "inst_xray_viewer", -32, 33, "N")
    place("F1", "inst_wheelchair", -38, 30, "E")
    place("F1", "inst_file_cabinet", -40, 14, "E")
    # Behind the one-way glass: consoles watching the room, tape drives, files.
    for z in (19, 25):
        place("F1", "inst_monitor_console", -43, z, "E")
        place("F1", "inst_stacking_chair", -44, z, "E")
        place("F1", "inst_stacking_chair", -44, z + 1, "E")
    for z in (15, 16, 30, 31, 32):
        place("F1", "inst_tape_drive" if z < 20 else "inst_file_cabinet", -47, z, "E")
    # The waiting room.
    for x in (-22, -17):
        place("F1", "inst_waiting_chairs", x, 25, "S")
    for x in (-24, -19):
        place("F1", "inst_waiting_chairs", x, 34, "N")
    place("F1", "inst_water_fountain", -13, 25, "S")
    # The locker room: decontamination showers and the suits.
    place("F1", "inst_decon_shower", -26, 5, "W")
    place("F1", "inst_decon_shower", -26, 8, "W")
    place("F1", "inst_hazmat_rack", -34, 12, "N")
    # The atrium hall: the commander's desk, seats facing the specimen, files behind the counters.
    place("F1", "inst_office_desk", 1, 12, "S")
    place("F1", "inst_waiting_chairs", -8, 7, "N")
    place("F1", "inst_waiting_chairs", 6, 7, "N")
    for z in (-3, -2):
        place("F1", "inst_file_cabinet", -24, z, "E")
        place("F1", "inst_file_cabinet", 23, z, "W")
    # The medical wing: IV stands by the beds, wheelchairs, a gurney, the viewer, files, a row of seats.
    for x in (28, 32, 36, 40, 44):
        place("F1", "inst_iv_stand", x, 33, "N")
    place("F1", "inst_wheelchair", 26, 10, "E")
    place("F1", "inst_wheelchair", 26, 12, "E")
    place("F1", "inst_gurney", 44, 13, "W")
    place("F1", "inst_xray_viewer", 46, 22, "W")
    place("F1", "inst_file_cabinet", 37, 10, "N")
    place("F1", "inst_file_cabinet", 38, 10, "N")
    place("F1", "inst_waiting_chairs", 25, 14, "E")
    # The armoury: suits, files, a desk.
    place("F1", "inst_hazmat_rack", 26, -20, "E")
    place("F1", "inst_file_cabinet", 25, -12, "E")
    place("F1", "inst_file_cabinet", 25, -11, "E")
    desk_with_chair("F1", 28, -6, "S")
    # The staff lounge.
    place("F1", "inst_interview_table", 16, 30, "S")
    place("F1", "inst_stacking_chair", 16, 29, "S")
    place("F1", "inst_stacking_chair", 15, 31, "N")
    place("F1", "inst_waiting_chairs", 23, 32, "W")
    place("F1", "inst_water_fountain", 12, 25, "S")
    # The deep wing: the operations room, consoles along the north wall, tape drives along the sides.
    for x in (-22, -18, -14, 12, 16, 20):
        place("F1", "inst_monitor_console", x, -35, "S")
        place("F1", "inst_stacking_chair", x, -34, "N")
    for z in (-32, -31, -30, -29):
        place("F1", "inst_tape_drive", -24, z, "E")
        place("F1", "inst_tape_drive", 23, z, "W")

    # B1: the deployment gate in the middle of the hall, tape drives, a console; specimens in three of the cells.
    place("B1", "inst_deployment_gate", 1, -20, "S")
    for x in range(12, 21):
        place("B1", "inst_tape_drive", x, -34, "S")
    place("B1", "inst_monitor_console", -18, -5, "E")
    place("B1", "inst_stacking_chair", -19, -5, "E")
    for x in (-20, -6, 8):
        place("B1", "inst_specimen_tank", x, 15, "N")
    # B2: the archive's cabinets.
    for z in (-6, -5, -4):
        place("B2", "inst_file_cabinet", 19, z, "E")
        place("B2", "inst_file_cabinet", 35, z, "W")

    # The floors above: labs, offices, a control room, conference tables; on the third floor the dark rooms keep tanks.
    for level in ("F2", "F3"):
        for x0, x1 in ((-47, -38), (-36, -26), (25, 35), (37, 46)):
            # North rooms.
            if level == "F2" and x0 < 0:
                for z in (-30, -22, -14):
                    place(level, "inst_lab_bench", x0 + 3, z, "S")
                    place(level, "inst_lab_bench", x0 + 7, z, "S") if x1 - x0 >= 9 else None
                place(level, "inst_specimen_tank", x0 + 1, -35, "S")
                place(level, "inst_specimen_tank", x1 - 1, -35, "S")
            else:
                for z in (-31, -22, -13):
                    desk_with_chair(level, x0 + 3, z, "S")
                    desk_with_chair(level, x0 + 7, z, "S") if x1 - x0 >= 9 else None
                place(level, "inst_file_cabinet", x0, -35, "S")
                place(level, "inst_file_cabinet", x1, -35, "S")
            # South rooms.
            if level == "F3":
                for z in (8, 18, 28):
                    for x in range(x0 + 2, x1, 4):
                        place(level, "inst_specimen_tank", x, z, "N")
            else:
                for z in (6, 12, 24):
                    desk_with_chair(level, x0 + 3, z, "S")
                    desk_with_chair(level, x0 + 7, z, "S") if x1 - x0 >= 9 else None
        # North: the control room; south: conference tables.
        for x in (-22, -16, -10, 10, 16, 22):
            place(level, "inst_monitor_console", x, -35, "S")
            place(level, "inst_stacking_chair", x, -34, "N")
        # (The second floor has no floor in the middle: the entrance hall rises through it.)
        for x in (-20, 18) if level == "F2" else (-20, -8, 6, 18):
            z = 32
            place(level, "inst_interview_table", x, z, "S")
            place(level, "inst_stacking_chair", x, z - 1, "S")
            place(level, "inst_stacking_chair", x - 1, z + 1, "N")


def lived_in():
    """The second round (2026-11-29): beds screened off, racks, crates, boxes, whiteboards, coffee, so rooms look used.
    Facing S grows toward -x, N toward +x, E toward +z, W toward -z."""
    def each(floor, pid, facing, *spots):
        for x, z in spots:
            place(floor, pid, x, z, facing)

    # Dormitories: a cabinet, a chair, somebody's boxes.
    for x0 in (-47, -41, -35, -29):
        each("F1", "inst_box_stack", "N", (x0, -4))
        each("F1", "inst_file_cabinet", "E", (x0, -8))
        each("F1", "inst_stacking_chair", "W", (x0 + 1, -8))
    # The locker room's benches.
    each("F1", "inst_waiting_chairs", "N", (-44, 7), (-37, 7))
    each("F1", "inst_box_stack", "N", (-28, 12), (-27, 12))
    # The receiving room: screens, a whiteboard under the one-way glass's end, boxed samples.
    each("F1", "inst_privacy_screen", "E", (-28, 19), (-37, 16))
    each("F1", "inst_box_stack", "N", (-40, 33), (-39, 33), (-26, 33))
    # The staff lounge: coffee, a second table, seats, a board.
    each("F1", "inst_coffee_station", "S", (21, 25))
    each("F1", "inst_interview_table", "S", (21, 30))
    each("F1", "inst_stacking_chair", "S", (21, 29))
    each("F1", "inst_stacking_chair", "N", (20, 31))
    each("F1", "inst_waiting_chairs", "E", (11, 31))
    each("F1", "inst_whiteboard", "N", (13, 34))
    # The medical wing: screened gurneys with drips, a whiteboard, seats by the door, supplies.
    each("F1", "inst_privacy_screen", "S", (30, 23), (38, 23), (44, 23))
    each("F1", "inst_gurney", "S", (28, 21), (36, 21), (42, 21))
    each("F1", "inst_iv_stand", "S", (29, 20), (37, 20), (43, 20))
    each("F1", "inst_privacy_screen", "E", (32, 19), (40, 19))
    each("F1", "inst_whiteboard", "E", (25, 24))
    each("F1", "inst_waiting_chairs", "S", (45, 3))
    each("F1", "inst_file_cabinet", "W", (46, 8), (46, 9))
    each("F1", "inst_box_stack", "N", (46, 34), (25, 34))
    # The armoury: two rows of racks back to back, ammunition, boxes.
    each("F1", "inst_weapon_rack", "N", (29, -18), (35, -18), (41, -18))
    each("F1", "inst_weapon_rack", "S", (30, -17), (36, -17), (42, -17))
    each("F1", "inst_ammo_crates", "N", (26, -4), (42, -4), (26, -21), (39, -21))
    each("F1", "inst_box_stack", "N", (46, -4), (46, -5), (25, -21))
    # The workshop (players build here: only along the walls).
    each("F1", "inst_ammo_crates", "E", (-47, -22))
    each("F1", "inst_box_stack", "N", (-47, -15), (-46, -15), (-26, -35))
    # The operations room: boards and briefing tables either side of the stairs.
    for x in (-18, 14):
        each("F1", "inst_whiteboard", "N", (x, -26))
        each("F1", "inst_interview_table", "N", (x, -30))
        each("F1", "inst_stacking_chair", "S", (x, -31), (x + 1, -31))
        each("F1", "inst_stacking_chair", "N", (x, -29), (x + 1, -29))
    each("F1", "inst_box_stack", "N", (-24, -26), (23, -26))
    # B1: freight by the walls.
    each("B1", "inst_ammo_crates", "E", (-22, -31), (-22, 4))
    each("B1", "inst_ammo_crates", "W", (21, -26), (21, 5))
    each("B1", "inst_box_stack", "N", (-22, -34), (-21, -34), (-22, 7), (21, 7))
    # Containment: what is left in the cells, and the desk watching them.
    each("B1", "inst_gurney", "N", (-14, 15), (14, 15))
    each("B1", "inst_iv_stand", "N", (-12, 14), (16, 14))
    each("B1", "inst_wrapped_equipment", "N", (-4, 16), (17, 16))
    each("B1", "inst_privacy_screen", "N", (1, 13))
    each("B1", "inst_office_desk", "S", (-3, 5))
    each("B1", "inst_stacking_chair", "N", (-3, 6))
    each("B1", "inst_monitor_console", "N", (5, 7))
    # Upstairs: boards on the dividing walls, boxes in the corners, coffee in the offices.
    for floor in ("F2", "F3"):
        each(floor, "inst_whiteboard", "E", (-36, -27), (-36, -18), (37, -27), (37, -18))
        each(floor, "inst_whiteboard", "W", (-38, -17), (35, -17))
        each(floor, "inst_box_stack", "N", (-47, -4), (-26, -4), (25, -4), (46, -4))
    each("F2", "inst_coffee_station", "S", (-43, 19), (-32, 19), (29, 19), (40, 19))


def halls():
    """The third round (2026-11-29): B1's transport hall and the galleries round the atrium, which were bare floor.
    Facing S grows toward -x, N toward +x, E toward +z, W toward -z."""
    def each(floor, pid, facing, *spots):
        for x, z in spots:
            place(floor, pid, x, z, facing)

    # B1: consoles watching the gate from both sides, freight in islands, a briefing corner by the pads, suits ready.
    for z in (-22, -18):
        each("B1", "inst_monitor_console", "E", (-6, z))
        each("B1", "inst_monitor_console", "W", (7, z + 1))
        each("B1", "inst_stacking_chair", "W", (-5, z))
        each("B1", "inst_stacking_chair", "E", (6, z))
    for x, z in ((-15, -27), (11, -27), (-15, -14), (11, -14)):
        each("B1", "inst_ammo_crates", "N", (x, z), (x + 3, z + 2))
        each("B1", "inst_box_stack", "N", (x + 2, z), (x + 3, z), (x, z + 2), (x + 1, z + 1))
        each("B1", "inst_wrapped_equipment", "N", (x + 4, z + 1))
    each("B1", "inst_interview_table", "N", (-17, -3), (14, -3))
    each("B1", "inst_stacking_chair", "S", (-17, -4), (-16, -4), (14, -4), (15, -4))
    each("B1", "inst_stacking_chair", "N", (-17, -2), (-16, -2), (14, -2), (15, -2))
    each("B1", "inst_hazmat_rack", "N", (-7, -2), (4, -2))
    each("B1", "inst_waiting_chairs", "S", (-4, -13), (6, -13))
    each("B1", "inst_tape_drive", "E", *[(-22, z) for z in range(-14, -8)])
    each("B1", "inst_tape_drive", "W", *[(21, z) for z in range(-14, -8)])
    each("B1", "inst_whiteboard", "E", (-22, -19))
    each("B1", "inst_whiteboard", "W", (21, -18))

    # The galleries on the floors above: seats, files and boards along the walls, tables out in the wide parts.
    for floor in ("F2", "F3"):
        each(floor, "inst_waiting_chairs", "E", (-24, -22), (-24, -13), (-24, 14))
        each(floor, "inst_waiting_chairs", "W", (23, -20), (23, -11), (23, 16))
        each(floor, "inst_file_cabinet", "E", (-24, -18), (-24, -17), (-24, 19), (-24, 20))
        each(floor, "inst_file_cabinet", "W", (23, -18), (23, -17), (23, 19), (23, 20))
        each(floor, "inst_water_fountain", "E", (-24, -9))
        each(floor, "inst_water_fountain", "W", (23, -8))
        each(floor, "inst_whiteboard", "S", (-12, -24), (14, -24))
        each(floor, "inst_waiting_chairs", "S", (-5, -24), (9, -24))
        each(floor, "inst_box_stack", "N", (-23, -24), (-22, -24), (22, -24), (21, -24))
        for x in (-19, 18):
            for z in (-3, 5):
                desk_with_chair(floor, x, z, "S")
    # Second floor: meeting tables; third: samples on show.
    for x in (-11, 8):
        each("F2", "inst_interview_table", "N", (x, -19))
        each("F2", "inst_stacking_chair", "S", (x, -20), (x + 1, -20))
        each("F2", "inst_stacking_chair", "N", (x, -18), (x + 1, -18))
        each("F3", "inst_lab_bench", "N", (x, -19), (x, 18))
        each("F3", "inst_stacking_chair", "N", (x, -18), (x, 19))
    each("F3", "inst_specimen_tank", "N", (-5, -19), (5, -19), (-5, 18), (5, 18))
    each("F2", "inst_coffee_station", "S", (20, -24))


def rooms():
    """The fourth round (2026-11-29): the middles of the medical wing, the receiving room, the lounge and the south
    rooms upstairs. Facing S grows toward -x, N toward +x, E toward +z, W toward -z."""
    def each(floor, pid, facing, *spots):
        for x, z in spots:
            place(floor, pid, x, z, facing)

    # The medical wing: a second row of screened beds.
    each("F1", "inst_gurney", "S", (28, 15), (36, 15), (42, 15))
    each("F1", "inst_iv_stand", "S", (29, 14), (37, 14), (43, 14))
    each("F1", "inst_privacy_screen", "S", (30, 17), (38, 17), (44, 17))
    # The receiving room: a second examination bay, a console, suits, files, seats.
    each("F1", "inst_gurney", "S", (-31, 27))
    each("F1", "inst_iv_stand", "S", (-30, 27))
    each("F1", "inst_privacy_screen", "E", (-33, 27))
    each("F1", "inst_wrapped_equipment", "N", (-39, 20), (-39, 27))
    each("F1", "inst_monitor_console", "W", (-26, 24))
    each("F1", "inst_stacking_chair", "E", (-27, 24))
    each("F1", "inst_hazmat_rack", "W", (-26, 30))
    each("F1", "inst_file_cabinet", "W", (-26, 16), (-26, 17))
    each("F1", "inst_waiting_chairs", "N", (-37, 33))
    # The lounge: another table, files, seats, boxes.
    each("F1", "inst_interview_table", "S", (15, 27))
    each("F1", "inst_stacking_chair", "S", (15, 26))
    each("F1", "inst_stacking_chair", "N", (14, 28))
    each("F1", "inst_file_cabinet", "W", (23, 27), (23, 28))
    each("F1", "inst_waiting_chairs", "N", (16, 34))
    each("F1", "inst_box_stack", "N", (11, 25))
    # Second floor, south: another row of desks, files, seats, boxes.
    for x0, x1 in ((-47, -38), (-36, -26), (25, 35), (37, 46)):
        for x in (x0 + 3, x0 + 7):
            desk_with_chair("F2", x, 30, "S")
        each("F2", "inst_file_cabinet", "E", (x0, 21), (x0, 22), (x0, 27), (x0, 28))
        each("F2", "inst_waiting_chairs", "N", (x0 + 3, 34))
        each("F2", "inst_box_stack", "N", (x1, 33), (x1, 34))
        # Third floor, south: work tables between the tanks, consoles at the far wall.
        each("F3", "inst_lab_bench", "N", (x0 + 3, 13), (x0 + 6, 23))
        each("F3", "inst_gurney", "N", (x0 + 7, 12))
        each("F3", "inst_wrapped_equipment", "N", (x0 + 2, 23))
        each("F3", "inst_monitor_console", "N", (x0 + 3, 34))
        each("F3", "inst_stacking_chair", "S", (x0 + 3, 33))


furnish()
lived_in()
halls()
rooms()


def show():
    for name, p in PLANS.items():
        print(name)
        for row in p:
            print("".join(row))
        print()
    print(len(PLACES), "props placed")


def write():
    lines = ["package dev.noclip.backrooms.frontrooms;", "",
             "/** Generated by tools/make_institute_plans.py: change the plans there, not here. */",
             "final class InstitutePlans {"]
    for name, p in PLANS.items():
        lines.append(f"\tstatic final String[] {name} = {{")
        for row in p:
            lines.append('\t\t\t"' + "".join(row) + '",')
        lines.append("\t};")
    lines.append("\t/** The kinds of objects (tools/film/institute_list.py): id, width, height, depth, mount, material, light. */")
    lines.append("\tstatic final String[] PROP_TYPES = {")
    for pid, (w, h, d), mount, material, *_ in PROP_LIST:
        lines.append(f'\t\t\t"{pid} {w} {h} {d} {mount} {material} {PROP_LIGHT.get(pid, 0)}",')
    lines.append("\t};")
    lines.append("\t/** The institute's objects: floor (0 B2 .. 4 the third floor), x, z, which way the front looks (S W N E), id. */")
    lines.append("\tstatic final String[] PROPS = {")
    for floor, pid, x, z, facing in PLACES:
        lines.append(f'\t\t\t"{FLOOR_INDEX[floor]} {x} {z} {facing} {pid}",')
    lines.append("\t};")
    lines += ["", "\tprivate InstitutePlans() {", "\t}", "}", ""]
    JAVA.write_text("\n".join(lines), encoding="utf8")
    print("wrote", JAVA)


if __name__ == "__main__":
    show()
    if "--write" in sys.argv:
        write()
