package com.expensetracker.autofetch.parser

/**
 * Categorization engine mapping keywords found in transaction merchants and descriptions
 * to high-level categories aligned with the application taxonomy.
 */
object CategorizationEngine {

    private val categoryRules = listOf(
        "Dairy" to listOf(
            "milk", "dairy", "amul", "nandini", "mother dairy", "curd", "paneer", "butter", "cheese", "ghee", "cool drink", "pulpee orange", "pulpee"
        ),
        "Veg" to listOf(
            "vegetable", "vegetables", "sabzi", "veggie", "onion", "potato", "tomato", "organic vegetable", "leafy", "amla", "cucumber", "carrot", "pudina", "coriander", "groundnuts", "cluster beans", "sweet potato", "drumstick", "beans", "lemon", "radish"
        ),
        "Fruits" to listOf(
            "fruit", "fruits", "apple", "banana", "mango", "orange", "grape", "juice", "fresh fruits", "papaya", "pomegranate", "pineapple"
        ),
        "Dry Fruits" to listOf(
            "dry fruit", "dry fruits", "badam", "almond", "cashew", "kaju", "pista", "walnut", "raisin", "nuts", "dry dates", "dates"
        ),
        "Snacks" to listOf(
            "tea", "chai", "coffee", "starbucks", "cafe", "cappuccino", "espresso",
            "bakery", "baker", "cake", "pastry", "bread", "bun", "cookies", "biscuit", "toast",
            "sweet", "sweets", "mithai", "haldiram", "laddu", "snack", "snacks", "samosa", "chaat", "muruku", "palak muruku", "dil pasand", "chikki", "pizza"
        ),
        "Food" to listOf(
            "swiggy", "zomato", "eats", "food delivery", "box8", "freshmenu",
            "restaurant", "dine", "hotel", "mcdonald", "dominos", "kfc", "burger king", "subway", "biryani", "dhaba", "canteen", "mess", "lunch", "dinner", "breakfast", "fish", "chicken", "meat", "mutton", "egg", "eggs", "gulkand"
        ),
        "Groceries" to listOf(
            "blinkit", "zepto", "bigbasket", "instamart", "bbnow",
            "dmart", "nature's basket", "more", "spencers", "supermarket", "grocer", "grocery", "provision", "store", "kirana", "hypermarket", "super market", "daily fresh", "pickle", "rajma", "crystal salt", "salt", "oil", "masoor dal", "dal", "bansi ravva", "ravva", "wheat flour", "flour", "popcorn masala", "cloves"
        ),
        "Vehicle" to listOf(
            "petrol", "diesel", "fuel", "shell", "hpcl", "bpcl", "indian oil", "iocl", "cng",
            "service", "repair", "mechanic", "puncture", "tyre", "wheel", "garage", "brake lever", "chain tight", "cycle installation", "chain cover",
            "parking", "toll", "fastag", "toll plaza"
        ),
        "Travel" to listOf(
            "uber", "ola", "rapido", "auto", "taxi", "cab", "rickshaw", "namma yatri", "bla bla", "blabla",
            "irctc", "indigo", "air india", "flight", "train", "yatra", "makemytrip", "redbus", "abhibus", "bus", "metro", "bmtc"
        ),
        "Medical" to listOf(
            "probiotics", "zync syrup", "apollo", "netmeds", "pharmeasy", "1mg", "pharmacy", "medplus", "medicine", "medicines", "chemist", "tablet", "pharma",
            "hospital", "clinic", "doctor", "practo", "dentist", "dental", "consultation", "lab", "diagnostic", "pathology", "test"
        ),
        "Recharge" to listOf(
            "airtel", "jio", "vi", "vodafone", "bsnl", "recharge", "prepaid", "postpaid",
            "dth", "tata play", "dish tv", "sun direct", "airtel dth"
        ),
        "Home Needs" to listOf(
            "water spray bottle", "spray bottle", "water can", "water bottle", "water filter",
            "gas cylinder", "gas lighter", "cylinder", "hp gas", "indane", "bharat gas",
            "fan blade", "type c cable", "cable", "charger", "appliance", "appliances", "hardware",
            "detergent", "detergent bar", "soap", "broom", "cleaning", "mop",
            "plumber", "electrician", "carpenter", "urban company", "urbanclap", "pest control", "paint", "laundry",
            "flipkart paymen", "flipkart payments", "flipkart"
        ),
        "Monthly Commitment" to listOf(
            "electricity", "bescom", "tata power", "power bill", "electric bill", "electricity bill", "discom",
            "rent", "society", "maintenance charge", "maid", "cook", "newspaper", "podupu", "garbage vehicle",
            "loan emi", "praki loan", "axis finance", "retirement savings", "e invest", "guaranteed savings", "bajaj"
        ),
        "Yearly Commitment" to listOf(
            "insurance", "lic", "policy", "premium", "annual tax", "property tax", "policybazaar", "policy bazaar"
        ),
        "Bill Payment" to listOf(
            "credit card bill", "credit card payment",
            "water bill", "bwssb", "water board", "jal", "piped gas", "billdesk", "bbps", "broadband", "wifi", "act fibernet", "fiber",
            "sd card", "mobile for balaji"
        ),
        "Entertainment" to listOf(
            "netflix", "spotify", "prime", "hotstar", "youtube", "music", "sonyliv", "zee5",
            "movie tickets", "bookmyshow", "pvr", "inox", "cinema", "movie", "theatre"
        ),
        "Personal Care" to listOf(
            "salon", "parlour", "haircut", "barber", "grooming", "spa", "shave", "cosmetics", "skincare", "eyebrows", "lipbomb", "scooter wash", "body scrub", "kurta", "jacket"
        ),
        "Stationary" to listOf(
            "books", "book", "stationery", "stationary", "pen", "pens", "xerox", "print", "notebook", "office", "glitter pens", "pencil box", "painting brush", "checks ruled", "tution fee", "gel pens"
        ),
        "Pooja" to listOf(
            "pooja", "puja", "temple", "flowers", "flower", "agarbatti", "camphor", "samagri", "coconut"
        ),
        "Gift" to listOf(
            "gift", "gifts", "present", "birthday", "anniversary", "florist", "chocolates"
        ),
        "Toys" to listOf(
            "toy", "toys", "board game", "game", "lego", "playing time", "waku waku"
        ),
        "Office Party" to listOf(
            "office party", "team lunch", "team dinner", "team outing"
        )
    )

    /**
     * Attempts to find a matching Category using high-confidence keyword rules.
     * Uses strict word-boundary matching so words like 'Croma' or 'Rapido' match accurately
     * without false partial-word collisions. Returns null if no rule matched.
     */
    fun findCategory(merchantOrText: String): String? {
        val lower = merchantOrText.lowercase().trim()
        if (lower.isEmpty()) return null

        for ((category, keywords) in categoryRules) {
            if (keywords.any { keyword ->
                val escaped = Regex.escape(keyword.lowercase())
                val pattern = Regex("""\b$escaped\b""", RegexOption.IGNORE_CASE)
                pattern.containsMatchIn(lower)
            }) {
                return category
            }
        }
        return null
    }

    /**
     * Deduces the Category for a given merchant name or transaction description.
     * Falls back to "Food" if unrecognized.
     */
    fun categorize(merchantOrText: String): String {
        return findCategory(merchantOrText) ?: "Food"
    }
}
