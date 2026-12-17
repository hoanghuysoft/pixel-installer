package com.techfox.pixelinstaller.presentation.promo

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.ui.graphics.Color
import com.techfox.pixelinstaller.R

data class PromotedApp(
    val id: String,
    val name: String,
    @StringRes val taglineRes: Int,
    @StringRes val descRes: Int,
    val packageName: String,
    val githubUrl: String? = null,
    val playStoreUrl: String? = null,
    val releasesUrl: String? = null,
    @DrawableRes val iconRes: Int,
    val accentColor: Color,
    val tags: List<String>,
)

object PromotedApps {

    val BLOCKADS = PromotedApp(
        id = "blockads",
        name = "BlockAds",
        taglineRes = R.string.promo_blockads_tagline,
        descRes = R.string.promo_blockads_desc,
        packageName = "com.techfox.blockads",
        githubUrl = "https://github.com/pass-with-high-score/blockads-android",
        releasesUrl = "https://github.com/pass-with-high-score/blockads-android/releases",
        iconRes = R.drawable.ic_promo_blockads,
        accentColor = Color(0xFF2E7D32),
        tags = listOf("Open Source", "No Root", "AdBlock"),
    )

    val ANEKO = PromotedApp(
        id = "aneko",
        name = "ANeko Reborn",
        taglineRes = R.string.promo_aneko_tagline,
        descRes = R.string.promo_aneko_desc,
        packageName = "org.nqmgaming.aneko",
        githubUrl = "https://github.com/pass-with-high-score/ANeko",
        playStoreUrl = "https://play.google.com/store/apps/details?id=org.nqmgaming.aneko",
        releasesUrl = "https://github.com/pass-with-high-score/ANeko/releases",
        iconRes = R.drawable.ic_promo_aneko,
        accentColor = Color(0xFFE65100),
        tags = listOf("Cute Pet", "Material You", "Open Source"),
    )

    /** The promoted apps for the open-source build: BlockAds and ANeko Reborn. */
    fun getApps(): List<PromotedApp> {
        return listOf(BLOCKADS, ANEKO)
    }
}
