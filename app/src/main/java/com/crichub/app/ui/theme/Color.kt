package com.crichub.app.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

// CricHub Design System — Crisp Turf Off-White + Forest Scoreboards + Emerald Actions
val PitchEmerald = Color(0xFF0D7A4D)
val PitchEmeraldDark = Color(0xFF095938)
val OutfieldGreen = Color(0xFF15945F)
val FloodlightEmerald = Color(0xFF34D399)
val ForestHero = Color(0xFF103325)
val ForestHeroDeep = Color(0xFF0C271C)
val LimePitch = Color(0xFFC8DF8B)
val LimePitchInk = Color(0xFF103325)

val TurfCream = Color(0xFFF7F9F8)
val TurfSurface = Color(0xFFFFFFFF)
val TurfSurfaceAlt = Color(0xFFEEF3F0)
val MintTint = Color(0xFFEBF5EE)
val DisabledSage = Color(0xFFDDE5E0)
val DisabledSageText = Color(0xFF5B6B65)

val NightPitchBg = Color(0xFF0E1217)
val NightPitchSurface = Color(0xFF161B22)
val NightPitchSurfaceAlt = Color(0xFF1E252E)

val LeatherCrimson = Color(0xFFDC2626)
val LeatherCrimsonBg = Color(0xFFFEF2F2)
val LeatherCrimsonBorder = Color(0xFFFECACA)
val LeatherCrimsonDark = Color(0xFFF87171)
val ChampionshipAmber = Color(0xFFD97706)
val ChampionshipGold = Color(0xFFFBBF24)
val CoinGold = Color(0xFFD4B86A)
val CoinGoldBorder = Color(0xFFB59445)
val BoundaryBlue = Color(0xFF1D4ED8)
val BoundaryBlueLight = Color(0xFF38BDF8)
val ExtraViolet = Color(0xFF475569)
val ExtraVioletLight = Color(0xFF94A3B8)
val LiveGreen = Color(0xFF0D7A4D)
val LiveDotRed = Color(0xFFDC2626)

val InkCharcoal = Color(0xFF121C18)
val InkMuted = Color(0xFF5B6B65)
val InkLight = Color(0xFFEDF2F7)
val InkLightMuted = Color(0xFF9BA8B8)
val BorderLight = Color(0xFFE4ECE7)
val BorderDark = Color(0xFF2D3643)

@Immutable
data class CricHubSemanticColors(
    val live: Color,
    val liveDot: Color,
    val wicket: Color,
    val wicketBg: Color,
    val wicketBorder: Color,
    val four: Color,
    val six: Color,
    val extra: Color,
    val gold: Color,
    val dotBall: Color,
    val cardBorder: Color,
    val subtleSurface: Color,
    val mintTint: Color,
    val scoreboardBg: Color,
    val scoreboardDeep: Color,
    val scoreboardText: Color,
    val scoreboardMuted: Color,
    val limeAccent: Color,
    val limeInk: Color,
    val warningBg: Color,
    val warningInk: Color,
    val amberTint: Color,
    val amberInk: Color,
    val indigoTint: Color,
    val indigoInk: Color,
)

val LightSemanticColors = CricHubSemanticColors(
    live = LiveGreen,
    liveDot = LiveDotRed,
    wicket = LeatherCrimson,
    wicketBg = LeatherCrimsonBg,
    wicketBorder = LeatherCrimsonBorder,
    four = BoundaryBlue,
    six = Color(0xFF7C3AED),
    extra = ExtraViolet,
    gold = ChampionshipAmber,
    dotBall = Color(0xFF64748B),
    cardBorder = BorderLight,
    subtleSurface = TurfSurfaceAlt,
    mintTint = MintTint,
    scoreboardBg = ForestHero,
    scoreboardDeep = ForestHeroDeep,
    scoreboardText = Color(0xFFFFFFFF),
    scoreboardMuted = Color(0xFFAECBB9),
    limeAccent = LimePitch,
    limeInk = LimePitchInk,
    warningBg = Color(0xFFFEF3C7),
    warningInk = Color(0xFF92400E),
    amberTint = Color(0xFFFEF6E7),
    amberInk = Color(0xFFB47B2B),
    indigoTint = Color(0xFFEEF2FF),
    indigoInk = Color(0xFF4F6BED),
)

val DarkSemanticColors = CricHubSemanticColors(
    live = FloodlightEmerald,
    liveDot = LeatherCrimsonDark,
    wicket = LeatherCrimsonDark,
    wicketBg = Color(0xFF311518),
    wicketBorder = Color(0xFF63282E),
    four = Color(0xFF38BDF8),
    six = Color(0xFFC084FC),
    extra = ExtraVioletLight,
    gold = ChampionshipGold,
    dotBall = Color(0xFF94A3B8),
    cardBorder = BorderDark,
    subtleSurface = NightPitchSurfaceAlt,
    mintTint = Color(0xFF132D23),
    scoreboardBg = Color(0xFF122C22),
    scoreboardDeep = Color(0xFF0C1E17),
    scoreboardText = Color(0xFFF3F7F5),
    scoreboardMuted = Color(0xFFA6B9AF),
    limeAccent = LimePitch,
    limeInk = LimePitchInk,
    warningBg = Color(0xFF3B290E),
    warningInk = Color(0xFFFDE68A),
    amberTint = Color(0xFF332612),
    amberInk = Color(0xFFFBBF24),
    indigoTint = Color(0xFF1E293B),
    indigoInk = Color(0xFF93C5FD),
)

val LocalCricHubColors = staticCompositionLocalOf { LightSemanticColors }

