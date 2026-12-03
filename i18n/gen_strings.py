r"""
화면 문구 원본표(i18n/strings*.txt)에서 앱 strings.xml 4개(와 웹 문구 JSON)를 만든다.

원본표 한 줄: 키 | 한국어 | English | 日本語 | 简体中文
 - '#' 로 시작하는 줄과 빈 줄은 건너뛴다.
 - 줄바꿈은 \n 으로 적는다. 칸 안에 '|' 는 쓰지 않는다.
 - 인자는 %1$s, %2$d 처럼 번호를 붙여 적는다. 인자가 있는 문구에서 글자 % 는 %% 로 적는다.

values/ 는 영어(기기 언어가 넷 밖이면 영어)이고 values-en/ 에도 같은 것을 둔다. values-ko / values-ja / values-zh-rCN.
웹도 같은 표를 쓴다: 웹 저장소(D:\projects\wuwa-goods-web, 또는 환경변수 WEB_DIR)가 있으면
src/i18n/strings.json 을 함께 만든다. strings_web*.txt 는 웹에만 쓰는 문구라 앱 strings.xml 에는 넣지 않는다.

실행: python i18n/gen_strings.py   (WuwaGoods 폴더에서)
"""
import glob
import json
import os
import re
import sys

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
RES = os.path.join(ROOT, "app", "src", "main", "res")
LANGS = [("ko", "values-ko"), ("en", "values"), ("ja", "values-ja"), ("zh", "values-zh-rCN")]
ARG = re.compile(r"%\d+\$[sdf]")
BS = "\\"


def esc(text: str) -> str:
    t = text.replace(BS + "'", "'")  # 표에 \' 로 적어도 같게
    t = t.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
    t = t.replace(BS + "n", "\u0000")  # 줄바꿈 표시는 지켜 두고
    t = t.replace(BS, BS + BS).replace("'", BS + "'").replace('"', BS + '"')
    t = t.replace("\u0000", BS + "n")
    if t.startswith("@") or t.startswith("?"):
        t = BS + t
    return t


def plain(text: str) -> str:
    """웹용: 표기 그대로(줄바꿈 표시는 실제 줄바꿈으로)."""
    return text.replace(BS + "'", "'").replace(BS + "n", "\n")


def main() -> int:
    rows = {}
    order = []
    web_only = set()
    errors = []
    for path in sorted(glob.glob(os.path.join(ROOT, "i18n", "strings*.txt"))):
        is_web = os.path.basename(path).startswith("strings_web")
        with open(path, encoding="utf-8") as f:
            for n, line in enumerate(f, 1):
                line = line.rstrip("\n")
                if not line.strip() or line.lstrip().startswith("#"):
                    continue
                cols = [c.strip() for c in line.split("|")]
                if len(cols) != 5:
                    errors.append(f"{os.path.basename(path)}:{n}: 칸이 {len(cols)}개 — {line[:60]}")
                    continue
                key = cols[0]
                if not re.fullmatch(r"[a-z][a-z0-9_]*", key):
                    errors.append(f"{os.path.basename(path)}:{n}: 키 형식 — {key}")
                    continue
                if key in rows:
                    if rows[key] != cols[1:]:
                        errors.append(f"{os.path.basename(path)}:{n}: 키 중복(내용 다름) — {key}")
                    continue
                args = [sorted(set(ARG.findall(c))) for c in cols[1:]]
                if any(a != args[0] for a in args):
                    errors.append(f"{os.path.basename(path)}:{n}: 언어마다 인자가 다름 — {key}")
                rows[key] = cols[1:]
                order.append(key)
                if is_web:
                    web_only.add(key)
    if errors:
        print("\n".join(errors))
        return 1
    for i, (lang, folder) in enumerate(LANGS):
        out = ['<?xml version="1.0" encoding="utf-8"?>',
               "<!-- i18n/gen_strings.py 가 i18n/strings*.txt 에서 만든 파일. 직접 고치지 말 것. -->",
               "<resources>"]
        if folder == "values":
            out.append('    <string name="app_name" translatable="false">WuwaGoods</string>')
        for key in order:
            if key in web_only:
                continue
            text = rows[key][i]
            attr = ""
            if "%" in text and not ARG.search(text):
                attr = ' formatted="false"'
            out.append(f'    <string name="{key}"{attr}>{esc(text)}</string>')
        out.append("</resources>")
        # 영어는 values/(기본)와 values-en/ 둘 다 쓴다. 앱이 영어를 입혔을 때 영어 전용 폴더가 없으면
        # 기기 언어로 넘어가는 롬이 있다(레노버 중국 내수 롬은 중국어가 나왔다).
        for target in ([folder, "values-en"] if folder == "values" else [folder]):
            lines = out if target == folder else [l for l in out if 'name="app_name"' not in l]
            os.makedirs(os.path.join(RES, target), exist_ok=True)
            with open(os.path.join(RES, target, "strings.xml"), "w", encoding="utf-8", newline="\n") as f:
                f.write("\n".join(lines) + "\n")
    print(f"{len(order) - len(web_only)}개 문구 → strings.xml 4개")

    # 앱이 직접 읽는 문구표(assets/i18n/strings_<lang>.json). 일부 롬(레노버 중국 내수판)은 앱이 입힌 언어를
    # 무시하고 기기 언어 문구를 꺼내 줘서, tr() 은 운영체제 대신 이 표에서 고른 언어 문구를 찾는다.
    assets = os.path.join(ROOT, "app", "src", "main", "assets", "i18n")
    os.makedirs(assets, exist_ok=True)
    for i, (lang, _) in enumerate(LANGS):
        table = {k: plain(rows[k][i]) for k in order if k not in web_only}
        with open(os.path.join(assets, f"strings_{lang}.json"), "w", encoding="utf-8", newline="\n") as f:
            json.dump(table, f, ensure_ascii=False, indent=0, sort_keys=True)
    print(f"{len(order) - len(web_only)}개 문구 → assets/i18n/strings_*.json 4개")

    web_dir = os.environ.get("WEB_DIR", r"D:\projects\wuwa-goods-web")
    if os.path.isdir(os.path.join(web_dir, "src")):
        data = {lang: {k: plain(rows[k][i]) for k in order} for i, (lang, _) in enumerate(LANGS)}
        os.makedirs(os.path.join(web_dir, "src", "i18n"), exist_ok=True)
        with open(os.path.join(web_dir, "src", "i18n", "strings.json"), "w", encoding="utf-8", newline="\n") as f:
            json.dump(data, f, ensure_ascii=False, indent=0, sort_keys=True)
        print(f"{len(order)}개 문구 → 웹 src/i18n/strings.json")
    return 0


if __name__ == "__main__":
    sys.exit(main())
