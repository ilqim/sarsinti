"""
overpass-turbo'dan dışa aktarılan GeoJSON'u uygulamanın varlık dosyasına dönüştürür (Oturum 15).

Sorgu (overpass-turbo.eu, harita Türkiye'nin tamamını görürken):
    [out:json];
    nwr["emergency"="assembly_point"]({{bbox}});
    out center;
Dışa Aktar → GeoJSON → indir, sonra:
    python3 tools/convert_assembly_areas.py export.geojson app/src/main/assets/assembly_areas.json

Türkiye'nin enlem aralığı dışındaki noktalar (Kıbrıs, Bulgaristan) atılır. Veri: © OpenStreetMap katkıcıları, ODbL.
"""
import json
import sys

# Türkiye: en güney Hatay (~35,8), en kuzey Sinop İnceburun (~42,1).
MIN_LAT, MAX_LAT = 35.8, 42.11
MIN_LON, MAX_LON = 25.6, 44.9
NAME_KEYS = ("name:tr", "name", "official_name")


def main(source: str, target: str) -> None:
    with open(source, encoding="utf-8") as f:
        data = json.load(f)
    areas = {}
    for feature in data["features"]:
        geometry = feature.get("geometry") or {}
        if geometry.get("type") != "Point":
            continue
        lon, lat = geometry["coordinates"]
        if not (MIN_LAT <= lat <= MAX_LAT and MIN_LON <= lon <= MAX_LON):
            continue
        props = feature.get("properties", {})
        key = props.get("@id") or feature.get("id")
        name = next((props[k].strip() for k in NAME_KEYS if props.get(k, "").strip()), None)
        areas[key] = {"k": key, "n": name, "a": round(lat, 6), "o": round(lon, 6)}
    result = sorted(areas.values(), key=lambda a: a["k"])
    with open(target, "w", encoding="utf-8") as f:
        f.write('{"timestamp":' + json.dumps(data.get("timestamp")) + ',"areas":[\n')
        f.write(",\n".join(json.dumps(a, ensure_ascii=False, separators=(",", ":")) for a in result))
        f.write("\n]}\n")
    print(f"{len(result)} alan yazıldı → {target}")


if __name__ == "__main__":
    main(sys.argv[1], sys.argv[2])
