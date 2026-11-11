package com.expensetracker.autofetch.parser

/**
 * Categorization engine mapping keywords found in transaction merchants and descriptions
 * to high-level categories and sub-categories aligned with the application taxonomy.
 */
object CategorizationEngine {

    private val categoryRules = listOf(
        "Dairy" to listOf(
            Pair("Milk", listOf("milk", "dairy", "amul", "nandini", "mother dairy", "curd", "paneer", "butter", "cheese", "ghee", "cool drink", "pulpee orange", "pulpee"))
        ),
        "Veg" to listOf(
            Pair("Vegetables", listOf("vegetable", "vegetables", "sabzi", "veggie", "onion", "potato", "tomato", "organic vegetable", "leafy", "amla", "cucumber", "carrot", "pudina", "coriander", "groundnuts", "cluster beans", "sweet potato", "drumstick", "beans", "lemon", "radish"))
        ),
        "Fruits" to listOf(
            Pair("Fresh Fruits", listOf("fruit", "fruits", "apple", "banana", "mango", "orange", "grape", "juice", "fresh fruits", "papaya", "pomegranate", "pineapple"))
        ),
        "Dry Fruits" to listOf(
            Pair("Nuts & Seeds", listOf("dry fruit", "dry fruits", "badam", "almond", "cashew", "kaju", "pista", "walnut", "raisin", "nuts", "dry dates", "dates"))
        ),
        "Snacks" to listOf(
            Pair("Tea & Coffee", listOf("tea", "chai", "coffee", "starbucks", "cafe", "cappuccino", "espresso")),
            Pair("Bakery", listOf("bakery", "baker", "cake", "pastry", "bread", "bun", "cookies", "biscuit", "toast")),
            Pair("Sweets", listOf("sweet", "sweets", "mithai", "haldiram", "laddu", "snack", "snacks", "samosa", "chaat", "muruku", "palak muruku", "dil pasand", "chikki", "pizza"))
        ),
        "Food" to listOf(
            Pair("Delivery", listOf("swiggy", "zomato", "eats", "food delivery", "box8", "freshmenu")),
            Pair("Restaurants", listOf("restaurant", "dine", "hotel", "mcdonald", "dominos", "kfc", "burger king", "subway", "biryani", "dhaba", "canteen", "mess", "lunch", "dinner", "breakfast", "fish", "chicken", "meat", "mutton", "egg", "eggs", "gulkand"))
        ),
        "Groceries" to listOf(
            Pair("Online Delivery", listOf("blinkit", "zepto", "bigbasket", "instamart", "bbnow")),
            Pair("Supermarket", listOf("dmart", "nature's basket", "more", "spencers", "supermarket", "grocer", "grocery", "provision", "store", "kirana", "hypermarket", "super market", "pickle", "rajma", "crystal salt", "salt", "oil", "masoor dal", "dal", "bansi ravva", "ravva", "wheat flour", "flour", "popcorn masala", "cloves"))
        ),
        "Vehicle" to listOf(
            Pair("Fuel", listOf("petrol", "diesel", "fuel", "shell", "hpcl", "bpcl", "indian oil", "iocl", "cng")),
            Pair("Service & Repair", listOf("service", "repair", "mechanic", "puncture", "tyre", "wheel", "garage", "brake lever", "chain tight", "cycle installation", "chain cover")),
            Pair("Parking", listOf("parking", "toll", "fastag", "toll plaza"))
        ),
        "Travel" to listOf(
            Pair("Cabs & Rides", listOf("uber", "ola", "rapido", "auto", "taxi", "cab", "rickshaw", "namma yatri", "bla bla", "blabla")),
            Pair("Flights & Trains", listOf("irctc", "indigo", "air india", "flight", "train", "yatra", "makemytrip", "redbus", "abhibus", "bus", "metro", "bmtc"))
        ),
        "Medical" to listOf(
            Pair("Pharmacy & Medicines", listOf("probiotics", "zync syrup", "apollo", "netmeds", "pharmeasy", "1mg", "pharmacy", "medplus", "medicine", "medicines", "chemist", "tablet", "pharma")),
            Pair("Doctors & Hospitals", listOf("hospital", "clinic", "doctor", "practo", "dentist", "dental", "consultation", "lab", "diagnostic", "pathology", "test"))
        ),
        "Recharge" to listOf(
            Pair("Mobile", listOf("airtel", "jio", "vi", "vodafone", "bsnl", "recharge", "prepaid", "postpaid")),
            Pair("DTH", listOf("dth", "tata play", "dish tv", "sun direct", "airtel dth"))
        ),
        "Home Needs" to listOf(
            Pair("Water", listOf("water spray bottle", "spray bottle", "water can", "water bottle", "water filter")),
            Pair("Gas", listOf("gas cylinder", "gas lighter", "cylinder", "hp gas", "indane", "bharat gas")),
            Pair("Appliances", listOf("fan blade", "type c cable", "cable", "charger", "appliance", "appliances", "hardware")),
            Pair("Cleaning", listOf("detergent", "detergent bar", "soap", "broom", "cleaning", "mop")),
            Pair("Maintenance", listOf("plumber", "electrician", "carpenter", "urban company", "urbanclap", "pest control", "paint", "laundry"))
        ),
        "Monthly Commitment" to listOf(
            Pair("Electricity", listOf("electricity", "bescom", "tata power", "power bill", "electric bill", "electricity bill", "discom")),
            Pair("Rent & Regular", listOf("rent", "society", "maintenance charge", "maid", "cook", "newspaper", "podupu", "garbage vehicle")),
            Pair("Loans & Investments", listOf("loan emi", "praki loan", "axis finance", "retirement savings", "e invest", "guaranteed savings", "bajaj"))
        ),
        "Yearly Commitment" to listOf(
            Pair("Annual", listOf("insurance", "lic", "policy", "premium", "annual tax", "property tax", "policybazaar", "policy bazaar"))
        ),
        "Bill Payment" to listOf(
            Pair("Credit Card", listOf("credit card bill", "credit card payment")),
            Pair("Utilities", listOf("water bill", "bwssb", "water board", "jal", "piped gas", "billdesk", "bbps", "broadband", "wifi", "act fibernet", "fiber")),
            Pair("Other", listOf("sd card", "mobile for balaji"))
        ),
        "Entertainment" to listOf(
            Pair("OTT & Subscriptions", listOf("netflix", "spotify", "prime", "hotstar", "youtube", "music", "sonyliv", "zee5")),
            Pair("Movies & Events", listOf("movie tickets", "bookmyshow", "pvr", "inox", "cinema", "movie", "theatre"))
        ),
        "Personal Care" to listOf(
            Pair("Grooming", listOf("salon", "parlour", "haircut", "barber", "grooming", "spa", "shave", "cosmetics", "skincare", "eyebrows", "lipbomb", "scooter wash", "body scrub", "kurta", "jacket"))
        ),
        "Stationary" to listOf(
            Pair("Books & Supplies", listOf("books", "book", "stationery", "stationary", "pen", "pens", "xerox", "print", "notebook", "office", "glitter pens", "pencil box", "painting brush", "checks ruled", "tution fee", "gel pens"))
        ),
        "Pooja" to listOf(
            Pair("Offerings", listOf("pooja", "puja", "temple", "flowers", "flower", "agarbatti", "camphor", "samagri", "coconut"))
        ),
        "Gift" to listOf(
            Pair("Occasion", listOf("gift", "gifts", "present", "birthday", "anniversary", "florist", "chocolates"))
        ),
        "Toys" to listOf(
            Pair("Games & Toys", listOf("toy", "toys", "board game", "game", "lego", "playing time", "waku waku"))
        ),
        "Office Party" to listOf(
            Pair("Team Event", listOf("office party", "team lunch", "team dinner", "team outing"))
        ),
        "Add Income" to listOf(
            Pair("Earnings", listOf("salary", "payroll", "dividend", "interest credited", "bonus", "freelance"))
        )
    )

    /**
     * Attempts to find a matching Category and SubCategory using high-confidence keyword rules.
     * Uses strict word-boundary matching so words like 'Croma' or 'Rapido' match accurately
     * without false partial-word collisions. Returns null if no rule matched.
     */
    fun findCategory(merchantOrText: String): Pair<String, String>? {
        val lower = merchantOrText.lowercase().trim()
        if (lower.isEmpty()) return null

        for ((category, subRules) in categoryRules) {
            for ((subCategory, keywords) in subRules) {
                if (keywords.any { keyword ->
                    val escaped = Regex.escape(keyword.lowercase())
                    val pattern = Regex("""\b$escaped\b""", RegexOption.IGNORE_CASE)
                    pattern.containsMatchIn(lower)
                }) {
                    return Pair(category, subCategory)
                }
            }
        }
        return null
    }

    /**
     * Deduces the Category and SubCategory for a given merchant name or transaction description.
     * Falls back to ("Food", "General") if unrecognized.
     */
    fun categorize(merchantOrText: String): Pair<String, String> {
        return findCategory(merchantOrText) ?: Pair("Food", "General")
    }
}
