package cz.guardian.android.robo

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import cz.guardian.android.MainActivity
import org.junit.Rule
import cz.guardian.android.data.GuardianDb
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.SQLiteMode
import org.robolectric.annotation.GraphicsMode

/** Projde onboarding a všechny záložky – ověřuje, že žádná obrazovka nespadne. */
@RunWith(RobolectricTestRunner::class)
@SQLiteMode(SQLiteMode.Mode.LEGACY)
@GraphicsMode(GraphicsMode.Mode.LEGACY)
@Config(sdk = [26, 33])
class UiSmokeTest {
    @Before fun resetDbBefore() = GuardianDb.resetForTests()
    @After fun resetDbAfter() = GuardianDb.resetForTests()

    @get:Rule val rule = createAndroidComposeRule<MainActivity>()

    private fun startApp() {
        if (rule.onAllNodesWithText("Rozumím, spustit první kontrolu").fetchSemanticsNodes().isNotEmpty())
            rule.onNodeWithText("Rozumím, spustit první kontrolu").performScrollTo().performClick()
    }

    private fun waitForScan() {
        rule.waitUntil(60_000) { rule.onAllNodesWithText("Z čeho se skóre skládá").fetchSemanticsNodes().isNotEmpty() }
    }

    @Test
    fun onboardingAndAllTabs() {
        startApp()
        waitForScan()
        rule.onNodeWithText("Bezpečnostní skóre").assertIsDisplayed()
        rule.onNodeWithText("Z čeho se skóre skládá").performScrollTo().performClick()

        rule.onNodeWithText("Kontroly").performClick()
        rule.onNodeWithText("Znovu zkontrolovat").assertIsDisplayed()
        rule.onNode(hasScrollToNodeAction()).performScrollToNode(hasText("Zámek obrazovky"))
        rule.onNodeWithText("Zámek obrazovky").performClick()
        rule.onNodeWithText("Co se kontroluje").assertIsDisplayed()
        rule.activityRule.scenario.onActivity { it.onBackPressedDispatcher.onBackPressed() }

        rule.onNodeWithText("Přístupy").performClick()
        rule.onNodeWithText("Centrum přístupů třetích osob").assertIsDisplayed()
        rule.onNodeWithText("Přesměrování hovorů (kontrolní kódy)").performScrollTo().performClick()
        rule.onNodeWithText("*#21#").performScrollTo().assertIsDisplayed()
        rule.onNodeWithText("Zkontrolováno – vše v pořádku").performScrollTo().performClick()
        rule.activityRule.scenario.onActivity { it.onBackPressedDispatcher.onBackPressed() }

        rule.onNodeWithText("Aplikace").performClick()
        rule.onNodeWithText("Aplikace s citlivými oprávněními").assertIsDisplayed()

        rule.onNodeWithText("Historie").performClick()
        rule.onNodeWithText("Historie a protokol").assertIsDisplayed()

        rule.onNodeWithText("Domů").performClick()
        rule.onNodeWithContentDescription("Nastavení").performClick()
        rule.onNodeWithText("Zkontrolovat aktualizace").performScrollTo().assertIsDisplayed()
        rule.onNodeWithText("Přísný dohled").performScrollTo().performClick()
        rule.onNodeWithText("Guardian nic neodesílá").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun protectionScreens() {
        startApp()
        waitForScan()
        rule.onNodeWithText("Aktivní ochrana: 0 ze 4").performScrollTo().performClick()
        rule.onNodeWithText("1. Hlídání nových přihlášení").assertIsDisplayed()
        rule.onNodeWithText("Otevřít firewall").performScrollTo().performClick()
        rule.onNodeWithText("Zapnout firewall").assertIsDisplayed()
        rule.onNodeWithText("Režim uzamčení").performScrollTo().assertIsDisplayed()
        rule.activityRule.scenario.onActivity { it.onBackPressedDispatcher.onBackPressed() }
        rule.onNodeWithText("Spustit průvodce").performScrollTo().performClick()
        rule.onNodeWithText("Krok 0: Je telefon čistý?").assertIsDisplayed()
        rule.onNodeWithText("Změň heslo k účtu Google").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun identityModule() {
        startApp()
        waitForScan()
        rule.onNodeWithText("B. OCHRANA DIGITÁLNÍ IDENTITY").performScrollTo().assertIsDisplayed()
        rule.onNodeWithText("Identita").performClick()
        rule.onNodeWithText("Budu prověřovat pouze své vlastní údaje").performScrollTo().performClick()
        rule.onNodeWithText("Začít").performScrollTo().performClick()
        rule.waitUntil(5_000) { rule.onAllNodesWithText("Zkontrolovat moje telefonní číslo").fetchSemanticsNodes().isNotEmpty() }
        rule.onNodeWithText("Zkontrolovat moje telefonní číslo").performScrollTo().performClick()
        rule.onNodeWithText("Nejdřív zadej telefonní číslo").assertIsDisplayed()
        rule.onNode(androidx.compose.ui.test.hasSetTextAction()).performTextInput("777123456")
        rule.onNodeWithText("Uložit").performClick()
        rule.waitUntil(5_000) { rule.onAllNodesWithText("Hledané varianty zápisu").fetchSemanticsNodes().isNotEmpty() }
        rule.onNodeWithText("• +420 777 123 456").performScrollTo().assertIsDisplayed()
        rule.onNodeWithText("Weby pro vyhledávání osob").performScrollTo().assertIsDisplayed()
        rule.onNodeWithText("Přidat nález").performScrollTo().performClick()
        rule.onNodeWithText("Nový nález").assertIsDisplayed()
        rule.activityRule.scenario.onActivity { it.onBackPressedDispatcher.onBackPressed() }
        rule.activityRule.scenario.onActivity { it.onBackPressedDispatcher.onBackPressed() }
        rule.onNodeWithText("Služby typu ClarityCheck").performScrollTo().performClick()
        rule.onNodeWithText("ClarityCheck").performScrollTo().performClick()
        rule.onNodeWithText("Připravit žádost o odstranění").performScrollTo().performClick()
        rule.onNodeWithText("Text žádosti (můžeš upravit)").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun sharedLinkOpensNewFinding() {
        startApp()
        waitForScan()
        rule.activityRule.scenario.onActivity {
            it.handle(android.content.Intent(android.content.Intent.ACTION_SEND).setType("text/plain")
                .putExtra(android.content.Intent.EXTRA_TEXT, "https://www.claritycheck.com/x"))
        }
        rule.waitUntil(5_000) { rule.onAllNodesWithText("Nový nález").fetchSemanticsNodes().isNotEmpty() }
        rule.onNodeWithText("Odkaz převzat ze sdílení. Doplň, co jsi na stránce skutečně viděl/a.").assertIsDisplayed()
    }
}
