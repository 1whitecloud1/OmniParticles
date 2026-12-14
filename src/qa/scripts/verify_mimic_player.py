"""Read only a disposable native-QA player file; no player names or UUIDs are printed."""
import argparse
import gzip
import io
import re
import struct
from pathlib import Path


class Nbt:
    def __init__(self, data):
        self.data = io.BytesIO(data)

    def number(self, fmt):
        n = struct.calcsize(">" + fmt)
        return struct.unpack(">" + fmt, self.data.read(n))[0]

    def string(self):
        n = self.number("H")
        return self.data.read(n).decode("utf-8", "replace")

    def value(self, kind):
        if 1 <= kind <= 6:
            return self.number(("b", "h", "i", "q", "f", "d")[kind - 1])
        if kind == 8:
            return self.string()
        if kind == 9:
            element = self.number("B")
            count = self.number("i")
            return [self.value(element) for _ in range(count)]
        if kind == 10:
            fields = {}
            while True:
                inner = self.number("B")
                if inner == 0:
                    return fields
                name = self.string()
                fields[name] = self.value(inner)
        if kind in (7, 11, 12):
            n = self.number("i")
            return self.data.read(n * {7: 1, 11: 4, 12: 8}[kind])
        raise ValueError("Unknown NBT tag " + str(kind))

    def read(self):
        assert self.number("B") == 10
        self.string()
        return self.value(10)


def inspect(world):
    if not re.fullmatch(r"omni-native-[0-9]+", world):
        raise ValueError("Only a disposable omni-native test world may be inspected")
    folder = Path("run", "omni-qa", "saves", world, "playerdata")
    players = list(folder.glob("*.dat"))
    if len(players) != 1:
        raise ValueError("Expected exactly one player file in isolated world")
    raw = Nbt(gzip.decompress(players[0].read_bytes())).read().get("ForgeData", {}).get("omniparticles:mimic_v1", {})
    catalog = raw.get("Catalog", [])
    stores = raw.get("Stores", {})
    door = any(row.get("Lower", {}).get("Name") == "minecraft:oak_door"
               and row.get("Upper", {}).get("Name") == "minecraft:oak_door" for row in catalog)
    sheep = any(row.get("Type") == "minecraft:sheep" and row.get("Wool") == 11 for row in catalog)
    chest = any(row.get("id") == "minecraft:lime_concrete" and row.get("Count") == 1
                for row in stores.get("chest", {}).get("Items", []))
    smoker = any(row.get("id") == "minecraft:cooked_chicken" and row.get("Count") == 1
                 and row.get("Slot") == 2 for row in stores.get("smoker", {}).get("Items", []))
    print(f"OMNI_P3_DISK count={len(catalog)} door={door} sheep={sheep} chest={chest} smoker={smoker}")
    return door and sheep and chest and smoker


if __name__ == "__main__":
    parser = argparse.ArgumentParser()
    parser.add_argument("world")
    args = parser.parse_args()
    raise SystemExit(0 if inspect(args.world) else 1)
