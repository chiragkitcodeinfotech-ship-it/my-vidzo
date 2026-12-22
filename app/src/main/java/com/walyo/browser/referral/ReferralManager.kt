package com.walyo.browser.referral

import android.util.Log
import com.walyo.browser.data.SettingsRepository
import com.walyo.browser.data.Shortcut

/**
 * Runs once per install: if the user came from a marketing link with a known campaign code,
 * the campaign page becomes a home shortcut (in place of Cricbuzz) and is returned so the app can
 * open it on this first launch. Organic installs get nothing.
 * APKs downloaded from your own server carry their campaign in [linkCampaign] instead.
 */
class ReferralManager(
    private val reader: InstallReferrerReader,
    private val settings: SettingsRepository,
    /** Campaign baked into an APK shared from your own server; empty for Play Store builds. */
    private val linkCampaign: String,
) {

    /**
     * Returns the campaign page when it was applied just now (first launch after a marketing
     * install), otherwise null. [debugReferrer] lets debug builds simulate one (see README).
     */
    suspend fun applyOnce(debugReferrer: String? = null): Shortcut? {
        if (debugReferrer == null && settings.isReferralChecked()) return null

        val referrer = debugReferrer ?: when (val result = reader.read()) {
            is InstallReferrerReader.Result.Found -> result.referrer
            InstallReferrerReader.Result.NotSupported -> null
            InstallReferrerReader.Result.RetryLater -> return null // keep unchecked, try next launch
        }
        settings.setReferralChecked()

        val code = ReferrerParser.campaignCode(referrer, linkCampaign)
        val campaign = Campaigns.find(code)
        if (campaign == null) {
            Log.i(TAG, "No campaign for this install (code=$code)")
            return null
        }
        Log.i(TAG, "Install from campaign '$code' → ${campaign.url}")
        settings.updateShortcuts { Campaigns.withCampaignShortcut(it, campaign) }
        return campaign
    }

    private companion object {
        const val TAG = "ReferralManager"
    }
}
