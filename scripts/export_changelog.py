r"""
앱의 버전별 변경점(component/WhatsNew.kt 의 ReleaseNotes + i18n/strings_09_release.txt)을
wuwa-notices 저장소의 changelog.json 으로 내보낸다. 그 저장소의 build.py 가 이 파일로 변경점 페이지와 CHANGELOG.md 를 만든다.

  python scripts/export_changelog.py [wuwa-notices 경로]     (기본 D:\projects\wuwa-notices)

새 버전 변경점을 앱에 적은 뒤 실행 → wuwa-notices 에서 python build.py → 커밋·푸시하면 Vercel 이 사이트를 다시 배포한다.
"""
import json
import os
import re
import sys

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
OUT = sys.argv[1] if len(sys.argv) > 1 else r'D:\projects\wuwa-notices'
KT = os.path.join(ROOT, 'app/src/main/java/com/example/wowagoodsproject/component/WhatsNew.kt')
TABLE = os.path.join(ROOT, 'i18n/strings_09_release.txt')
LANGS = ['ko', 'en', 'ja', 'zh']


def load_strings():
    out = {}
    for line in open(TABLE, encoding='utf-8'):
        line = line.rstrip('\n')
        if not line.strip() or line.startswith('#'):
            continue
        cells = [c.strip() for c in line.split('|')]
        if len(cells) < 5:
            continue
        out[cells[0]] = {l: cells[i + 1].replace("\\'", "'").replace('\\n', '\n') for i, l in enumerate(LANGS)}
    return out


def parse_notes():
    src = open(KT, encoding='utf-8').read()
    body = src[src.index('private val notes'):src.index('private const val PREFS')]
    # "3.2" to listOf( ... ) 를 버전마다 자른다
    parts = re.split(r'"(\d+(?:\.\d+)+)"\s+to\s+listOf\(', body)[1:]
    versions = []
    for ver, block in zip(parts[0::2], parts[1::2]):
        sections = []
        for sec in block.split('ReleaseSection(')[1:]:
            keys = re.findall(r'R\.string\.(rn_\w+)', sec)
            if keys:
                sections.append({'title': keys[0], 'items': keys[1:]})
        versions.append({'version': ver, 'sections': sections})
    return versions


def main():
    strings = load_strings()
    versions = parse_notes()
    missing = [k for v in versions for s in v['sections'] for k in [s['title'], *s['items']] if k not in strings]
    if missing:
        sys.exit('문구표에 없는 키: ' + ', '.join(missing))
    data = {
        'versions': [
            {
                'version': v['version'],
                'sections': [
                    {'title': strings[s['title']], 'items': [strings[k] for k in s['items']]}
                    for s in v['sections']
                ],
            }
            for v in versions
        ]
    }
    path = os.path.join(OUT, 'changelog.json')
    with open(path, 'w', encoding='utf-8', newline='\n') as f:
        json.dump(data, f, ensure_ascii=False, indent=1)
        f.write('\n')
    print(f'{len(versions)}개 버전 → {path}')


if __name__ == '__main__':
    main()
