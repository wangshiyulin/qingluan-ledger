package com.qingluan.ledger

import androidx.compose.ui.test.*
import org.junit.*
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.*

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class LaunchTest : LedgerScenarios() {
    override fun verifyReceiptPicker() {
        compose.onNodeWithContentDescription("选择票据").clickNode()
        val launched =
            org.robolectric.Shadows.shadowOf(compose.activity).nextStartedActivityForResult
        assert(launched != null)
        assert(
            launched.intent.action in
                setOf(
                    "android.provider.action.PICK_IMAGES",
                    "android.intent.action.OPEN_DOCUMENT",
                    "androidx.activity.result.contract.action.PICK_IMAGES",
                )
        )
    }

    @Test
    @Config(sdk = [36])
    override fun requestedLayoutProfileAndMixedCurrency() =
        super.requestedLayoutProfileAndMixedCurrency()

    @Test
    // Exercise the theme selection in night mode. Robolectric PixelCopy draws off the UI thread.
    @Config(sdk = [36], qualifiers = "night")
    override fun swipeEditAndThemeDialog() = super.swipeEditAndThemeDialog()

    @Test
    @Config(sdk = [36])
    override fun freeDragAcrossRowsAndExpandedIcons() = super.freeDragAcrossRowsAndExpandedIcons()

    @Test
    @Config(sdk = [36])
    override fun filterOpensBottomDateWheels() = super.filterOpensBottomDateWheels()

    @Test
    @Config(sdk = [36])
    override fun outsideSearchAndTwoTypeFilters() = super.outsideSearchAndTwoTypeFilters()

    @Test
    @Config(sdk = [36])
    override fun screenshotCategorySectionsAndDataLabels() =
        super.screenshotCategorySectionsAndDataLabels()

    @Test
    @Config(sdk = [36])
    override fun fontThemeExportAndProgressiveRows() = super.fontThemeExportAndProgressiveRows()

    @Test
    @Config(sdk = [36])
    override fun compactPreferencesImportFormatsAndLargerButton() =
        super.compactPreferencesImportFormatsAndLargerButton()

    @Test
    @Config(sdk = [36])
    override fun balanceDialogPastelGridAndLargerFab() = super.balanceDialogPastelGridAndLargerFab()

    @Test
    @Config(sdk = [36])
    override fun experienceBatchManagementAndTransferUi() =
        super.experienceBatchManagementAndTransferUi()

    @Test
    @Config(sdk = [36])
    override fun aboutRootSettingsAndRightSideSelection() =
        super.aboutRootSettingsAndRightSideSelection()

    @Test
    @Config(sdk = [36])
    override fun releaseLayoutReceiptAndMenuCleanup() = super.releaseLayoutReceiptAndMenuCleanup()

    @Test
    @Config(sdk = [36])
    override fun inlineSelectionReplaceAmountAndSyncProposal() =
        super.inlineSelectionReplaceAmountAndSyncProposal()

    @Test
    @Config(sdk = [36])
    override fun customFontsMigrationEntryAndPageMotion() =
        super.customFontsMigrationEntryAndPageMotion()

    @Test
    @Config(sdk = [36])
    override fun floatingSelectionPreservesRowsAndWebDavForm() =
        super.floatingSelectionPreservesRowsAndWebDavForm()

    @Test
    @Config(sdk = [36])
    override fun simplifiedSyncSystemThemeAndCompactCalendar() =
        super.simplifiedSyncSystemThemeAndCompactCalendar()
}
