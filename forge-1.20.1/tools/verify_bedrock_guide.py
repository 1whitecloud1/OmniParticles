"""Check the entire authored Bedrock book and independent screen declarations; never writes either checkout."""
from __future__ import annotations
from pathlib import Path
import argparse,hashlib,json

def read(path):
    return json.loads(path.read_text(encoding="utf-8-sig"))

def main():
    cmd=argparse.ArgumentParser()
    cmd.add_argument("source",type=Path,help="root of the 2d add-on checkout")
    cmd.add_argument("--java",type=Path,default=Path(__file__).resolve().parents[1])
    args=cmd.parse_args()
    book=next(args.source.glob("behavior_pack_*/customBooks/voxel_morph_guide"))
    rp=next(args.source.glob("resource_pack_*/ui/voxel_morph_entities.json"))
    base=args.java/"src/main/resources/assets/omniparticles"
    target=read(base/"guide/book_zh_cn.json")
    assert target["book"]==read(book/"book.json")
    categories={p.stem:read(p) for p in (book/"category").glob("*.json")}
    entries={p.stem:read(p) for p in (book/"entry").glob("*.json")}
    ids=[c["name"] for c in target["categories"]]
    assert ids==sorted(categories,key=lambda k:categories[k]["sortnum"])
    keys=[];pages=0;colors=set();icons=set();recipes=0
    for c in target["categories"]:
        assert {k:v for k,v in c.items() if k not in ("entries","name")}==categories[c["name"]]
        actual=[e["name"] for e in c["entries"]]
        assert actual==sorted((k for k,e in entries.items() if e["parent"]==c["name"]),key=lambda k:entries[k]["sortnum"])
        icons.add(c["icon"]);keys.extend(actual)
        for e in c["entries"]:
            assert {k:v for k,v in e.items() if k!="name"}==entries[e["name"]]
            icons.add(e["icon"]);pages+=len(e["pages"])
            for pg in e["pages"]:
                recipes+=pg["type"]=="tableRecipePage"
                colors.update(code[0] for code in pg["content"].split("§")[1:] if code)
    assert set(keys)==set(entries) and len(keys)==len(entries)
    assert read(rp)==read(base/"ui/bedrock_entities.json")
    print(f"PASS categories={len(ids)} entries={len(keys)} pages={pages} recipe_pages={recipes} unique_icons={len(icons)} authored_color_codes={sorted(colors)}")
    print("PASS entity_book/entity_cargo JSON equals mounted resource; src-sha256="+hashlib.sha256(rp.read_bytes()).hexdigest())
    print("These are data/layout checks, not native screenshots or engine font comparisons.")

if __name__=="__main__":main()
