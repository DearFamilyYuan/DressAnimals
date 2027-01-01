package com.alair.dressanimals

import android.graphics.Color

/** Where a garment sits on the body - four slots, four garments per round. */
enum class Slot { HAT, TOP, BOTTOM, SHOES }

/**
 * One wearable item: which slot it fills, which shape draws it
 * (GarmentRenderer shape ids) and its two colors (main + accent).
 */
class Garment(
    val slot: Slot,
    val shape: Int,
    val color: Int,
    val accent: Int
)

/**
 * One dressing round: an animal plus its themed outfit.
 *
 * The outfit is data only - the same four slots drive the hit zones,
 * the animations and the voice lines for every animal, so swapping the
 * animal swaps the wardrobe while the play framework stays identical.
 */
class AnimalDef(
    val key: String,          // voice file suffix, e.g. "bear"
    val zhName: String,       // 小熊
    val enName: String,       // bear
    val body: Int,            // main fur / body color
    val belly: Int,           // muzzle, belly patch, inner ear
    val ear: Int,             // ear / trim color
    val kind: Int,            // AnimalRenderer head-feature kind
    val voice: Int,           // R.raw.animal_<key> - arrival line
    val items: List<Garment>  // exactly four: HAT, TOP, BOTTOM, SHOES
) {
    init {
        require(items.size == 4) { "$key must have exactly 4 garments" }
    }

    fun item(slot: Slot): Garment = items.first { it.slot == slot }
}

object Animals {
    const val N_ROUNDS = 10

    // head-feature kinds understood by AnimalRenderer
    const val KIND_BEAR = 0
    const val KIND_RABBIT = 1
    const val KIND_CAT = 2
    const val KIND_DOG = 3
    const val KIND_DUCK = 4
    const val KIND_PIG = 5
    const val KIND_MONKEY = 6
    const val KIND_ELEPHANT = 7
    const val KIND_FOX = 8
    const val KIND_PENGUIN = 9

    val ALL: List<AnimalDef> = listOf(
        // 1. bear - beret, striped shirt, jeans, sneakers
        AnimalDef(
            "bear", "小熊", "bear",
            body = 0xFF8D6E63.toInt(), belly = 0xFFD7CCC8.toInt(),
            ear = 0xFF6D4C41.toInt(), kind = KIND_BEAR, voice = R.raw.animal_bear,
            items = listOf(
                Garment(Slot.HAT, GarmentRenderer.HAT_BERET,
                    0xFFEF5350.toInt(), Color.WHITE),
                Garment(Slot.TOP, GarmentRenderer.TOP_STRIPE,
                    0xFF42A5F5.toInt(), Color.WHITE),
                Garment(Slot.BOTTOM, GarmentRenderer.BOT_JEANS,
                    0xFF5C6BC0.toInt(), 0xFF9FA8DA.toInt()),
                Garment(Slot.SHOES, GarmentRenderer.SHOE_SNEAKER,
                    0xFF66BB6A.toInt(), Color.WHITE)
            )
        ),
        // 2. bunny - beanie, sweater, overalls (背带裤), loafers
        AnimalDef(
            "rabbit", "小兔", "bunny",
            body = 0xFFF5F5F5.toInt(), belly = 0xFFFFE0B2.toInt(),
            ear = 0xFFFFCDD2.toInt(), kind = KIND_RABBIT, voice = R.raw.animal_rabbit,
            items = listOf(
                Garment(Slot.HAT, GarmentRenderer.HAT_BEANIE,
                    0xFFF48FB1.toInt(), Color.WHITE),
                Garment(Slot.TOP, GarmentRenderer.TOP_SWEATER,
                    Color.WHITE, 0xFFCE93D8.toInt()),
                Garment(Slot.BOTTOM, GarmentRenderer.BOT_OVERALLS,
                    0xFFF48FB1.toInt(), Color.WHITE),
                Garment(Slot.SHOES, GarmentRenderer.SHOE_LOAFER,
                    0xFF8D6E63.toInt(), 0xFFD7CCC8.toInt())
            )
        ),
        // 3. kitten - cap, tee, shorts, loafers
        AnimalDef(
            "cat", "小猫", "kitten",
            body = 0xFFFFCC80.toInt(), belly = 0xFFFFF3E0.toInt(),
            ear = 0xFFFFAB91.toInt(), kind = KIND_CAT, voice = R.raw.animal_cat,
            items = listOf(
                Garment(Slot.HAT, GarmentRenderer.HAT_CAP,
                    0xFFAB47BC.toInt(), Color.WHITE),
                Garment(Slot.TOP, GarmentRenderer.TOP_TSHIRT,
                    0xFFFFCA28.toInt(), Color.WHITE),
                Garment(Slot.BOTTOM, GarmentRenderer.BOT_SHORTS,
                    0xFF42A5F5.toInt(), 0xFF90CAF9.toInt()),
                Garment(Slot.SHOES, GarmentRenderer.SHOE_LOAFER,
                    0xFFF48FB1.toInt(), Color.WHITE)
            )
        ),
        // 4. puppy - cap, tee, shorts, sneakers
        AnimalDef(
            "dog", "小狗", "puppy",
            body = 0xFFBCAAA4.toInt(), belly = 0xFFEFEBE9.toInt(),
            ear = 0xFF8D6E63.toInt(), kind = KIND_DOG, voice = R.raw.animal_dog,
            items = listOf(
                Garment(Slot.HAT, GarmentRenderer.HAT_CAP,
                    0xFF42A5F5.toInt(), Color.WHITE),
                Garment(Slot.TOP, GarmentRenderer.TOP_TSHIRT,
                    0xFFFF9800.toInt(), Color.WHITE),
                Garment(Slot.BOTTOM, GarmentRenderer.BOT_SHORTS,
                    0xFFFFB74D.toInt(), 0xFFFFE082.toInt()),
                Garment(Slot.SHOES, GarmentRenderer.SHOE_SNEAKER,
                    0xFFEF5350.toInt(), Color.WHITE)
            )
        ),
        // 5. duckling - straw hat, rain coat, shorts, rain boots (雨靴)
        AnimalDef(
            "duck", "小鸭", "duckling",
            body = 0xFFFFD54F.toInt(), belly = 0xFFFFF9C4.toInt(),
            ear = 0xFFFFB300.toInt(), kind = KIND_DUCK, voice = R.raw.animal_duck,
            items = listOf(
                Garment(Slot.HAT, GarmentRenderer.HAT_SUN,
                    0xFFFDD835.toInt(), 0xFFEF5350.toInt()),
                Garment(Slot.TOP, GarmentRenderer.TOP_RAINCOAT,
                    0xFFEF5350.toInt(), 0xFFFFCA28.toInt()),
                Garment(Slot.BOTTOM, GarmentRenderer.BOT_SHORTS,
                    0xFF66BB6A.toInt(), 0xFFA5D6A7.toInt()),
                Garment(Slot.SHOES, GarmentRenderer.SHOE_BOOT,
                    0xFFFF9800.toInt(), 0xFFFFE082.toInt())
            )
        ),
        // 6. piggy - sun hat, striped shirt, overalls, sneakers
        AnimalDef(
            "pig", "小猪", "piggy",
            body = 0xFFF8BBD0.toInt(), belly = 0xFFFCE4EC.toInt(),
            ear = 0xFFF48FB1.toInt(), kind = KIND_PIG, voice = R.raw.animal_pig,
            items = listOf(
                Garment(Slot.HAT, GarmentRenderer.HAT_SUN,
                    0xFFFFF176.toInt(), 0xFFF48FB1.toInt()),
                Garment(Slot.TOP, GarmentRenderer.TOP_STRIPE,
                    0xFFF48FB1.toInt(), Color.WHITE),
                Garment(Slot.BOTTOM, GarmentRenderer.BOT_OVERALLS,
                    0xFF42A5F5.toInt(), Color.WHITE),
                Garment(Slot.SHOES, GarmentRenderer.SHOE_SNEAKER,
                    0xFFF06292.toInt(), Color.WHITE)
            )
        ),
        // 7. monkey - beanie, sweat shirt, sweat pants, sneakers
        AnimalDef(
            "monkey", "小猴", "monkey",
            body = 0xFFA1887F.toInt(), belly = 0xFFFFE0B2.toInt(),
            ear = 0xFF8D6E63.toInt(), kind = KIND_MONKEY, voice = R.raw.animal_monkey,
            items = listOf(
                Garment(Slot.HAT, GarmentRenderer.HAT_BEANIE,
                    0xFF8D6E63.toInt(), 0xFFFFE0B2.toInt()),
                Garment(Slot.TOP, GarmentRenderer.TOP_SWEATER,
                    0xFF66BB6A.toInt(), 0xFFC8E6C9.toInt()),
                Garment(Slot.BOTTOM, GarmentRenderer.BOT_SWEATS,
                    0xFF78909C.toInt(), 0xFFCFD8DC.toInt()),
                Garment(Slot.SHOES, GarmentRenderer.SHOE_SNEAKER,
                    0xFFFF7043.toInt(), Color.WHITE)
            )
        ),
        // 8. elephant - top hat, vest, shorts, sneakers
        AnimalDef(
            "elephant", "小象", "elephant",
            body = 0xFF90A4AE.toInt(), belly = 0xFFCFD8DC.toInt(),
            ear = 0xFF78909C.toInt(), kind = KIND_ELEPHANT, voice = R.raw.animal_elephant,
            items = listOf(
                Garment(Slot.HAT, GarmentRenderer.HAT_POINTY,
                    0xFF37474F.toInt(), 0xFFEF5350.toInt()),
                Garment(Slot.TOP, GarmentRenderer.TOP_VEST,
                    0xFF7E57C2.toInt(), 0xFFD1C4E9.toInt()),
                Garment(Slot.BOTTOM, GarmentRenderer.BOT_SHORTS,
                    0xFF7E57C2.toInt(), 0xFFB39DDB.toInt()),
                Garment(Slot.SHOES, GarmentRenderer.SHOE_SNEAKER,
                    0xFFAB47BC.toInt(), Color.WHITE)
            )
        ),
        // 9. fox - pointy hat, sweater, jeans, boots
        AnimalDef(
            "fox", "小狐狸", "fox",
            body = 0xFFFF8A65.toInt(), belly = 0xFFFFF3E0.toInt(),
            ear = 0xFFE64A19.toInt(), kind = KIND_FOX, voice = R.raw.animal_fox,
            items = listOf(
                Garment(Slot.HAT, GarmentRenderer.HAT_POINTY,
                    0xFFEF5350.toInt(), Color.WHITE),
                Garment(Slot.TOP, GarmentRenderer.TOP_SWEATER,
                    0xFFEC407A.toInt(), Color.WHITE),
                Garment(Slot.BOTTOM, GarmentRenderer.BOT_JEANS,
                    0xFF6D4C41.toInt(), 0xFFD7CCC8.toInt()),
                Garment(Slot.SHOES, GarmentRenderer.SHOE_BOOT,
                    0xFF8D6E63.toInt(), 0xFFD7CCC8.toInt())
            )
        ),
        // 10. penguin - beanie, scarf (围巾 wears the TOP slot), warm pants, snow boots
        AnimalDef(
            "penguin", "小企鹅", "penguin",
            body = 0xFF37474F.toInt(), belly = Color.WHITE,
            ear = 0xFF546E7A.toInt(), kind = KIND_PENGUIN, voice = R.raw.animal_penguin,
            items = listOf(
                Garment(Slot.HAT, GarmentRenderer.HAT_BEANIE,
                    0xFF26C6DA.toInt(), Color.WHITE),
                Garment(Slot.TOP, GarmentRenderer.TOP_SCARF,
                    0xFFEF5350.toInt(), 0xFFFFCDD2.toInt()),
                Garment(Slot.BOTTOM, GarmentRenderer.BOT_SWEATS,
                    0xFF29B6F6.toInt(), 0xFFB3E5FC.toInt()),
                Garment(Slot.SHOES, GarmentRenderer.SHOE_SNOW,
                    0xFFFF7043.toInt(), 0xFFFFE0B2.toInt())
            )
        )
    )

    fun get(index: Int): AnimalDef = ALL[index]
}
