package com.example.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color

// Forza Horizon Inspired Visual Design Tokens
val UiBg = Color(0xB8121418)          // rgba(18, 20, 24, 0.72)
val UiBgSolid = Color(0xFF14161A)     // #14161A
val UiBgHover = Color(0x1AFFFFFF)     // rgba(255, 255, 255, 0.10)
val UiLine = Color(0x24FFFFFF)        // rgba(255, 255, 255, 0.14)
val UiText = Color(0xFFFFFFFF)        // #FFFFFF
val UiTextDim = Color(0xFFAEB4BB)     // #AEB4BB
val UiAccent = Color(0xFFFFB400)      // #FFB400 (the single UI accent: amber)
val UiGood = Color(0xFF4CC36A)        // #4CC36A
val UiWarn = Color(0xFFFFB400)        // #FFB400
val UiDanger = Color(0xFFE5453B)      // #E5453B

// Mapped palette constants (preserving existing symbol names for compatibility)
val BgDeep = Color(0xFF0E1013)
val BgMain = UiBgSolid
val BgGlow = Color(0xFF1C1F25)
val PanelTop = UiBg
val PanelBottom = Color(0xCC101216)
val PanelBg = UiBg
val PanelBorder = UiLine

val RefCyan = UiAccent
val RefCyanBright = UiText
val RefCyanGlow = Color(0x00000000)
val RefCyanDark = Color(0xFFCC9000)
val RefBlue1 = Color(0xFF2A2E36)
val RefBlueMid = Color(0xFF22252C)
val RefBlue2 = Color(0xFF181B20)
val RefLime1 = UiAccent
val RefLimeMid = Color(0xFFE8A400)
val RefLime2 = Color(0xFFD69600)
val RefOrange1 = UiAccent
val RefOrange2 = Color(0xFFCC8E00)
val RefRed1 = UiDanger
val RefRed2 = Color(0xFFB8322A)
val RefRedEdge = UiDanger
val RefPurple1 = UiAccent
val RefPurple2 = Color(0xFF2A2E36)
val RefGold = UiAccent
val RefGem = UiAccent
val RefText = UiText
val RefTextDim = UiTextDim
val RefTextOnBright = Color(0xFF14161A)
val RefTrack = Color(0x3DFFFFFF)
val RefFill = UiAccent
val RefKnob = UiText

val GraphiteDarkBg = BgDeep
val DeepNavySlate = UiBgSolid
val MetallicCharcoal = UiBgSolid
val GraphiteSurface = Color(0xFF1E2229)
val TitaniumDarkBorder = UiLine

val PearlWhiteBg = Color(0xFFF2F3F5)
val TitaniumLightSurface = Color(0xFFE6E8EC)
val ElevatedPearl = Color(0xFFFFFFFF)
val WarmGreySurface = Color(0xFFDADDE3)
val TitaniumLightBorder = Color(0x2614161A)

val ObsidianVoid = BgDeep
val DeepGraphite = UiBgSolid
val CarbonPanel = UiBgSolid
val ElevatedCarbon = GraphiteSurface
val BrushedGunmetal = Color(0xFF2A2E36)
val GlassPanel = UiBg
val SteelBorder = UiLine
val MetallicSilver = UiTextDim
val IceWhite = UiText

val CyanTelemetry = UiAccent
val ElectricBlue = UiAccent
val CyanMuted = Color(0xFFCC9000)
val CobaltAccent = Color(0xFF242830)

val RacingRed = UiDanger
val RedlineCrimson = UiDanger
val RacingOrange = UiAccent

val TitaniumGold = UiAccent
val AmberTachometer = UiAccent
val EmeraldBoost = UiGood
val EmeraldDeep = Color(0xFF34944D)

val DeepViolet = Color(0xFF242830)
val VioletGlow = UiAccent

val WeatherIce = UiText
val WeatherSlate = UiTextDim

val TextPrimary = UiText
val TextSecondary = UiTextDim
val TextMuted = UiTextDim

@Immutable
data class RealDrivePalette(
    val isDark: Boolean,
    val background: Color,
    val backgroundSecondary: Color,
    val surface: Color,
    val surfaceElevated: Color,
    val surfaceMuted: Color,
    val cardSubsurface: Color,
    val border: Color,
    val weaveLine: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textMuted: Color,
    val textOnBrightAccent: Color,
    val cyan: Color,
    val electricBlue: Color,
    val gold: Color,
    val amber: Color,
    val emerald: Color,
    val racingRed: Color,
    val orange: Color,
    val violet: Color,
    val weatherIce: Color,
    val scrim: Color,
    val mapOcean: Color,
    val mapRoad: Color,
    val bgDeep: Color,
    val bgMain: Color,
    val bgGlow: Color,
    val panelTop: Color,
    val panelBottom: Color,
    val panelBg: Color,
    val panelBorder: Color,
    val cyanBright: Color,
    val cyanGlow: Color,
    val cyanDark: Color,
    val blue1: Color,
    val blueMid: Color,
    val blue2: Color,
    val lime1: Color,
    val limeMid: Color,
    val lime2: Color,
    val orange1: Color,
    val orange2: Color,
    val red1: Color,
    val red2: Color,
    val redEdge: Color,
    val purple1: Color,
    val purple2: Color,
    val gem: Color,
    val textDim: Color,
    val track: Color,
    val fill: Color,
    val knob: Color
)

val PremiumDarkPalette = RealDrivePalette(
    isDark = true,
    background = BgDeep,
    backgroundSecondary = UiBgSolid,
    surface = UiBgSolid,
    surfaceElevated = GraphiteSurface,
    surfaceMuted = BrushedGunmetal,
    cardSubsurface = Color(0xCC1A1D22),
    border = UiLine,
    weaveLine = Color.Transparent,
    textPrimary = UiText,
    textSecondary = UiTextDim,
    textMuted = Color(0xFF7D848D),
    textOnBrightAccent = Color(0xFF14161A),
    cyan = UiAccent,
    electricBlue = UiAccent,
    gold = UiAccent,
    amber = UiAccent,
    emerald = UiGood,
    racingRed = UiDanger,
    orange = UiAccent,
    violet = UiAccent,
    weatherIce = UiText,
    scrim = Color(0x66000000),
    mapOcean = Color(0xFFBBD7EC),
    mapRoad = Color(0xFFFFFFFF),
    bgDeep = BgDeep,
    bgMain = UiBgSolid,
    bgGlow = BgGlow,
    panelTop = UiBg,
    panelBottom = Color(0xCC101216),
    panelBg = UiBg,
    panelBorder = UiLine,
    cyanBright = UiAccent,
    cyanGlow = Color.Transparent,
    cyanDark = Color(0xFFCC9000),
    blue1 = Color(0xFF282C34),
    blueMid = Color(0xFF1E2228),
    blue2 = Color(0xFF14161A),
    lime1 = UiAccent,
    limeMid = Color(0xFFE5A200),
    lime2 = Color(0xFFD19300),
    orange1 = UiAccent,
    orange2 = Color(0xFFD19300),
    red1 = UiDanger,
    red2 = Color(0xFFB8322A),
    redEdge = UiDanger,
    purple1 = UiAccent,
    purple2 = Color(0xFF282C34),
    gem = UiAccent,
    textDim = UiTextDim,
    track = Color(0x33FFFFFF),
    fill = UiAccent,
    knob = UiText
)

val PremiumLightPalette = RealDrivePalette(
    isDark = false,
    background = PearlWhiteBg,
    backgroundSecondary = TitaniumLightSurface,
    surface = ElevatedPearl,
    surfaceElevated = Color(0xFFFFFFFF),
    surfaceMuted = WarmGreySurface,
    cardSubsurface = Color(0xEDE8EBEF),
    border = TitaniumLightBorder,
    weaveLine = Color.Transparent,
    textPrimary = Color(0xFF14161A),
    textSecondary = Color(0xFF4A5058),
    textMuted = Color(0xFF6B727C),
    textOnBrightAccent = Color(0xFF14161A),
    cyan = Color(0xFFD99500),
    electricBlue = Color(0xFFD99500),
    gold = Color(0xFFD99500),
    amber = Color(0xFFD99500),
    emerald = Color(0xFF2E9A4B),
    racingRed = Color(0xFFD93B32),
    orange = Color(0xFFD99500),
    violet = Color(0xFFD99500),
    weatherIce = Color(0xFF14161A),
    scrim = Color(0x55000000),
    mapOcean = Color(0xFFBBD7EC),
    mapRoad = Color(0xFFFFFFFF),
    bgDeep = PearlWhiteBg,
    bgMain = ElevatedPearl,
    bgGlow = TitaniumLightSurface,
    panelTop = Color(0xEBFFFFFF),
    panelBottom = Color(0xEBF2F4F7),
    panelBg = Color(0xEBFFFFFF),
    panelBorder = TitaniumLightBorder,
    cyanBright = Color(0xFFD99500),
    cyanGlow = Color.Transparent,
    cyanDark = Color(0xFFB07800),
    blue1 = Color(0xFFE5E8EE),
    blueMid = Color(0xFFD8DCE4),
    blue2 = Color(0xFFCBCFD8),
    lime1 = UiAccent,
    limeMid = Color(0xFFE5A200),
    lime2 = Color(0xFFD19300),
    orange1 = UiAccent,
    orange2 = Color(0xFFD19300),
    red1 = UiDanger,
    red2 = Color(0xFFB8322A),
    redEdge = UiDanger,
    purple1 = Color(0xFFD99500),
    purple2 = Color(0xFFE0E3E8),
    gem = UiAccent,
    textDim = Color(0xFF555C65),
    track = Color(0x2814161A),
    fill = UiAccent,
    knob = Color(0xFF14161A)
)
