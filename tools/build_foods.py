"""Builds app/src/main/assets/foods.db from USDA's survey food list (FNDDS 2021-2023, public domain).

Download and unzip https://fdc.nal.usda.gov/fdc-datasets/FoodData_Central_survey_food_csv_2024-10-31.zip
then run: python3 tools/build_foods.py <folder with the csv files>

The tables must match FoodRow and PortionRow in the app, or Room refuses to open the file.
"""
import csv, os, re, sqlite3, sys

SRC, OUT = sys.argv[1], os.path.join(os.path.dirname(__file__), '../app/src/main/assets/foods.db')
NUTRIENTS = {'1008': 0, '208': 0, '1003': 1, '203': 1, '1005': 2, '205': 2, '1004': 3, '204': 3}
SKIP_FOOD = re.compile(r'^(Baby Toddler|Infant formula|Milk, human)', re.I)
SKIP_PORTION = re.compile(r'not specified|cubic inch|surface inch|yields|guideline', re.I)
# If the name contains the first part, the other words find it too.
ALIASES = {
    r'chapp?att?i|roti': 'chapati chapatti phulka fulka', r'dal': 'daal dahl', r'yogurt': 'curd dahi yoghurt',
    r'potato(es)?': 'aloo', r'eggplant': 'brinjal baingan aubergine', r'okra': 'bhindi ladyfinger',
    r'cauliflower': 'gobi gobhi', r'spinach': 'palak', r'pea(s)?': 'matar', r'chickpeas?': 'chana chole',
    r'kidney beans?': 'rajma', r'lentils?': 'masoor dal daal', r'shrimp': 'prawn', r'cilantro': 'coriander dhania',
    r'pepper, sweet|bell pepper|peppers?, (green|red)': 'capsicum', r'zucchini': 'courgette', r'oatmeal': 'porridge oats',
    r'potato chips': 'crisps', r'french fries|potato, french fries': 'chips', r'soft drink': 'soda cola coke fizzy',
    r'ground beef|beef, ground': 'mince', r'cookies?': 'biscuit', r'rice': 'chawal', r'milk': 'doodh', r'tea': 'chai',
    r'pilaf': 'pulao pulav', r'puri|poori': 'puri poori', r'paratha': 'parantha', r'mango': 'aam', r'peanuts?': 'groundnut',
    r'semolina|cream of wheat': 'sooji suji rava', r'fritter': 'pakora', r'corn': 'maize',
    r'soy|soybeans?': 'soya', r'rice, white|rice, cooked': 'basmati', r'ramen': 'maggi', r'goat': 'mutton', r'yogurt, liquid': 'lassi',
}

def read(name):
    return csv.DictReader(open(os.path.join(SRC, name + '.csv'), encoding='utf-8-sig'))

def tidy(name):
    """Drops USDA's 'not further specified' notes: 'Milk, NFS' becomes 'Milk'."""
    parts = [p.strip() for p in name.split(',')]
    kept = [p for i, p in enumerate(parts) if i == 0 or not re.match(r'(NFS$|NS as to)', p)]
    return re.sub(r'\s+(NFS|NS as to.*)$', '', ', '.join(kept)).strip()

codes = {r['fdc_id']: int(r['food_code']) for r in read('survey_fndds_food')}
names = {r['fdc_id']: r['description'].strip() for r in read('food') if r['fdc_id'] in codes}
values = {}
for r in read('food_nutrient'):
    i = NUTRIENTS.get(r['nutrient_id'])
    if i is not None and r['amount']:
        values.setdefault(r['fdc_id'], [None] * 4)[i] = float(r['amount'])

foods, used = [], set()
for fid in sorted(names, key=lambda f: codes[f]):
    if SKIP_FOOD.match(names[fid]) or None in values.get(fid, [None]): continue
    name = tidy(names[fid])
    if name.lower() in used: name = names[fid]
    used.add(name.lower())
    aliases = ' '.join(a for p, a in ALIASES.items() if re.search(rf'\b({p})\b', name, re.I))
    foods.append((fid, (codes[fid], name, aliases, *values[fid])))

portions, seen = [], set()
kept = {fid for fid, _ in foods}
for r in sorted(read('food_portion'), key=lambda r: (codes.get(r['fdc_id'], 0), int(r['seq_num'] or 0))):
    label, grams, key = r['portion_description'].strip(), float(r['gram_weight'] or 0), (r['fdc_id'], r['portion_description'].strip().lower())
    if r['fdc_id'] not in kept or grams <= 0 or not label or SKIP_PORTION.search(label) or key in seen: continue
    seen.add(key)
    portions.append((len(portions) + 1, codes[r['fdc_id']], label, grams))

if os.path.exists(OUT): os.remove(OUT)
db = sqlite3.connect(OUT)
db.executescript('''
CREATE TABLE `food` (`id` INTEGER NOT NULL, `name` TEXT NOT NULL, `aliases` TEXT NOT NULL, `calories` REAL NOT NULL, `protein` REAL NOT NULL, `carbs` REAL NOT NULL, `fat` REAL NOT NULL, PRIMARY KEY(`id`));
CREATE TABLE `portion` (`id` INTEGER NOT NULL, `foodId` INTEGER NOT NULL, `label` TEXT NOT NULL, `grams` REAL NOT NULL, PRIMARY KEY(`id`));
CREATE INDEX `index_portion_foodId` ON `portion` (`foodId`);
PRAGMA user_version = 1;
''')
db.executemany('INSERT INTO food VALUES (?,?,?,?,?,?,?)', [f for _, f in foods])
db.executemany('INSERT INTO portion VALUES (?,?,?,?)', portions)
db.commit(); db.execute('VACUUM'); db.close()
print(len(foods), 'foods,', len(portions), 'portions,', os.path.getsize(OUT) // 1024, 'KB')
