package io.appfactory.veilcam

import android.content.Context
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isSelected
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import io.appfactory.veilcam.platform.DistributionInfo
import io.appfactory.veilcam.ui.AppRoot
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class AppRootUiTest {
    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var container: AppContainer

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        container = AppContainer(context)
    }

    @After
    fun tearDown() {
        container.close()
    }

    @Test
    fun initialRenderDisplaysStudioEmptyTrayAndFourNavigationTabs() {
        composeRule.setContent {
            AppRoot(containerOverride = container)
        }

        composeRule.onNodeWithText("VeilCam").assertIsDisplayed()
        composeRule.onNodeWithText("Pick Photo from Device").assertIsDisplayed()
        composeRule.onNodeWithText("Sample Lab").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Studio").assertIsDisplayed()
        composeRule.onNodeWithText("Batch & Video").assertIsDisplayed()
        composeRule.onNodeWithText("Vault").assertIsDisplayed()
        composeRule.onNodeWithText("Settings").assertIsDisplayed()
    }

    @Test
    fun navigatingToVaultDisplaysSeededPresets() {
        composeRule.setContent {
            AppRoot(containerOverride = container)
        }

        composeRule.onNodeWithText("Vault").performClick()
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithText("Audit Vault").fetchSemanticsNodes().isNotEmpty()
        }

        composeRule
            .onNode(hasScrollToNodeAction())
            .performScrollToNode(hasText("Social Share (Faces + GPS)"))
        composeRule.onNodeWithText("Social Share (Faces + GPS)").assertIsDisplayed()
        composeRule
            .onNode(hasScrollToNodeAction())
            .performScrollToNode(hasText("Marketplace Safe"))
        composeRule.onNodeWithText("Marketplace Safe").assertIsDisplayed()
    }

    @Test
    fun navigatingToSettingsTogglesProPreviewAndFreeTier() {
        composeRule.setContent {
            AppRoot(containerOverride = container)
        }

        composeRule.onNodeWithText("Settings").performClick()
        composeRule.onNodeWithText("Tier & Pro Preview").assertIsDisplayed()

        composeRule.onNodeWithText("Pro Preview").performClick()
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule
                .onAllNodes(hasText("Pro Preview") and isSelected())
                .fetchSemanticsNodes()
                .isNotEmpty()
        }
        composeRule.onNodeWithText("Pro Preview").assertIsSelected()

        composeRule.onNodeWithText("Free Tier").performClick()
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule
                .onAllNodes(hasText("Free Tier") and isSelected())
                .fetchSemanticsNodes()
                .isNotEmpty()
        }
        composeRule.onNodeWithText("Free Tier").assertIsSelected()
    }

    @Test
    fun navigatingToBatchAndVideoTogglesPipelineModes() {
        composeRule.setContent {
            AppRoot(containerOverride = container)
        }

        composeRule.onNodeWithText("Batch & Video").performClick()
        composeRule.onNodeWithText("Multi-Photo Queue").performScrollTo().assertIsDisplayed()

        composeRule.onNodeWithText("MP4 Video Veil").performScrollTo().performClick()
        composeRule.waitUntil(timeoutMillis = 3_000) {
            composeRule
                .onAllNodesWithText("Local MP4 Frame Redaction")
                .fetchSemanticsNodes()
                .isNotEmpty()
        }
        composeRule.onNodeWithText("Local MP4 Frame Redaction").performScrollTo().assertIsDisplayed()

        composeRule.onNodeWithText("Batch (Up to 50)").performScrollTo().performClick()
        composeRule.waitUntil(timeoutMillis = 3_000) {
            composeRule
                .onAllNodesWithText("Multi-Photo Queue")
                .fetchSemanticsNodes()
                .isNotEmpty()
        }
        composeRule.onNodeWithText("Multi-Photo Queue").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun clickingSampleLabLoadsWorkbenchAndOpensMetadataDiffSheet() {
        composeRule.setContent {
            AppRoot(containerOverride = container)
        }

        composeRule.onNodeWithText("Sample Lab").performScrollTo().performClick()

        composeRule.waitUntil(timeoutMillis = 10_000) {
            val hasExport =
                composeRule
                    .onAllNodesWithText("Clean & Forward")
                    .fetchSemanticsNodes()
                    .isNotEmpty()
            val hasExifLeaks =
                composeRule
                    .onAllNodesWithText("EXIF LEAKS", substring = true)
                    .fetchSemanticsNodes()
                    .isNotEmpty()
            hasExport && hasExifLeaks
        }

        composeRule.onNodeWithText("Clean & Forward").assertIsDisplayed()
        composeRule.onNodeWithText("EXIF LEAKS", substring = true).assertIsDisplayed()
        composeRule.onNodeWithText("EXIF LEAKS", substring = true).performClick()

        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule
                .onAllNodesWithText("Before -> After Metadata Diff")
                .fetchSemanticsNodes()
                .isNotEmpty()
        }
        composeRule.onNodeWithText("Before -> After Metadata Diff").assertIsDisplayed()
    }

    @Test
    fun settingsShowsPrivacyPolicyDialogAndAccountDeletionControls() {
        composeRule.setContent {
            AppRoot(containerOverride = container)
        }

        composeRule.onNodeWithText("Settings").performClick()
        composeRule.onNodeWithText("Privacy Policy").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Web Privacy Policy").performScrollTo().assertIsDisplayed()

        composeRule.onNodeWithText("Privacy Policy").performClick()
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule
                .onAllNodesWithText("VeilCam Privacy Policy")
                .fetchSemanticsNodes()
                .isNotEmpty()
        }
        composeRule.onNodeWithText("VeilCam Privacy Policy").assertIsDisplayed()
        composeRule.onNodeWithText("Cancel").performClick()

        if (!DistributionInfo.IS_FOSS) {
            composeRule.onNodeWithText("Delete Account Portal").performScrollTo().assertIsDisplayed()
            composeRule.onNodeWithText("Sign in with Google (Optional)").performScrollTo().performClick()
            composeRule.waitUntil(timeoutMillis = 5_000) {
                composeRule
                    .onAllNodesWithText("Delete Account")
                    .fetchSemanticsNodes()
                    .isNotEmpty()
            }
            composeRule.onNodeWithText("Delete Account").performScrollTo().performClick()
            composeRule.waitUntil(timeoutMillis = 5_000) {
                composeRule
                    .onAllNodesWithText("Delete Cloud Account & Sync Data?")
                    .fetchSemanticsNodes()
                    .isNotEmpty()
            }
            composeRule.onNodeWithText("Delete Permanently").performClick()
            composeRule.waitUntil(timeoutMillis = 5_000) {
                composeRule
                    .onAllNodesWithText("Cloud account and synced metadata deleted.")
                    .fetchSemanticsNodes()
                    .isNotEmpty()
            }
            composeRule.onNodeWithText("Cloud account and synced metadata deleted.").assertIsDisplayed()
        }
    }

    @Test
    fun studioWorkbenchButtonsExecuteRealRedactionProUnlockAndSaveClean() {
        composeRule.setContent {
            AppRoot(containerOverride = container)
        }

        composeRule.onNodeWithText("Sample Lab").performScrollTo().performClick()
        composeRule.waitUntil(timeoutMillis = 10_000) {
            composeRule.onAllNodesWithText("Clean & Forward").fetchSemanticsNodes().isNotEmpty()
        }

        composeRule.onNodeWithText("Blur").performScrollTo().performClick()
        composeRule.onNodeWithText("Blackout").performScrollTo().performClick()
        composeRule.onNodeWithText("+ Draw Box").performScrollTo().performClick()
        composeRule.onNodeWithText("Drawing Box").assertIsDisplayed()

        composeRule.onNodeWithText("Plates · PRO").performScrollTo().performClick()
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithText("VeilCam Pro Studio").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule
            .onNodeWithText("Enable Pro Preview (Free QA Mode)")
            .performSemanticsAction(SemanticsActions.OnClick)
        composeRule.waitUntil(timeoutMillis = 10_000) {
            composeRule.onAllNodesWithText("Plates").fetchSemanticsNodes().isNotEmpty()
        }

        composeRule.onNodeWithText("Plates").performScrollTo().performClick()
        composeRule.onNodeWithText("Save Clean").performClick()
        composeRule.waitUntil(timeoutMillis = 10_000) {
            composeRule
                .onAllNodesWithText("Scrubbed", substring = true)
                .fetchSemanticsNodes()
                .isNotEmpty()
        }

        composeRule.onNodeWithContentDescription("Close photo").performClick()
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule
                .onAllNodesWithText("Pick Photo from Device")
                .fetchSemanticsNodes()
                .isNotEmpty()
        }

        composeRule.onNodeWithText("Vault").performClick()
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithText("Audit Vault").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule
            .onNode(hasScrollToNodeAction())
            .performScrollToNode(hasText("Sample_Street_Receipt.jpg"))
        composeRule.onNodeWithText("Sample_Street_Receipt.jpg").assertIsDisplayed()
    }

    @Test
    fun vaultNewPresetDialogCreatesActivatesAndDeletesCustomPreset() {
        composeRule.setContent {
            AppRoot(containerOverride = container)
        }

        composeRule.onNodeWithText("Vault").performClick()
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithText("Audit Vault").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule
            .onNode(hasScrollToNodeAction())
            .performScrollToNode(hasText("New Preset"))
        composeRule.onNodeWithText("New Preset").performClick()
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithText("New Redaction Preset").fetchSemanticsNodes().isNotEmpty()
        }

        composeRule.onNode(hasSetTextAction()).performTextInput("QA Street")
        composeRule.onNodeWithText("Save Preset").performClick()
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithText("New Redaction Preset").fetchSemanticsNodes().isEmpty()
        }
        composeRule
            .onNode(hasScrollToNodeAction())
            .performScrollToNode(hasText("Audit Vault"))
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithText("Saved preset 'QA Street'.").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule
            .onNode(hasScrollToNodeAction())
            .performScrollToNode(hasContentDescription("Delete preset QA Street"))
        composeRule.onNodeWithText("QA Street").assertIsDisplayed()

        composeRule.onNodeWithContentDescription("Delete preset QA Street").performClick()
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithContentDescription("Delete preset QA Street").fetchSemanticsNodes().isEmpty()
        }
    }
}
