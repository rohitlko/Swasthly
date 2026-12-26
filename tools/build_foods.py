"""Builds app/src/main/assets/foods.db from USDA food lists (public domain).

Most foods come from the survey list (FNDDS 2021-2023). It describes food as eaten, so the dry
staples that recipes start from come from the standard list (SR Legacy 2018).

Download and unzip into two folders:
https://fdc.nal.usda.gov/fdc-datasets/FoodData_Central_survey_food_csv_2024-10-31.zip
https://fdc.nal.usda.gov/fdc-datasets/FoodData_Central_sr_legacy_food_csv_2018-04.zip
then run: python3 tools/build_foods.py <survey folder> <standard folder>

The tables must match FoodRow, MoreRow and PortionRow in the app, or Room refuses to open the file.
"""
import csv, os, re, sqlite3, sys

SURVEY, STANDARD = sys.argv[1], sys.argv[2]
OUT = os.path.join(os.path.dirname(__file__), '../app/src/main/assets/foods.db')
NUTRIENTS = {'1008': 0, '208': 0, '1003': 1, '203': 1, '1005': 2, '205': 2, '1004': 3, '204': 3}
# Column: USDA's two codes for it. The same order as MoreRow in the app.
MORE = {'fibre': ('1079', '291'), 'potassium': ('1092', '306'), 'calcium': ('1087', '301'), 'iron': ('1089', '303'),
        'magnesium': ('1090', '304'), 'zinc': ('1095', '309'), 'vitaminA': ('1106', '320'), 'vitaminC': ('1162', '401'),
        'vitaminD': ('1114', '328'), 'vitaminB12': ('1178', '418'), 'vitaminK': ('1185', '430'), 'folate': ('1190', '435'),
        'sugar': ('2000', '269'), 'saturatedFat': ('1258', '606'), 'salt': ('1093', '307')}
MORE_INDEX = {code: i for i, codes in enumerate(MORE.values()) for code in codes}
SALT = list(MORE).index('salt')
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

# USDA id: (name in the app, other words that find it). The ids can't clash with the 8-digit survey codes.
STAPLES = {
    172420: ('Lentils, dry', 'sabut whole masoor dal daal'), 174284: ('Masoor dal (red lentils), dry', 'daal pink'),
    174256: ('Moong dal (mung beans), dry', 'daal mung green gram'), 174259: ('Urad dal (black gram), dry', 'daal'),
    172436: ('Toor dal (pigeon peas), dry', 'daal tur arhar'), 173756: ('Chickpeas (chana), dry', 'chole kabuli chana dal daal'),
    173744: ('Kidney beans (rajma), dry', 'red'), 173758: ('Black-eyed peas (lobia), dry', 'chawli cowpeas'),
    172425: ('Moth beans (matki), dry', 'dal'), 172428: ('Split peas (matar dal), dry', 'daal green'),
    173734: ('Black beans, dry', ''), 175202: ('White beans, dry', ''), 174270: ('Soybeans, dry', 'soya soy beans'),
    169756: ('Rice, white, dry', 'chawal basmati'), 169703: ('Rice, brown, dry', 'chawal'),
    168893: ('Atta (whole wheat flour)', 'whole-grain gehu chapati roti'), 169761: ('Maida (white wheat flour)', ' all purpose plain'),
    174288: ('Chickpea flour (besan)', 'besan gram'), 168933: ('Semolina (sooji), dry', 'sooji suji rava rawa'),
    169714: ('Rice flour', 'chawal'), 172023: ('Millet flour (bajra atta)', ''), 168943: ('Sorghum flour (jowar atta)', ''),
    170290: ('Corn flour, whole-grain (makki atta)', 'makki maize'), 170687: ('Buckwheat flour (kuttu atta)', ''),
    169698: ('Cornstarch', 'corn starch cornflour'), 169702: ('Millet, dry', ''), 170688: ('Bulgur (dalia), dry', 'dalia cracked broken wheat'),
    170284: ('Barley (jau), dry', 'jau pearl'), 168874: ('Quinoa, dry', ''), 170682: ('Amaranth (rajgira), dry', 'rajgira chaulai'),
    169717: ('Tapioca pearls (sabudana), dry', 'sabudana sago'), 168927: ('Pasta, dry', 'macaroni spaghetti penne'),
}

COOKED = {'Lentils', 'Chickpeas', 'Kidney beans', 'Black beans', 'White beans', 'Soybeans', 'Blackeyed peas', 'Pinto beans', 'Beans',
          'Barley', 'Millet', 'Quinoa', 'Bulgur'}

def read(name, folder=SURVEY):
    return csv.DictReader(open(os.path.join(folder, name + '.csv'), encoding='utf-8-sig'))

def tidy(name):
    """Drops USDA's 'not further specified' notes: 'Milk, NFS' becomes 'Milk'."""
    parts = [p.strip() for p in name.split(',')]
    kept = [p for i, p in enumerate(parts) if i == 0 or not re.match(r'(NFS$|NS as to)', p)]
    return re.sub(r'\s+(NFS|NS as to.*)$', '', ', '.join(kept)).strip()

more = {}
def add_more(key, r):
    i = MORE_INDEX.get(r['nutrient_id'])
    if i is None or not r['amount']: return
    # USDA has milligrams of sodium. European packets show grams of salt, which is 2.5 times as much.
    amount = float(r['amount']) * 2.5 / 1000 if i == SALT else float(r['amount'])
    more.setdefault(key, [None] * len(MORE))[i] = round(amount, 4)

codes = {r['fdc_id']: int(r['food_code']) for r in read('survey_fndds_food')}
names = {r['fdc_id']: r['description'].strip() for r in read('food') if r['fdc_id'] in codes}
values = {}
for r in read('food_nutrient'):
    add_more(codes.get(r['fdc_id']), r)
    i = NUTRIENTS.get(r['nutrient_id'])
    if i is not None and r['amount']:
        values.setdefault(r['fdc_id'], [None] * 4)[i] = float(r['amount'])

foods, used = [], set()
for fid in sorted(names, key=lambda f: codes[f]):
    if SKIP_FOOD.match(names[fid]) or None in values.get(fid, [None]): continue
    name = tidy(names[fid])
    # So they can't be mistaken for the dry staples.
    if name in COOKED: name += ', cooked'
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

staple_values, cups = {}, {}
for r in read('food_nutrient', STANDARD):
    if int(r['fdc_id']) in STAPLES: add_more(int(r['fdc_id']), r)
    i = NUTRIENTS.get(r['nutrient_id'])
    if i is not None and r['amount'] and int(r['fdc_id']) in STAPLES:
        staple_values.setdefault(int(r['fdc_id']), [None] * 4)[i] = float(r['amount'])
for r in read('food_portion', STANDARD):
    if int(r['fdc_id']) in STAPLES and re.match(r'cup( elbows)?$', r['modifier']) and float(r['amount']) == 1:
        cups[int(r['fdc_id'])] = float(r['gram_weight'])
for code, (name, aliases) in STAPLES.items():
    assert None not in staple_values[code] and name.lower() not in used, name
    foods.append((None, (code, name, aliases + ' raw uncooked', *staple_values[code])))
    # A cup is 16 tablespoons.
    for label, grams in (('1 cup', cups[code]), ('1 tablespoon', round(cups[code] / 16, 1))):
        portions.append((len(portions) + 1, code, label, grams))

if os.path.exists(OUT): os.remove(OUT)
db = sqlite3.connect(OUT)
columns = ', '.join(f'`{name}` REAL' for name in MORE)
db.executescript(f'''
CREATE TABLE `food` (`id` INTEGER NOT NULL, `name` TEXT NOT NULL, `aliases` TEXT NOT NULL, `calories` REAL NOT NULL, `protein` REAL NOT NULL, `carbs` REAL NOT NULL, `fat` REAL NOT NULL, PRIMARY KEY(`id`));
CREATE TABLE `more` (`foodId` INTEGER NOT NULL, {columns}, PRIMARY KEY(`foodId`));
CREATE TABLE `portion` (`id` INTEGER NOT NULL, `foodId` INTEGER NOT NULL, `label` TEXT NOT NULL, `grams` REAL NOT NULL, PRIMARY KEY(`id`));
CREATE INDEX `index_portion_foodId` ON `portion` (`foodId`);
PRAGMA user_version = 4;
''')
db.executemany('INSERT INTO food VALUES (?,?,?,?,?,?,?)', [f for _, f in foods])
db.executemany(f'INSERT INTO more VALUES (?{",?" * len(MORE)})', [(f[0], *more[f[0]]) for _, f in foods])
db.executemany('INSERT INTO portion VALUES (?,?,?,?)', portions)
db.commit(); db.execute('VACUUM'); db.close()
print(len(foods), 'foods,', len(portions), 'portions,', os.path.getsize(OUT) // 1024, 'KB')
