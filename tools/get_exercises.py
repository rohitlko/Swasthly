"""Downloads RepDB's free exercise set into app/src/main/assets/exercises (not in Git).

Run once after cloning, and again to update: python3 tools/get_exercises.py [already downloaded zip]

Licence (repdb.co, free tier): free inside apps, also paid ones, if the app visibly credits
"Exercise data by RepDB (repdb.co)". The set may not be republished, so never commit it: this
repository is public. The pictures may not be given to image-generating AI.
"""
import io, json, os, shutil, sys, urllib.request, zipfile

URL = 'https://cdn.repdb.co/repdb-assets/site/repdb-free.zip'
OUT = os.path.join(os.path.dirname(os.path.abspath(__file__)), '../app/src/main/assets/exercises')
MUSCLES = {
    'chest': ['pectoralis_major'],
    'back': ['latissimus_dorsi', 'rhomboids', 'trapezius', 'erector_spinae', 'infraspinatus_teres_minor', 'quadratus_lumborum'],
    'shoulders': ['anterior_deltoid', 'lateral_deltoid', 'posterior_deltoid', 'supraspinatus'],
    'biceps': ['biceps_brachii', 'brachialis'], 'triceps': ['triceps_brachii'],
    'forearms': ['forearm_flexors', 'forearm_extensors', 'brachioradialis', 'forearms'],
    'core': ['rectus_abdominis', 'obliques', 'transverse_abdominis', 'serratus_anterior'],
    'legs': ['quadriceps', 'hamstrings', 'adductors', 'hip_flexors'],
    'glutes': ['gluteus_maximus', 'gluteus_medius', 'abductors'], 'calves': ['gastrocnemius', 'soleus', 'tibialis_anterior'],
}
PART = {m: part for part, muscles in MUSCLES.items() for m in muscles}
BODY = {'upper_legs': 'legs', 'lower_legs': 'calves', 'upper_arms': 'biceps', 'lower_arms': 'forearms'}
EQUIPMENT = {
    None: 'none', 'dumbbell': 'dumbbell', 'barbell': 'barbell', 'ez_bar': 'barbell', 'trap_bar': 'barbell',
    'kettlebell': 'kettlebell', 'cable': 'cable', 'resistance_band': 'band', 'loop_band': 'band',
    'leg_press': 'machine', 'leg_curl': 'machine', 'leg_extension': 'machine', 'hack_squat': 'machine',
    'belt_squat': 'machine', 'treadmill': 'machine', 'air_bike': 'machine', 'elliptical': 'machine',
}

def body_part(e):
    if e['category'] == 'cardio': return 'cardio'
    if e['category'] == 'stretching': return 'stretching'
    if e['body_part'] == 'full_body': return 'full_body'
    muscles = e.get('primary_muscles', [])
    # Squats list the glutes first, but people look for them under legs.
    if 'quadriceps' in muscles or 'hamstrings' in muscles and e['body_part'] == 'upper_legs': return 'legs'
    return PART[muscles[0]] if muscles else BODY.get(e['body_part'], e['body_part'])

def equipment(e):
    name = e.get('equipment')
    return EQUIPMENT.get(name) or ('machine' if 'machine' in name else 'other')

def readable(muscle): return muscle.replace('_', ' ')

if len(sys.argv) > 1:
    data = open(sys.argv[1], 'rb').read()
else:
    request = urllib.request.Request(URL, headers={'User-Agent': 'Mozilla/5.0'})
    data = urllib.request.urlopen(request, timeout=120).read()
archive = zipfile.ZipFile(io.BytesIO(data))
found = json.loads(archive.read('free.en.json'))
found = found if isinstance(found, list) else next(v for v in found.values() if isinstance(v, list))

shutil.rmtree(OUT, ignore_errors=True)
os.makedirs(OUT)
exercises = []
for e in sorted(found, key=lambda e: e['name']):
    pictures = []
    for pose in e['images']['flat']:
        name = f"{e['id']}-{pose}.webp"
        assert '/' not in name
        with open(os.path.join(OUT, name), 'wb') as f: f.write(archive.read('images/flat/' + name))
        pictures.append(name)
    exercises.append({
        'id': e['id'], 'name': e['name'], 'bodyPart': body_part(e), 'equipment': equipment(e),
        'isTimed': e['force_type'] == 'static' or e['category'] in ('cardio', 'stretching'),
        'muscles': [readable(m) for m in e.get('primary_muscles', [])],
        'otherMuscles': [readable(m) for m in e.get('secondary_muscles', [])],
        'steps': e.get('instructions', []), 'tips': e.get('tips', []),
        'otherNames': e.get('synonyms', []), 'met': e.get('met'), 'pictures': pictures,
    })
with open(os.path.join(OUT, 'exercises.json'), 'w') as f: json.dump(exercises, f, separators=(',', ':'), ensure_ascii=False)
counts = {}
for e in exercises: counts[e['bodyPart']] = counts.get(e['bodyPart'], 0) + 1
size = sum(os.path.getsize(os.path.join(OUT, n)) for n in os.listdir(OUT))
print(len(exercises), 'exercises,', round(size / 1e6, 1), 'MB', counts)
