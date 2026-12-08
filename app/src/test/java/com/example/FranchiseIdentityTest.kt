package com.example

import android.app.Application
import android.content.Context
import android.os.Looper
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeUp
import androidx.test.core.app.ApplicationProvider
import com.example.data.InitialLeagueData
import com.example.data.LeagueRepository
import com.example.model.FranchiseIdentityEngine
import com.example.model.OwnershipType
import com.example.model.SportType
import com.example.ui.screens.FranchisesScreen
import com.example.ui.screens.MarketsScreen
import com.example.ui.theme.MyApplicationTheme
import com.example.viewmodel.LeagueViewModel
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config
import kotlin.random.Random

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class FranchiseIdentityTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun brandPaletteHas66UniqueColorsAndDistinctPairs() {
        val palette = FranchiseIdentityEngine.brandColorPalette
        assertEquals(66, palette.size)
        assertEquals(66, palette.map { it.id }.distinct().size)
        assertEquals(66, palette.map { it.name }.distinct().size)
        assertEquals(66, palette.map { it.hex }.distinct().size)

        palette.forEach { option ->
            val defaultSecondary = FranchiseIdentityEngine.defaultSecondaryFor(option.hex)
            assertNotEquals(
                "Default secondary for ${option.name} must be different from primary",
                option.hex,
                defaultSecondary
            )
            val (normP, normS) = FranchiseIdentityEngine.normalizeColorPair(option.hex, option.hex)
            assertEquals(option.hex, normP)
            assertNotEquals(normP, normS)
        }

        val rng = Random(42)
        repeat(66) {
            val (p, s) = FranchiseIdentityEngine.generateRandomColorPair(random = rng)
            assertNotEquals(p, s)
            assertTrue(palette.any { it.hex == p })
            assertTrue(palette.any { it.hex == s })
        }

        val familyById = mapOf(
            "color_midnight_navy" to 0, "color_admiral_blue" to 0, "color_deep_royal" to 0,
            "color_electric_blue" to 0, "color_sapphire_rush" to 0, "color_pacific_blue" to 0,
            "color_cerulean_sky" to 0, "color_powder_blue" to 0, "color_glacier_blue" to 0,
            "color_cyan_pulse" to 0, "color_arctic_aqua" to 0, "color_periwinkle_storm" to 0,
            "color_deep_evergreen" to 1, "color_miami_aqua" to 1, "color_harbor_teal" to 1,
            "color_emerald_green" to 1, "color_forest_pine" to 1, "color_kelly_green" to 1,
            "color_seafoam_jade" to 1, "color_ice_mint" to 1, "color_olive_tactical" to 1,
            "color_volt_lime" to 1, "color_neon_chartreuse" to 1,
            "color_vintage_cream" to 2, "color_canary_yellow" to 2, "color_championship_gold" to 2,
            "color_saffron_gold" to 2, "color_electric_amber" to 2, "color_vegas_bronze" to 2,
            "color_burnished_gold" to 2, "color_tangerine_blast" to 2, "color_blazing_orange" to 2,
            "color_burnt_orange" to 2, "color_terracotta_clay" to 2,
            "color_oxblood_maroon" to 3, "color_burgundy_wine" to 3, "color_cardinal_red" to 3,
            "color_crimson_red" to 3, "color_flame_vermilion" to 3, "color_scarlet_rose" to 3,
            "color_sunset_coral" to 4, "color_cherry_blush" to 4, "color_miami_pink" to 4,
            "color_magenta_flare" to 4, "color_raspberry_plum" to 4, "color_hot_fuchsia" to 4,
            "color_orchid_pink" to 4,
            "color_deep_plum" to 5, "color_imperial_purple" to 5, "color_ultraviolet_blue" to 5,
            "color_indigo_surge" to 5, "color_violet_neon" to 5, "color_majestic_violet" to 5,
            "color_royal_amethyst" to 5, "color_electric_lavender" to 5,
            "color_espresso_umber" to 6, "color_saddle_brown" to 6, "color_heritage_copper" to 6,
            "color_sandstone_tan" to 6, "color_onyx_black" to 6, "color_charcoal_iron" to 6,
            "color_graphite_smoke" to 6, "color_steel_slate" to 6, "color_champagne_pewter" to 6,
            "color_platinum_silver" to 6, "color_frost_white" to 6
        )
        val groupIndices = palette.map { familyById.getValue(it.id) }
        assertEquals(groupIndices.sorted(), groupIndices)
    }

    @Test
    fun realisticNicknameGeneratorAvoidsExistingAndCurrentNicknames() {
        val existing = InitialLeagueData.getInitialFranchises(SportType.BASKETBALL)
        val existingSet = existing.map { it.nickname.lowercase() }.toSet()
        val londonCity = InitialLeagueData.getDefaultCities().first { it.name == "London" }
        val rng = Random(99)

        val generated = mutableListOf<String>()
        var previous: String? = null
        repeat(20) {
            val next = FranchiseIdentityEngine.generateRandomRealisticNickname(
                city = londonCity,
                existingFranchises = existing,
                sportType = SportType.BASKETBALL,
                excludeNickname = previous,
                random = rng
            )
            assertTrue(next.isNotBlank())
            assertTrue("Should not collide with active franchise nicknames", next.lowercase() !in existingSet)
            if (previous != null) {
                assertNotEquals("Consecutive rolls should vary nickname", previous.lowercase(), next.lowercase())
            }
            generated.add(next)
            previous = next
        }
        assertTrue("Multiple rolls should produce variety", generated.distinct().size >= 5)
    }

    @Test
    fun viewModelAndRepositoryPersistDualColorsAndRebranding() {
        val context = ApplicationProvider.getApplicationContext<Context>() as Application
        val vm = LeagueViewModel(context)
        Shadows.shadowOf(Looper.getMainLooper()).idle()

        val targetCity = vm.uiState.value.cities.first { !it.hasFranchise }
        val randomNick = vm.generateRandomFranchiseNickname(targetCity.id)
        assertTrue(randomNick.isNotBlank())

        val colorA = FranchiseIdentityEngine.brandColorPalette[35].hex
        val colorB = FranchiseIdentityEngine.brandColorPalette[62].hex
        vm.expandLeague(
            targetCityId = targetCity.id,
            nickname = randomNick,
            colorHex = colorA,
            ownershipType = OwnershipType.SOVEREIGN_SYNDICATE,
            secondaryColorHex = colorB
        )
        Shadows.shadowOf(Looper.getMainLooper()).idle()

        val newFranchise = vm.uiState.value.franchises.first { it.cityId == targetCity.id }
        assertEquals(randomNick, newFranchise.nickname)
        assertEquals(colorA, newFranchise.colorHex)
        assertEquals(colorB, newFranchise.secondaryColorHex)

        // Update existing franchise with two new distinct colors and verify save/reload round-trip
        val updatedNick = vm.generateRandomFranchiseNickname(targetCity.id, excludeNickname = randomNick)
        val newPrimary = FranchiseIdentityEngine.brandColorPalette[2].hex
        val newSecondary = FranchiseIdentityEngine.brandColorPalette[65].hex
        val (ok, _) = vm.updateFranchiseIdentity(
            franchiseId = newFranchise.id,
            newNickname = updatedNick,
            primaryColorHex = newPrimary,
            secondaryColorHex = newSecondary
        )
        assertTrue(ok)
        Shadows.shadowOf(Looper.getMainLooper()).idle()

        val repo = LeagueRepository(context)
        val s = vm.uiState.value
        runBlocking {
            kotlinx.coroutines.delay(150)
            repo.saveLeague(
                leagueName = s.leagueName,
                sportType = s.sportType,
                commissionerBackground = s.commissionerBackground,
                currentYear = s.currentYear,
                currentWeek = s.currentWeek,
                seasonPhase = s.seasonPhase,
                cashReservesMillions = s.cashReservesMillions,
                leagueValuationMillions = s.leagueValuationMillions,
                leagueIntegrityScore = s.leagueIntegrityScore,
                competitiveParityScore = s.competitiveParityScore,
                unionAgreement = s.unionAgreement,
                activeBroadcast = s.activeBroadcast,
                franchises = s.franchises,
                cities = s.cities,
                campaigns = s.campaigns,
                history = s.valuationHistory,
                newsFeed = s.recentNews,
                ruleBook = s.ruleBook
            )
            val savedEntity = repo.loadLeague()
            assertNotNull(savedEntity)
            val restored = repo.deserializeFranchises(savedEntity!!.franchisesJson, s.currentYear)
            val restoredTeam = restored.first { it.id == newFranchise.id }
            assertEquals(updatedNick, restoredTeam.nickname)
            assertEquals(newPrimary, restoredTeam.colorHex)
            assertEquals(newSecondary, restoredTeam.secondaryColorHex)
            assertNotEquals(restoredTeam.colorHex, restoredTeam.secondaryColorHex)
        }
    }

    @Test
    fun marketsScreenExpansionModalRandomNicknameAnd66ColorDualPickerUi() {
        val context = ApplicationProvider.getApplicationContext<Context>() as Application
        val vm = LeagueViewModel(context)

        composeTestRule.setContent {
            val uiState by vm.uiState.collectAsState()
            MyApplicationTheme {
                MarketsScreen(uiState = uiState, viewModel = vm)
            }
        }
        composeTestRule.waitForIdle()

        // Open Expansion Ratification Modal via top Expansion Committee button
        composeTestRule.onNodeWithTag("btn_open_expansion_draft_hub").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("expansion_ratification_modal").assertIsDisplayed()

        // Verify all 66 swatches render in the 11x6 grid
        composeTestRule.onNodeWithTag("grid_franchise_66_colors").performScrollTo()
        for (i in 0 until 66) {
            composeTestRule.onNodeWithTag("brand_color_swatch_$i").performScrollTo().assertIsDisplayed()
        }

        // Test random realistic nickname generation button
        composeTestRule.onNodeWithTag("input_franchise_nickname").performScrollTo()
        val initialNick = composeTestRule.onNodeWithTag("input_franchise_nickname")
            .fetchSemanticsNode()
            .config[SemanticsProperties.EditableText]
            .text
        assertTrue(initialNick.isNotBlank())

        composeTestRule.onNodeWithTag("btn_randomize_nickname").performClick()
        composeTestRule.waitForIdle()
        val randomizedNick = composeTestRule.onNodeWithTag("input_franchise_nickname")
            .fetchSemanticsNode()
            .config[SemanticsProperties.EditableText]
            .text
        assertTrue(randomizedNick.isNotBlank())
        assertNotEquals(initialNick, randomizedNick)

        // Pick 2 different colors out of the 66 options (swatch 42 Primary, swatch 65 Secondary)
        composeTestRule.onNodeWithTag("slot_primary_color").performScrollTo().performClick()
        composeTestRule.onNodeWithTag("brand_color_swatch_42").performScrollTo().performClick()
        composeTestRule.onNodeWithTag("slot_secondary_color").performScrollTo().performClick()
        composeTestRule.onNodeWithTag("brand_color_swatch_65").performScrollTo().performClick()

        // Selecting Primary swatch equal to active Secondary should swap rather than collide
        composeTestRule.onNodeWithTag("slot_primary_color").performScrollTo().performClick()
        composeTestRule.onNodeWithTag("brand_color_swatch_65").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        // Now Primary = swatch 65, Secondary = swatch 42; confirm ratification
        composeTestRule.onNodeWithTag("btn_confirm_ratification").performScrollTo().performClick()
        composeTestRule.waitForIdle()

        val chartered = vm.uiState.value.franchises.last()
        assertEquals(randomizedNick, chartered.nickname)
        assertEquals(FranchiseIdentityEngine.brandColorPalette[65].hex, chartered.colorHex)
        assertEquals(FranchiseIdentityEngine.brandColorPalette[42].hex, chartered.secondaryColorHex)
        assertNotEquals(chartered.colorHex, chartered.secondaryColorHex)
    }

    @Test
    fun franchisesScreenCustomizeDialogAllowsRandomNicknameAndTwoColors() {
        val context = ApplicationProvider.getApplicationContext<Context>() as Application
        val vm = LeagueViewModel(context)
        val firstTeam = vm.uiState.value.franchises.first()
        val originalNick = firstTeam.nickname

        composeTestRule.setContent {
            val uiState by vm.uiState.collectAsState()
            MyApplicationTheme {
                FranchisesScreen(uiState = uiState, viewModel = vm)
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("franchises_screen_content")
            .performScrollToNode(hasTestTag("btn_customize_franchise_${firstTeam.id}"))
        for (attempt in 0 until 8) {
            val isVisible = runCatching {
                composeTestRule.onNodeWithTag("btn_customize_franchise_${firstTeam.id}").assertIsDisplayed()
                true
            }.getOrDefault(false)
            if (isVisible) break
            composeTestRule.onNodeWithTag("franchises_screen_content")
                .performTouchInput { swipeUp(startY = bottom * 0.75f, endY = bottom * 0.35f) }
            composeTestRule.waitForIdle()
        }
        // Nudge slightly more so the full 48dp button center is inside viewport
        composeTestRule.onNodeWithTag("franchises_screen_content")
            .performTouchInput { swipeUp(startY = centerY, endY = centerY - 80f) }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("btn_customize_franchise_${firstTeam.id}").performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("franchise_identity_modal").assertIsDisplayed()
        composeTestRule.onNodeWithTag("btn_randomize_nickname").performScrollTo().performClick()
        composeTestRule.waitForIdle()

        val rolledNick = composeTestRule.onNodeWithTag("input_franchise_nickname")
            .fetchSemanticsNode()
            .config[SemanticsProperties.EditableText]
            .text
        assertNotEquals(originalNick, rolledNick)

        composeTestRule.onNodeWithTag("slot_primary_color").performScrollTo().performClick()
        composeTestRule.onNodeWithTag("brand_color_swatch_33").performScrollTo().performClick()
        composeTestRule.onNodeWithTag("slot_secondary_color").performScrollTo().performClick()
        composeTestRule.onNodeWithTag("brand_color_swatch_58").performScrollTo().performClick()

        composeTestRule.onNodeWithTag("btn_save_franchise_identity").performScrollTo().performClick()
        composeTestRule.waitForIdle()

        val updated = vm.uiState.value.franchises.first { it.id == firstTeam.id }
        assertEquals(rolledNick, updated.nickname)
        assertEquals(FranchiseIdentityEngine.brandColorPalette[33].hex, updated.colorHex)
        assertEquals(FranchiseIdentityEngine.brandColorPalette[58].hex, updated.secondaryColorHex)
    }
}
