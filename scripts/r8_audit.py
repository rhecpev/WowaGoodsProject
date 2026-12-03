"""R8 점검: 릴리스 빌드에서 '클래스는 남았는데 생성자가 지워진' 곳을 찾는다.

라이브러리가 클래스 이름으로 찾아 만드는(리플렉션) 클래스는 R8 이 생성자를 '안 쓰는 코드'로 보고 지울 수 있다.
그러면 빌드는 되지만 실행할 때만 NoSuchMethodException 으로 실패한다(12/03 WorkManager InputMerger).

  python scripts/r8_audit.py            # 릴리스 빌드(bundlePlayRelease / assembleGithubRelease) 하나를 만든 바로 뒤에 실행
읽는 파일: app/build/outputs/r8/usage.txt (지운 코드), app/build/outputs/mapping/release/mapping.txt (남은 클래스)
리플렉션을 쓰는 라이브러리 묶음(WATCH)에서 해당하는 것이 있으면 목록을 보여 주고 1 로 끝난다.
"""
import io
import os
import sys

sys.stdout = io.TextIOWrapper(sys.stdout.buffer, encoding='utf-8')

ROOT = os.path.join(os.path.dirname(os.path.abspath(__file__)), '..', 'app', 'build', 'outputs')
USAGE = os.path.join(ROOT, 'r8', 'usage.txt')
# 빌드가 github/play 로 나뉘어 mapping 은 app/build/outputs/mapping/<빌드>/mapping.txt 에 생긴다.
# usage.txt 는 마지막으로 만든 릴리스 빌드 것이므로 그 빌드의 mapping(가장 최근 것)과 짝을 맞춘다.
import glob
_maps = glob.glob(os.path.join(ROOT, 'mapping', '*', 'mapping.txt'))
MAPPING = max(_maps, key=os.path.getmtime) if _maps else os.path.join(ROOT, 'mapping', 'release', 'mapping.txt')
print('mapping:', os.path.relpath(MAPPING, ROOT))

# 이름으로 클래스를 찾아 만드는 라이브러리(설정·매니페스트·DB 에 클래스 이름이 저장된다)
WATCH = (
    'androidx.work.', 'androidx.room.', 'androidx.startup.', 'androidx.profileinstaller.',
    'com.google.gson.', 'androidx.lifecycle.', 'androidx.navigation.', 'androidx.savedstate.',
    'kotlinx.coroutines.', 'coil.', 'androidx.sqlite.', 'androidx.core.app.', 'androidx.activity.',
    'com.example.wowagoodsproject.',
)

kept = set()
has_ctor = set()  # 생성자가 하나라도 남은 클래스
cur = None
for line in open(MAPPING, encoding='utf-8'):
    if not line.startswith((' ', '#')) and ' -> ' in line:
        cur = line.split(' -> ')[0]
        kept.add(cur)
    elif cur and line.startswith(' ') and ' <init>(' in line:
        has_ctor.add(cur)

# 검토해서 '이름으로 만들지 않는다'고 확인한 클래스(정적 함수만 쓰는 클래스·추상 클래스·안 쓰는 기능).
# 새로 걸린 클래스는 라이브러리가 이름으로 만드는지 확인하고, 만든다면 keep-rules.pro 에 생성자 보존 규칙을,
# 아니면 이 목록에 더한다.
REVIEWED = os.path.join(os.path.dirname(os.path.abspath(__file__)), 'r8_audit_reviewed.txt')
reviewed = {l.strip() for l in open(REVIEWED, encoding='utf-8') if l.strip() and not l.startswith('#')}

hits = []
cls = None
for line in open(USAGE, encoding='utf-8'):
    line = line.rstrip('\n')
    if not line.startswith(' '):
        cls = line[:-1] if line.endswith(':') else None  # ':' 로 끝나면 일부만 지워진 클래스
        continue
    # 남은 클래스인데 public/패키지 생성자가 모두 지워졌다 = 만들 수 없는 클래스(이름으로 만들면 실패)
    if (cls and cls in kept and cls not in has_ctor and cls.startswith(WATCH)
            and '<init>(' in line and not line.strip().startswith('private') and cls not in reviewed):
        hits.append(f'{cls}  {line.strip()}')

if hits:
    print(f'생성자가 지워진 클래스 {len(hits)}개 (리플렉션으로 만들면 실행 중 실패):')
    print('\n'.join(hits))
    sys.exit(1)
print(f'새로 생성자가 지워진 클래스 없음 (검토 완료 {len(reviewed)}개 제외)')
