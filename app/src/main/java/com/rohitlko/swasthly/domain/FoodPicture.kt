package com.rohitlko.swasthly.domain

/**
 * What a food looks like: a photo if there is a fitting one, or else an emoji. Older phones can't
 * draw the newest emoji and show [older] instead. [photo] is the name of a file in assets/food_photos.
 */
data class FoodPicture(val emoji: String, val older: String = emoji, val photo: String? = null) {
    /** What is saved when the user chooses it for a dish. */
    val key: String get() = photo ?: emoji
}

/** For a food without a fitting picture. */
val PLATE = FoodPicture("🍽️")

/** For a packet without a fitting picture. */
val PACKET = FoodPicture("🥫")

private val BREAD = FoodPicture("🍞")
private val FLATBREAD = FoodPicture("🫓", "🍞")

/** The names that belong to each picture. The user can also choose from these for a dish. */
private val PICTURES: List<Pair<FoodPicture, String>> = listOf(
    FoodPicture("🍛") to "dal, daal, curry, masala, korma, tikka, vindaloo, biryani, pulao, pilaf, khichdi, sambar, rajma, chole, " +
        "chana masala, kadhi, sabzi, sabji, bhaji, aloo gobi, aloo matar, palak paneer, matar paneer, shahi paneer, paneer butter masala, " +
        "butter chicken, baingan bharta, kofta, thali, pav bhaji, bhel, poha, upma, etouffee, rasam, manchurian, misal, undhiyu, kadai paneer, " +
        "chicken tikka, chicken tikka masala, paneer tikka, saag paneer, paella, bibimbap, ratatouille",
    FLATBREAD to "roti, chapati, chappati, chappatti, chapatti, phulka, naan, paratha, parantha, puri, poori, bhatura, kulcha, " +
        "thepla, bati, tortilla, pita, flatbread, lavash, focaccia, lefse, matzo, injera, arepa, pupusa, gordita, sope, dosa, uttapam, cheela, chilla, roti canai",
    FoodPicture("🍚") to "rice, idli, congee, grit, couscous, millet, quinoa, bulgur, barley, buckwheat, amaranth, tapioca, sabudana, " +
        "dalia, sago, flavored rice, jambalaya, risotto, polenta, bajra, jowar, kheer, rice pudding",
    FoodPicture("🍜") to "noodle, ramen, maggi, lo mein, chow mein, pad thai, pho, chop suey, chow fun",
    FoodPicture("🍝") to "pasta, spaghetti, macaroni, penne, lasagna, ravioli, tortellini, manicotti, stuffed shell, ziti, cannelloni, " +
        "fettuccini, vermicelli, gnocchi, pasta with sauce",
    FoodPicture("🍲") to "stew, soup, vegetable soup, tomato soup, chicken soup, mushroom soup, onion soup, bean soup, pea soup, lentil soup, broth, chili, chowder, gumbo, goulash, bisque, consomme, bouillon, casserole, borscht, menudo, " +
        "pozole, ramen soup, noodle soup, rice soup, stroganoff, fricassee, hash, creole",
    FoodPicture("🥣") to "oatmeal, porridge, cereal, muesli, granola, cream of wheat, cream of rye, oat, wheat bran, corn flake, hummus, gravy, " +
        "sauce, dip, salsa, chutney, raita, syrup, ketchup, catsup, mustard, mayonnaise, relish, dressing, guacamole, baba ghanoush, pesto, marinade",
    BREAD to "bread, toast, bruschetta, pannetone, panettone, white bread, banana bread, zucchini bread, pumpkin bread, spoonbread, hush puppy, biscuit bread, breadstick, cornbread, stuffing, crumb, crouton, garlic bread, hushpuppy, dumpling bread, " +
        "bread stuffing, melba toast, zwieback",
    FoodPicture("🥐") to "croissant, pastry, danish, turnover, hot pocket, strudel, brioche, roll, bun, scone, biscuit scone, pan dulce, puff",
    FoodPicture("🥯") to "bagel, english muffin",
    FoodPicture("🥨") to "pretzel, cracker, matzo cracker, crispbread, rice cake, namkeen, bhujia, snack mix, trail mix, rice cracker, papad, pappadam, mathri",
    FoodPicture("🥞") to "pancake, crepe, french toast, blintz",
    FoodPicture("🧇", "🥞") to "waffle",
    FoodPicture("🥪") to "sandwich, sub, wrap, reuben, club, sloppy joe, panini, gyro, jelly sandwich, sandwich spread",
    FoodPicture("🍔") to "hamburger, cheeseburger, burger, vegetarian burger, whopper, big mac, vada pav, veggie burger, quarter pounder, mcdouble, chiliburger",
    FoodPicture("🌭") to "hot dog, frankfurter, corn dog, sausage, bratwurst, chorizo, thuringer, liverwurst, salami, bologna, pepperoni, knockwurst, mortadella, " +
        "hot dog sandwich, frankfurter sandwich",
    FoodPicture("🍕") to "pizza, calzone",
    FoodPicture("🌮") to "taco, nacho, quesadilla, tostada, chalupa, taco shell",
    FoodPicture("🌯") to "burrito, enchilada, fajita, taquito, chimichanga, kathi roll, frankie, burrito bowl, flauta",
    FoodPicture("🫔", "🌽") to "tamale, tamal",
    FoodPicture("🥟") to "dumpling, momo, samosa, pakora, empanada, egg roll, spring roll, wonton, pierogi, kachori, potsticker, dim sum, " +
        "knish, vada, fritter, puff samosa, gujiya, pani puri, golgappa, gol gappa, dhokla, spanakopita, kibby",
    FoodPicture("🍣") to "sushi, sashimi, sushi roll, california roll",
    FoodPicture("🍟") to "french fry, fry, french fries, potato tot, hash brown, onion ring, sweet potato fry, cheese fry, chili fry",
    FoodPicture("🥗") to "salad, green salad, pasta salad, macaroni salad, chicken salad, egg salad, tuna salad, crab salad, shrimp salad, lobster salad, bean salad, coleslaw, slaw, tabbouleh, fruit salad, sprout, kachumber, vegetable",
    FoodPicture("🍳") to "egg, boiled egg, fried egg, omelet, omelette, scrambled egg, egg substitute, bhurji, frittata, quiche, egg white, egg yolk, egg curry",
    FoodPicture("🍗") to "chicken, chicken breast, turkey, duck, chicken nugget, drumstick, chicken wing, chicken strip, chicken tender, poultry, quail, goose, " +
        "cornish hen, game hen, pheasant, dove, wing, nugget",
    FoodPicture("🥩") to "beef, steak, veal, meat, bison, venison, deer, liver, roast, pastrami, corned beef, jerky, pot roast, brisket, tongue, " +
        "beef steak, bear, moose, rabbit, ostrich, caribou, tripe, gizzard, organ, kidney, sweetbread, brain, heart",
    FoodPicture("🍖") to "lamb, mutton, goat, keema, kebab, seekh kebab, shish kebab, rib, sparerib, pork, ham, meatball, meat loaf, meatloaf, ground beef, " +
        "salisbury steak, pork chop, carnitas, luncheon meat, spam, gosht, rogan josh, wild pig, chitterling, scrapple",
    FoodPicture("🥓") to "bacon, canadian bacon, turkey bacon, pork bacon, pork skin, chicharron",
    FoodPicture("🐟") to "fish, codfish, ceviche, fish cake, tuna cake, tuna, salmon, cod, trout, tilapia, sardine, catfish, haddock, halibut, mackerel, herring, anchovy, bass, carp, " +
        "flounder, perch, pike, pollock, swordfish, whiting, eel, mullet, snapper, roe, caviar, fish stick, seafood, rohu, hilsa, pomfret, " +
        "shark, ray, smelt, sturgeon, croaker, porgy, pompano, barracuda, frog leg",
    FoodPicture("🦐") to "shrimp, prawn, scampi, shrimp cocktail",
    FoodPicture("🦀") to "crab, crab cake, crab meat, crayfish",
    FoodPicture("🦞", "🦀") to "lobster",
    FoodPicture("🦑") to "squid, octopus, calamari",
    FoodPicture("🦪", "🐚") to "oyster, clam, clam cake, shellfish, escargot, mussel, scallop, abalone, conch, snail",
    FoodPicture("🥛") to "milk, lassi, buttermilk, chaas, curd, dahi, yogurt, yoghurt, kefir, cream, sour cream, coffee creamer, creamer, skyr, " +
        "soy milk, almond milk, oat milk, rice milk, coconut milk, chocolate milk, strawberry milk, condensed milk, whipped cream, whipped topping, " +
        "horchata, thandai, licuado, batido, infant formula, toddler formula, formula",
    FoodPicture("🧀") to "cheese, paneer, cottage cheese, cream cheese, cheddar, mozzarella, fondue, cheese spread, cheese dip, cheese ball, tofu, soybean curd, " +
        "ricotta, feta, queso",
    FoodPicture("🧈", "🧀") to "butter, ghee, margarine, lard, shortening",
    FoodPicture("🫒", "🌿") to "olive, oil, olive oil, tapenade",
    FoodPicture("🍎") to "apple, applesauce, fruit, fruit cocktail, breadfruit, tamarind, apple chip, fruit leather",
    FoodPicture("🍌") to "banana, plantain, banana chip, plantain chip",
    FoodPicture("🍊") to "orange, tangerine, clementine, mandarin, kumquat, grapefruit, mosambi",
    FoodPicture("🍋") to "lemon, lime, nimbu",
    FoodPicture("🍇") to "grape, raisin, currant",
    FoodPicture("🍓") to "strawberry, berry, raspberry, blackberry, jam, jelly, preserve, marmalade",
    FoodPicture("🫐", "🍇") to "blueberry, cranberry, acai, cranberry sauce, elderberry",
    FoodPicture("🍒") to "cherry",
    FoodPicture("🍑") to "peach, nectarine, apricot, plum, prune, date, fig, persimmon",
    FoodPicture("🍐") to "pear, guava, quince",
    FoodPicture("🥭") to "mango, papaya, amra, jackfruit",
    FoodPicture("🍍") to "pineapple",
    FoodPicture("🍉") to "watermelon",
    FoodPicture("🍈") to "melon, cantaloupe, honeydew",
    FoodPicture("🥝") to "kiwi, kiwifruit, kiwi fruit, star fruit, starfruit, lychee, passion fruit, dragon fruit, pomegranate, rhubarb, soursop, sapodilla",
    FoodPicture("🥥") to "coconut, coconut water, coconut cream, coconut oil",
    FoodPicture("🥑") to "avocado",
    FoodPicture("🍅") to "tomato, tomato sauce, tomato paste, tomato puree, pasta sauce, spaghetti sauce, marinara, tomatillo, passata",
    FoodPicture("🥔") to "potato, aloo, potato chip, crisp, chip, potato skin, mashed potato, potato salad, cassava, yuca, taro, dasheen, " +
        "tortilla chip, corn chip, vegetable chip, pita chip, potato stick, jicama, lotus root, arvi, puff snack",
    FoodPicture("🍠") to "sweet potato, yam, beet, beetroot, shakarkandi, turnip, rutabaga, radish, horseradish, mooli",
    FoodPicture("🥕") to "carrot, gajar, parsnip, pea and carrot, carrot juice",
    FoodPicture("🌽") to "corn, corn on the cob, hominy, makki, corn nut, baby corn, cornstarch, succotash",
    FoodPicture("🌶️") to "chili pepper, hot pepper, jalapeno, chilli, mirch, chile, pepper hot, stuffed jalapeno, spice, paprika",
    FoodPicture("🫑", "🌶️") to "pepper, bell pepper, capsicum, shimla mirch, sweet pepper, stuffed pepper, pimiento",
    FoodPicture("🥒") to "cucumber, pickle, kheera, zucchini, squash, summer squash, courgette, karela, bitter melon, lauki, gourd, tori, chayote, " +
        "winter melon, christophine",
    FoodPicture("🎃") to "pumpkin, winter squash, butternut squash, kaddu",
    FoodPicture("🍆") to "eggplant, baingan, brinjal, aubergine, bharta, eggplant parmesan",
    FoodPicture("🥦") to "broccoli, cauliflower, gobi, broccoflower, brussels sprout, asparagus, artichoke, romanesco, celery, fennel, kohlrabi, " +
        "bamboo shoot, leek",
    FoodPicture("🥬") to "lettuce, cress, radicchio, cabbage, spinach, palak, kale, green, collard, chard, methi, bok choy, sauerkraut, kimchi, okra, bhindi, watercress, " +
        "arugula, escarole, endive, seaweed, leaf, sarson, saag, mustard green, turnip green, beet green, parsley, coriander, cilantro, basil, " +
        "nopales, cactus, lambsquarter, dandelion green, spirulina, algae, moringa",
    FoodPicture("🫛", "🥬") to "pea, green pea, matar, green bean, snowpea, snow pea, edamame, string bean, sugar snap pea, wax bean, pea pod",
    FoodPicture("🫘", "🥣") to "bean, lentil, chickpea, kidney bean, black bean, lima bean, pinto bean, soybean, baked bean, falafel, blackeyed pea, " +
        "black eyed pea, lobia, chana, split pea, refried bean, natto, tempeh, miso, white bean, moth, urad, moong, sprouted bean",
    FoodPicture("🍄") to "mushroom, truffle mushroom",
    FoodPicture("🧅", "🥬") to "onion, shallot, pyaz, chive",
    FoodPicture("🧄", "🥬") to "garlic, ginger",
    FoodPicture("🥜") to "peanut, peanut butter, nut, mixed nut, almond, cashew, walnut, pistachio, pecan, hazelnut, macadamia, brazil nut, pine nut, " +
        "almond butter, cashew butter, almond paste, pistachio nut, seed, sunflower seed, pumpkin seed, sesame, tahini, flax, chia, nut butter, " +
        "makhana, peanut chikki, soy nut, macadamia nut, sesame seed, flax seed, chia seed",
    FoodPicture("🌰") to "chestnut",
    FoodPicture("🌾") to "flour, atta, maida, besan, sooji, semolina, wheat, wheat germ, suji, rava, rice flour, corn flour, bran, corn meal, cornmeal, " +
        "yeast, wheat flour",
    FoodPicture("🍪") to "cookie, biscuit, brownie, graham cracker, animal cracker, marie, parle g, oreo, digestive, shortbread, gingersnap, " +
        "vanilla wafer, wafer, granola bar, cereal bar, protein bar, nutrition bar, energy bar, breakfast bar, snack bar, rusk",
    FoodPicture("🍰") to "cake, cheesecake, shortcake, torte, tiramisu, coffee cake, gateau, funnel cake, snack cake, cream puff, eclair",
    FoodPicture("🧁", "🍰") to "cupcake, muffin, popover, icing, frosting",
    FoodPicture("🥧") to "pie, tart, cobbler, crisp dessert, pot pie, shepherd pie, fruit cobbler, basbousa, baklava, pie crust",
    FoodPicture("🍩") to "doughnut, donut, churro, beignet, balushahi, funnel, doughnut hole, sopapilla, sopaipilla, jalebi, imarti",
    FoodPicture("🍮") to "pudding, plum pudding, christmas pudding, custard, flan, gulab jamun, halwa, halva, rasgulla, rasmalai, ladoo, laddu, barfi, burfi, trifle, meringue, dulce de leche, gelatin, gelatin dessert, " +
        "mousse, creme brulee, mithai, peda, dessert, dessert topping, sherbet dessert, kulfi custard",
    FoodPicture("🍨") to "ice cream, kulfi, frozen yogurt, sorbet, sherbet, gelato, ice cream sundae, sundae, ice cream sandwich, ice cream bar, " +
        "light ice cream",
    FoodPicture("🍦") to "ice cream cone, soft serve, cone",
    FoodPicture("🍧") to "ice pop, creamsicle, fudgesicle, popsicle, snow cone, fruit bar, italian ice, slush, freezer pop",
    FoodPicture("🍫") to "chocolate, milk chocolate, dark chocolate, white chocolate, chocolate candy, nutella, hazelnut spread, fudge, chocolate bar, " +
        "candy bar, chocolate syrup, chocolate chip, m m, snicker, kit kat, twix",
    FoodPicture("🍬") to "candy, toffee, caramel, gum, marshmallow, gummy, licorice, chikki, nougat, taffy, hard candy, jelly bean, chewing gum, " +
        "fruit snack, sugar, brown sugar, sugar substitute, sweetener, jaggery, gur, stevia",
    FoodPicture("🍯") to "honey, maple syrup, molasses, pancake syrup, corn syrup, agave",
    FoodPicture("🍿") to "popcorn, popcorn chip, popcorn cake",
    FoodPicture("☕") to "coffee, cappuccino, latte, espresso, mocha, chai, cocoa, hot chocolate, coffee drink, coffee substitute, macchiato, " +
        "americano, flat white, tea hot, cafe con leche",
    FoodPicture("🍵") to "tea, green tea, matcha, herbal tea, kahwa, kombucha, iced tea",
    FoodPicture("🧃", "🥤") to "juice, apple cider, orange juice, apple juice, nectar, fruit drink, fruit juice, juice drink, lemonade, tomato juice, vegetable juice, " +
        "grapefruit juice, jaljeera, aam panna, sugarcane juice, fruit juice drink, juice blend, limeade, fruit juice blend, fruit punch",
    FoodPicture("🥤") to "soda, soft drink, cola, coke, pepsi, smoothie, smoothie bowl, milk shake, milkshake, shake, energy drink, sports drink, sport drink, drink, " +
        "nutritional drink, protein powder, nutritional powder, powder mix, whey, whey protein, whey isolate, protein shake, horlick, bournvita, " +
        "beverage, slim fast, fruit smoothie, isolate, eggnog, malted milk, ginger ale, tonic water, malt beverage, frozen coffee drink, frozen mocha",
    FoodPicture("💧") to "water, mineral water, sparkling water, ice, bottled water, tap water, vitamin water, flavored water",
    FoodPicture("🍺") to "beer, ale, lager, malt liquor, cider, hard cider, hard seltzer",
    FoodPicture("🍷") to "wine, red wine, white wine, rose wine, cooking wine, rice wine, sangria, port, sherry, champagne, sake, mead",
    FoodPicture("🍹") to "cocktail, margarita, mojito, daiquiri, pina colada, martini, whiskey, whisky, vodka, rum, gin, tequila, liqueur, brandy, " +
        "bloody mary, highball, alexander, gimlet, mai tai, screwdriver, old fashioned, manhattan, mint julep, stinger, tom collins, cosmopolitan, " +
        "long island iced tea, cape cod, kamikaze, greyhound, mimosa, scotch, punch, gin and tonic, rum and cola, alcoholic malt beverage, sour, fizz",
    FoodPicture("🧂", "🥄") to "salt, seasoning, vinegar, baking powder, baking soda, soy sauce, spice mix",
)

/** The names that have a photo. Every name is in [PICTURES] too, and the others keep their emoji: better no photo than the wrong food. */
private val PHOTOS: Map<String, String> = mapOf(
    "dal" to "dal, daal", "curry" to "curry, masala, korma, kofta", "palakpanr" to "palak paneer, saag paneer",
    "butterchkn" to "butter chicken, chicken tikka masala", "biryani" to "biryani", "poha" to "poha", "upma" to "upma",
    "rajma" to "rajma", "chole" to "chole, chana masala", "aloogobi" to "sabzi, sabji, aloo gobi",
    "roti" to "roti, chapati, chappati, chappatti, chapatti, phulka", "naan" to "naan, kulcha", "paratha" to "paratha, parantha",
    "puri" to "puri, poori, bhatura", "dosa" to "dosa", "idli" to "idli", "samosa" to "samosa", "pakora" to "pakora",
    "dhokla" to "dhokla", "pavbhaji" to "pav bhaji", "sambar" to "sambar", "khichdi" to "khichdi", "lassi" to "lassi, buttermilk, chaas",
    "chai" to "chai", "paneer" to "paneer", "gulabjamun" to "gulab jamun", "ladoo" to "ladoo, laddu", "jalebi" to "jalebi, imarti",
    "rice" to "rice", "noodles" to "noodle, ramen, ramen soup, noodle soup", "pasta" to "pasta, spaghetti",
    "soup" to "soup, vegetable soup, chicken soup", "stew" to "stew", "oatmeal" to "oatmeal, muesli, oat", "cereal" to "cereal, corn flake",
    "tomatosauc" to "tomato sauce, pasta sauce, spaghetti sauce, marinara", "tortilla" to "tortilla", "sandwich" to "sandwich",
    "burger" to "hamburger, cheeseburger, burger", "hotdog" to "hot dog, frankfurter, hot dog sandwich, frankfurter sandwich", "pizza" to "pizza",
    "taco" to "taco", "burrito" to "burrito", "dumpling" to "dumpling, momo, dim sum", "sushi" to "sushi, sushi roll, california roll",
    "fries" to "french fry, fry, french fries", "salad" to "salad, green salad", "omelette" to "omelet, omelette",
    "bread" to "bread, white bread", "croissant" to "croissant", "bagel" to "bagel", "pretzel" to "pretzel", "crackers" to "cracker",
    "pancake" to "pancake", "waffle" to "waffle", "cookie" to "cookie", "cake" to "cake", "muffin" to "muffin", "pie" to "pie",
    "doughnut" to "doughnut, donut", "flour" to "flour, atta, maida, wheat flour, rice flour",
    "egg" to "egg, boiled egg", "chicken" to "chicken, chicken breast", "steak" to "steak, beef steak", "kebab" to "kebab, shish kebab",
    "pork" to "pork, pork chop", "ham" to "ham", "bacon" to "bacon, pork bacon", "fish" to "fish, pomfret, tilapia", "crab" to "crab",
    "lobster" to "lobster", "shrimp" to "shrimp, prawn", "squid" to "squid, calamari", "oyster" to "oyster",
    "milk" to "milk", "yogurt" to "yogurt, yoghurt, curd, dahi", "cheese" to "cheese", "butter" to "butter",
    "apple" to "apple", "banana" to "banana", "orange" to "orange", "grapes" to "grape", "strawberry" to "strawberry",
    "blueberry" to "blueberry", "cherry" to "cherry", "peach" to "peach", "pear" to "pear", "mango" to "mango", "papaya" to "papaya",
    "pineapple" to "pineapple", "melon" to "melon, cantaloupe, honeydew", "watermelon" to "watermelon", "kiwi" to "kiwi, kiwifruit, kiwi fruit",
    "guava" to "guava", "pomegranat" to "pomegranate", "coconut" to "coconut", "lemon" to "lemon", "avocado" to "avocado",
    "vegetables" to "vegetable", "tomato" to "tomato", "potato" to "potato, aloo", "sweetpotat" to "sweet potato, shakarkandi",
    "carrot" to "carrot, gajar", "cabbage" to "cabbage", "chili" to "chili pepper, hot pepper, chilli, mirch",
    "pepper" to "bell pepper, capsicum, shimla mirch, sweet pepper", "cucumber" to "cucumber, kheera", "pumpkin" to "pumpkin, kaddu",
    "broccoli" to "broccoli", "caulifl" to "cauliflower, gobi", "spinach" to "spinach, palak", "okra" to "okra, bhindi",
    "peas" to "pea, green pea, matar", "beans" to "bean, kidney bean, pinto bean", "chickpeas" to "chickpea, chana",
    "eggplant" to "eggplant, baingan, brinjal, aubergine", "corn" to "corn, corn on the cob", "mushroom" to "mushroom",
    "onion" to "onion, pyaz", "garlic" to "garlic", "nuts" to "nut, mixed nut", "peanuts" to "peanut",
    "plumpuddin" to "plum pudding, christmas pudding", "icecream" to "ice cream", "chocolate" to "chocolate, milk chocolate, dark chocolate",
    "candy" to "candy, hard candy, toffee", "honey" to "honey", "popcorn" to "popcorn", "chips" to "potato chip, chip, crisp",
    "coffee" to "coffee, americano", "tea" to "tea, herbal tea", "orangejuic" to "orange juice", "smoothie" to "smoothie bowl",
    "water" to "water, mineral water, bottled water, tap water", "beer" to "beer, ale, lager", "wine" to "wine, red wine",
    "cocktail" to "cocktail, cosmopolitan",
)

/** The emoji that the user can choose for a dish. */
val FOOD_PICTURES: List<FoodPicture> = listOf(PLATE) + PICTURES.map { it.first }

/** With one of these words anywhere in its name, the food looks different from the photo. */
private val LOOKS_DIFFERENT: Map<String, Set<String>> = mapOf(
    "beans" to "green, string, black, mung, moth, white, lima", "burger" to "vegetarian, veggie, chicken, turkey, fish",
    "butter" to "fruit, honey, powder, liquid, apple", "cabbage" to "stuffed, red, pickled, chinese", "cake" to "ice, bean, rice, fish, funnel",
    "candy" to "chocolate, cotton, nougat, leather, snack, sprinkle, marshmallow", "caulifl" to "pickled", "cereal" to "cooked, puffed, shredded",
    "cheese" to "head, cottage, cream, sauce, spread, powder, parmesan, dip", "cherry" to "dried, maraschino", "chicken" to "luncheon, wing, nugget, leg, thigh, drumstick, ground, soup, foot, neck, back, skin eaten, patty, fried, coated",
    "chips" to "taro, shrimp, soy, berry, apple, banana, plantain, tortilla, corn, vegetable, pita, bagel, lentil, rice, cherry, peach, chocolate",
    "chocolate" to "white, spread, atole, topping, hot, drink", "cocktail" to "juice, fruit, shrimp", "coffee" to "cappuccino, latte, mocha, macchiato, iced, frozen, cream, white",
    "corn" to "snack, pone, chip, dog, baby, cream, pudding, fritter, creamed, popped", "crab" to "cake", "crackers" to "animal, graham, sandwich, crispbread, rice",
    "egg" to "foo, fried, white, yolk, scrambled, substitute, roll, curry, benedict, deviled, omelet, powder", "eggplant" to "cheese, pickled, dip",
    "fish" to "stick, cake, sandwich, canned, smoked, dried, coated, patty, noodle, sauce, soup, ground, finger", "garlic" to "powder", "grapes" to "leaf, leave, leaves, juice",
    "guava" to "paste, juice", "ham" to "croquette, turkey, salad, ground", "icecream" to "fried, cone, soft, sandwich, bar", "lobster" to "sauce",
    "milk" to "dry, malted, condensed, chocolate, shake, strawberry, powder", "muffin" to "english", "onion" to "green, ring, spring, flavored", "peach" to "dried",
    "palakpanr" to "tofu", "orange" to "blossom, chicken, juice", "pancake" to "chinese, potato, chocolate", "peanuts" to "chocolate, sauce", "peas" to "wasabi, snow",
    "pie" to "filling, shell, frito, cream, chocolate, pot, shepherd, crust, pudding, lemon, meringue, pumpkin, pecan, key", "pork" to "foot, feet, ground, pulled, sausage, skin, rind, ear, tail, hock, neckbone, jerky, cracklings",
    "potato" to "patty, stuffed, mashed, scalloped, salad, puff, pancake", "rice" to "fried, brown, wild, cake, cracker, dessert, cream", "salad" to "gelatin, chicken, turkey, seafood, tuna, salmon, shrimp, crab, egg, pea, cucumber, bean, fruit, potato, pasta, macaroni, ham, lobster, layer, tomato, carrot, beet, apple",
    "sandwich" to "biscuit, muffin, croissant, bagel, cookie, fillet, cream, sub, submarine, roll, bun, wrap", "shrimp" to "cocktail, dried, canned", "soup" to "tomato, seaweed, fruit, beet, mushroom, bean, lentil, pumpkin, carrot, dry, miso, borscht, chocolate, hot",
    "spinach" to "creamed, souffle, dip", "steak" to "tartare, sandwich, pepper", "strawberry" to "canned", "sweetpotat" to "paste, candied, chip, leaf, pie", "taco" to "salad, filling, shell",
    "tea" to "iced, green, bubble, frozen, kombucha, chamomile, matcha, dry", "tomato" to "green, dried, stuffed, bean, juice, soup, paste", "water" to "chesnut, chestnut, tonic, replacement, coconut, ice, flavored", "watermelon" to "juice",
    "wine" to "white, rose, spritzer, cooler, sparkling, dessert, rice, cooking, light", "yogurt" to "frozen, tube, fruit, chocolate, covered, drink, strawberry",
    "curry" to "powder, paste, leaf", "honey" to "mustard, butter", "coconut" to "water, milk, oil", "banana" to "split, chip, bread, dried", "apple" to "dried, candied, baked, juice, pie, sauce",
    "mango" to "dried, juice, pickle, lassi, shake", "papaya" to "dried", "pineapple" to "dried", "blueberry" to "dried", "pear" to "dried", "bacon" to "bit, sandwich, turkey, substitute", "tortilla" to "chip",
    "popcorn" to "caramel, chocolate", "lassi" to "mango, strawberry", "beer" to "root, ginger", "pasta" to "salad, cream", "noodles" to "chow, macaroni, dry", "stew" to "vegetarian, fish",
).mapValues { (_, names) -> names.split(",").map { words(it).last() }.toSet() }

private val PHOTO_BY_WORDS: Map<List<String>, String> =
    PHOTOS.flatMap { (photo, names) -> names.split(",").map { words(it) to photo } }.toMap()

private val BY_WORDS: Map<List<String>, FoodPicture> = PICTURES.flatMap { (emoji, names) ->
    names.split(",").flatMap { name ->
        val words = words(name)
        val picture = emoji.copy(photo = PHOTO_BY_WORDS[words])
        // "Cherries" loses its s, but not the rest of its ending.
        val plural = if (words.last().endsWith("y")) words.dropLast(1) + (words.last().dropLast(1) + "ie") else words
        listOf(words to picture, plural to picture)
    }
}.toMap()

/** The photos that the user can choose for a dish. */
val FOOD_PHOTOS: List<FoodPicture> = PHOTOS.map { (_, names) ->
    checkNotNull(BY_WORDS[words(names.substringBefore(","))]) { names }
}
private val LONGEST = BY_WORDS.keys.maxOf { it.size }

// "Fish with sauce" is fish, and USDA puts the food itself before the first comma.
private val PARTS = Regex("[,(/:]| with | without | in | from | made | on | including | excluding ", RegexOption.IGNORE_CASE)

private val MIXTURE = Regex("\\b(and|or)\\b|&", RegexOption.IGNORE_CASE)

/** Null if no picture fits the name. */
fun foodPicture(name: String): FoodPicture? {
    // "Pork and vegetables" is neither the photo of pork nor of vegetables.
    val pictures = name.split(PARTS).mapNotNull { part ->
        val isMixture = MIXTURE.containsMatchIn(part)
        pictureOf(words(part))?.let { if (isMixture && it.emoji != FLATBREAD.emoji) it.copy(photo = null) else it }
    }
    val first = pictures.firstOrNull() ?: return null
    // "Bread, chappatti or roti" isn't a loaf, and "Cheese, paneer" isn't Camembert.
    val closer = pictures.find {
        it.emoji == FLATBREAD.emoji && first.emoji == BREAD.emoji || it.photo == "paneer" && first.photo == "cheese" ||
            it.photo == "fries" && first.photo == "potato"
    }
    val picture = closer ?: first
    val different = LOOKS_DIFFERENT[picture.photo].orEmpty()
    return if (words(name).any { it in different }) picture.copy(photo = null) else picture
}

/** The last word says what it is: "tomato soup" is soup, "chicken sandwich" a sandwich. */
private fun pictureOf(words: List<String>): FoodPicture? {
    for (end in words.size downTo 1) {
        for (length in minOf(LONGEST, end) downTo 1) BY_WORDS[words.subList(end - length, end)]?.let { return it }
    }
    return null
}

/** For a picture that was saved. It may come from a newer version of the app. */
fun savedPicture(key: String): FoodPicture = (FOOD_PHOTOS + FOOD_PICTURES).find { it.key == key } ?: PLATE
