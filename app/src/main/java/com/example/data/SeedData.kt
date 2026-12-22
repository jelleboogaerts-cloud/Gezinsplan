package com.example.data

import java.util.Locale

object SeedData {
    data class SeedRecipe(
        val title: String,
        val prepMinutes: Int,
        val notes: String,
        val instructions: String,
        val ingredients: List<IngredientItem>
    )

    val starterRecipes: List<SeedRecipe> = listOf(
        SeedRecipe(
            title = "Snelle pasta pesto met kip & paprika",
            prepMinutes = 15,
            notes = "Favoriet op drukke sportdagen. Serveer de pesto eventueel apart voor de jongste.",
            instructions = "1. Kook de penne beetgaar volgens de verpakking.\n2. Snijd de paprika in blokjes en halveer de cherrytomaten.\n3. Bak de kipfiletblokjes 5 minuten in olijfolie en voeg de paprika en tomaten toe.\n4. Roer de pesto en crème fraîche door de warme pasta en serveer met Parmezaan.",
            ingredients = listOf(
                IngredientItem(name = "Penne", amount = 350.0, unit = "g", category = AisleCategory.PANTRY),
                IngredientItem(name = "Kipfiletblokjes", amount = 400.0, unit = "g", category = AisleCategory.PROTEIN),
                IngredientItem(name = "Paprika", amount = 1.0, unit = "stuk", category = AisleCategory.PRODUCE),
                IngredientItem(name = "Cherrytomaten", amount = 250.0, unit = "g", category = AisleCategory.PRODUCE),
                IngredientItem(name = "Groene pesto", amount = 130.0, unit = "g", category = AisleCategory.PANTRY),
                IngredientItem(name = "Crème fraîche", amount = 125.0, unit = "g", category = AisleCategory.DAIRY),
                IngredientItem(name = "Geraspte Parmezaan", amount = 60.0, unit = "g", category = AisleCategory.DAIRY),
                IngredientItem(name = "Olijfolie", amount = 2.0, unit = "el", category = AisleCategory.PANTRY)
            )
        ),
        SeedRecipe(
            title = "Mexicaanse kip-wraps met paprika & maïs",
            prepMinutes = 18,
            notes = "Zet bakjes op tafel zodat iedereen zijn eigen wrap kan vullen.",
            instructions = "1. Snijd de kipfilet en paprika in reepjes.\n2. Bak de kip met mild paprikapoeder in 6 minuten gaar en roerbak de paprika en uitgelekte maïs mee.\n3. Verwarm de wraps kort in een droge koekenpan of magnetron.\n4. Vul de wraps met het kipmengsel, blokjes avocado, yoghurt en geraspte kaas.",
            ingredients = listOf(
                IngredientItem(name = "Volkoren wraps", amount = 8.0, unit = "stuks", category = AisleCategory.BAKERY),
                IngredientItem(name = "Kipfilet", amount = 400.0, unit = "g", category = AisleCategory.PROTEIN),
                IngredientItem(name = "Paprika", amount = 2.0, unit = "stuks", category = AisleCategory.PRODUCE),
                IngredientItem(name = "Avocado", amount = 1.0, unit = "stuk", category = AisleCategory.PRODUCE),
                IngredientItem(name = "Maïs uit blik", amount = 150.0, unit = "g", category = AisleCategory.PANTRY),
                IngredientItem(name = "Geraspte kaas", amount = 100.0, unit = "g", category = AisleCategory.DAIRY),
                IngredientItem(name = "Mild paprikapoeder", amount = 2.0, unit = "tl", category = AisleCategory.PANTRY),
                IngredientItem(name = "Yoghurt", amount = 4.0, unit = "el", category = AisleCategory.DAIRY)
            )
        ),
        SeedRecipe(
            title = "Romige zalm-roerbak met rijst & broccoli",
            prepMinutes = 19,
            notes = "Mild en zacht van smaak. Ook lekker met een scheutje ketjap voor de ouders.",
            instructions = "1. Kook de zilvervliesrijst gaar.\n2. Snijd de broccoli in kleine roosjes en kook ze 4 minuten beetgaar.\n3. Bak de zalmblokjes met knoflook 3 minuten in wokolie.\n4. Voeg de broccoli, kookroom en ketjap toe, warm 2 minuten door en serveer met rijst.",
            ingredients = listOf(
                IngredientItem(name = "Zilvervliesrijst", amount = 300.0, unit = "g", category = AisleCategory.PANTRY),
                IngredientItem(name = "Zalmfilet", amount = 400.0, unit = "g", category = AisleCategory.PROTEIN),
                IngredientItem(name = "Broccoli", amount = 500.0, unit = "g", category = AisleCategory.PRODUCE),
                IngredientItem(name = "Kookroom", amount = 200.0, unit = "ml", category = AisleCategory.DAIRY),
                IngredientItem(name = "Ketjap manis", amount = 2.0, unit = "el", category = AisleCategory.PANTRY),
                IngredientItem(name = "Knoflook", amount = 2.0, unit = "tenen", category = AisleCategory.PRODUCE),
                IngredientItem(name = "Wokolie", amount = 2.0, unit = "el", category = AisleCategory.PANTRY)
            )
        ),
        SeedRecipe(
            title = "Snelle courgette-tomatensoep met tosti's",
            prepMinutes = 18,
            notes = "Een echte doordeweekse topper voor na het sporten.",
            instructions = "1. Snipper de ui en snijd de courgette in blokjes.\n2. Fruit de ui met courgette 4 minuten in olijfolie.\n3. Voeg tomatenblokjes en 400 ml water met bouillonblokje toe en kook 10 minuten.\n4. Pureer glad met een staafmixer, roer de crème fraîche erdoor en serveer met warme kaastosti's.",
            ingredients = listOf(
                IngredientItem(name = "Courgette", amount = 1.0, unit = "stuk", category = AisleCategory.PRODUCE),
                IngredientItem(name = "Ui", amount = 1.0, unit = "stuk", category = AisleCategory.PRODUCE),
                IngredientItem(name = "Tomatenblokjes", amount = 400.0, unit = "g", category = AisleCategory.PANTRY),
                IngredientItem(name = "Groentebouillonblokje", amount = 1.0, unit = "stuk", category = AisleCategory.PANTRY),
                IngredientItem(name = "Crème fraîche", amount = 125.0, unit = "g", category = AisleCategory.DAIRY),
                IngredientItem(name = "Volkoren brood", amount = 8.0, unit = "sneden", category = AisleCategory.BAKERY),
                IngredientItem(name = "Olijfolie", amount = 1.0, unit = "el", category = AisleCategory.PANTRY)
            )
        ),
        SeedRecipe(
            title = "Mac & cheese ovenschotel met bloemkool",
            prepMinutes = 35,
            notes = "Met verstopte bloemkoolroosjes voor extra groente en een knapperig kaaskorstje.",
            instructions = "1. Verwarm de oven voor op 200 °C.\n2. Kook de macaroni met de bloemkoolroosjes 7 minuten en giet af.\n3. Roer in een pan de kookroom met melk en geraspte kaas tot een gladde saus.\n4. Meng door de macaroni, schep in een ovenschaal, bestrooi met paneermeel en bak 18 minuten goudbruin.",
            ingredients = listOf(
                IngredientItem(name = "Macaroni", amount = 350.0, unit = "g", category = AisleCategory.PANTRY),
                IngredientItem(name = "Bloemkool", amount = 400.0, unit = "g", category = AisleCategory.PRODUCE),
                IngredientItem(name = "Volle melk", amount = 250.0, unit = "ml", category = AisleCategory.DAIRY),
                IngredientItem(name = "Kookroom", amount = 200.0, unit = "ml", category = AisleCategory.DAIRY),
                IngredientItem(name = "Geraspte kaas", amount = 175.0, unit = "g", category = AisleCategory.DAIRY),
                IngredientItem(name = "Paneermeel", amount = 3.0, unit = "el", category = AisleCategory.BAKERY)
            )
        ),
        SeedRecipe(
            title = "Lasagne bolognese met courgette & wortel",
            prepMinutes = 45,
            notes = "Ideaal voor het weekend; de kinderen vinden de zachte saus heerlijk.",
            instructions = "1. Verwarm de oven voor op 190 °C.\n2. Snipper de ui, rasp de wortel en snijd de courgette en cherrytomaten klein.\n3. Rul het gehakt met ui, wortel en courgette; voeg tomatenblokjes, cherrytomaten en Italiaanse kruiden toe en sudder 10 minuten.\n4. Bouw laagjes lasagnebladen en saus in een ovenschaal, dek af met mozzarella en bak 25–30 minuten.",
            ingredients = listOf(
                IngredientItem(name = "Lasagnebladen", amount = 250.0, unit = "g", category = AisleCategory.PANTRY),
                IngredientItem(name = "Rundergehakt", amount = 450.0, unit = "g", category = AisleCategory.PROTEIN),
                IngredientItem(name = "Courgette", amount = 1.0, unit = "stuk", category = AisleCategory.PRODUCE),
                IngredientItem(name = "Wortel", amount = 2.0, unit = "stuks", category = AisleCategory.PRODUCE),
                IngredientItem(name = "Ui", amount = 1.0, unit = "stuk", category = AisleCategory.PRODUCE),
                IngredientItem(name = "Cherrytomaten", amount = 200.0, unit = "g", category = AisleCategory.PRODUCE),
                IngredientItem(name = "Tomatenblokjes", amount = 400.0, unit = "g", category = AisleCategory.PANTRY),
                IngredientItem(name = "Mozzarella", amount = 125.0, unit = "g", category = AisleCategory.DAIRY),
                IngredientItem(name = "Italiaanse kruiden", amount = 2.0, unit = "tl", category = AisleCategory.PANTRY)
            )
        ),
        SeedRecipe(
            title = "Aardappel-ovenschotel met gehaktballetjes",
            prepMinutes = 40,
            notes = "Echt comfortfood voor koude dagen. Lekker met appelmoes erbij.",
            instructions = "1. Verwarm de oven voor op 200 °C.\n2. Snijd de paprika in blokjes en meng met aardappelschijfjes en gehaktballetjes in een ovenschaal.\n3. Schenk de kookroom erover en bestrooi royaal met geraspte kaas.\n4. Bak 28–30 minuten tot de balletjes gaar zijn en de bovenkant goudbruin kleurt.",
            ingredients = listOf(
                IngredientItem(name = "Voorgekookte aardappelschijfjes", amount = 700.0, unit = "g", category = AisleCategory.PRODUCE),
                IngredientItem(name = "Mini gehaktballetjes", amount = 400.0, unit = "g", category = AisleCategory.PROTEIN),
                IngredientItem(name = "Paprika", amount = 1.0, unit = "stuk", category = AisleCategory.PRODUCE),
                IngredientItem(name = "Kookroom", amount = 200.0, unit = "ml", category = AisleCategory.DAIRY),
                IngredientItem(name = "Geraspte kaas", amount = 100.0, unit = "g", category = AisleCategory.DAIRY),
                IngredientItem(name = "Appelmoes", amount = 1.0, unit = "pot", category = AisleCategory.PANTRY)
            )
        ),
        SeedRecipe(
            title = "Krieltjesplaat met broccoli, bloemkool & kip",
            prepMinutes = 30,
            notes = "Alles samen op één bakplaat, dus bijna geen afwas!",
            instructions = "1. Verwarm de oven voor op 200 °C.\n2. Verdeel de krieltjes, broccoliroosjes, bloemkool en wortelplakjes met kipfiletblokjes over een bakplaat.\n3. Schep om met olijfolie, mild paprikapoeder en een snuf zout.\n4. Rooster 25 minuten en serveer met een frisse yoghurt-knoflookdip.",
            ingredients = listOf(
                IngredientItem(name = "Krieltjes", amount = 600.0, unit = "g", category = AisleCategory.PRODUCE),
                IngredientItem(name = "Broccoli", amount = 300.0, unit = "g", category = AisleCategory.PRODUCE),
                IngredientItem(name = "Bloemkool", amount = 300.0, unit = "g", category = AisleCategory.PRODUCE),
                IngredientItem(name = "Wortel", amount = 2.0, unit = "stuks", category = AisleCategory.PRODUCE),
                IngredientItem(name = "Kipfiletblokjes", amount = 400.0, unit = "g", category = AisleCategory.PROTEIN),
                IngredientItem(name = "Yoghurt", amount = 150.0, unit = "g", category = AisleCategory.DAIRY),
                IngredientItem(name = "Knoflook", amount = 1.0, unit = "teen", category = AisleCategory.PRODUCE),
                IngredientItem(name = "Olijfolie", amount = 2.0, unit = "el", category = AisleCategory.PANTRY)
            )
        )
    )
}
