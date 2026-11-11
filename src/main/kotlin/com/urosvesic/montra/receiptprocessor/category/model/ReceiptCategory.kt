package com.urosvesic.montra.receiptprocessor.category.model

/**
 * Spending category of a whole receipt. The description is what Jev reads for each option;
 * receipts can come from any country and be in any language, so descriptions name kinds of
 * shops and goods rather than specific local chains.
 */
enum class ReceiptCategory(val description: String) {
    GROCERIES("Supermarkets, grocery stores, bakeries, butchers, food markets"),
    RESTAURANTS_FOOD_DELIVERY("Restaurants, cafes, bars, fast food, food delivery apps"),
    FUEL_TRANSPORT("Fuel and charging stations, parking, tolls, taxi and ride hailing, public transport, flights, car service"),
    HOUSEHOLD("Home and garden, furniture, cleaning supplies, hardware and DIY stores"),
    HEALTH_PHARMACY("Pharmacies, medicines, doctors, labs, dentists, opticians"),
    PERSONAL_CARE("Drugstores, cosmetics, hairdressers, beauty salons"),
    CLOTHING("Clothes, shoes, accessories"),
    ELECTRONICS("Electronics, phones, computers, appliances, gaming"),
    UTILITIES_BILLS("Electricity, water, heating, internet, mobile, TV and other recurring bills"),
    ENTERTAINMENT("Cinema, concerts, events, sports, hobbies, books, travel and accommodation, subscriptions"),
    ALCOHOL_TOBACCO("Kiosks, liquor and tobacco shops, purchases of mainly cigarettes or alcohol"),
    OTHER("Anything that does not clearly fit another category"),
}
