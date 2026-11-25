package com.moodnag.app.ui.mascot

import androidx.compose.ui.graphics.Color
import com.moodnag.app.model.AppTheme
import com.moodnag.app.model.MascotMood
import com.moodnag.app.model.Persona

data class MascotPalette(
    val auraColor: Color,
    val bodyFill: Color,
    val bodyHighlight: Color,
    val bellyFill: Color,
    val outlineColor: Color,
    val outlineStrokeFactor: Float,
    val cheekColor: Color,
    val eyeWhite: Color,
    val pupilColor: Color,
    val accentEffect: Color,
    val characterDetail: Color
)

object MascotPaletteResolver {

    fun resolve(theme: AppTheme, mood: MascotMood, persona: Persona): MascotPalette {
        val isOverdue = mood == MascotMood.OVERDUE
        val isUrgent = mood == MascotMood.URGENT

        val popBody = when (persona) {
            Persona.ANGRY_COACH -> if (isOverdue) Color(0xFFFF4D38) else if (isUrgent) Color(0xFFFF6E42) else Color(0xFFFF8552)
            Persona.GUILT_BESTIE -> if (isOverdue) Color(0xFF7B8DFB) else if (isUrgent) Color(0xFF91A3FC) else Color(0xFFA5B4FC)
            Persona.CHAOTIC_RIVAL -> if (isOverdue) Color(0xFF14B8A6) else if (isUrgent) Color(0xFF2DD4BF) else Color(0xFF5EEAD4)
            Persona.SOFT_AESTHETIC -> if (isOverdue) Color(0xFFF472B6) else if (isUrgent) Color(0xFFF9A8D4) else Color(0xFFFBCFE8)
            Persona.FOCUS_BOT -> if (isOverdue) Color(0xFF0284C7) else if (isUrgent) Color(0xFF38BDF8) else Color(0xFF7DD3FC)
            Persona.SAGE_OWL -> if (isOverdue) Color(0xFFD97706) else if (isUrgent) Color(0xFFF59E0B) else Color(0xFFFDE047)
        }

        val popBelly = when (persona) {
            Persona.ANGRY_COACH -> Color(0xFFFFF3E0)
            Persona.GUILT_BESTIE -> Color(0xFFEEF2FF)
            Persona.CHAOTIC_RIVAL -> Color(0xFFECFDF5)
            Persona.SOFT_AESTHETIC -> Color(0xFFFFF7FB)
            Persona.FOCUS_BOT -> Color(0xFFE0F2FE)
            Persona.SAGE_OWL -> Color(0xFFFEF9C3)
        }

        val detailTint = when (persona) {
            Persona.ANGRY_COACH -> Color(0xFFEF4444)
            Persona.GUILT_BESTIE -> Color(0xFF60A5FA)
            Persona.CHAOTIC_RIVAL -> Color(0xFFA855F7)
            Persona.SOFT_AESTHETIC -> Color(0xFF4ADE80)
            Persona.FOCUS_BOT -> Color(0xFF2563EB)
            Persona.SAGE_OWL -> Color(0xFFB45309)
        }

        return when (theme) {
            AppTheme.CARTOON_POP -> MascotPalette(
                auraColor = when (mood) {
                    MascotMood.HAPPY -> Color(0xFF4ADE80)
                    MascotMood.UPCOMING -> Color(0xFF60A5FA)
                    MascotMood.CLOSING_IN -> Color(0xFFFACC15)
                    MascotMood.URGENT -> Color(0xFFFB923C)
                    MascotMood.OVERDUE -> Color(0xFFFF1F4B)
                },
                bodyFill = popBody,
                bodyHighlight = Color(0x55FFFFFF),
                bellyFill = popBelly,
                outlineColor = Color(0xFF16161D),
                outlineStrokeFactor = 1.15f,
                cheekColor = if (isOverdue) Color(0xFFD90429) else Color(0xFFFF758F),
                eyeWhite = Color(0xFFFFFFFF),
                pupilColor = Color(0xFF16161D),
                accentEffect = when (mood) {
                    MascotMood.HAPPY -> Color(0xFFFFBE0B)
                    MascotMood.UPCOMING -> Color(0xFF3A86FF)
                    MascotMood.CLOSING_IN -> Color(0xFFD97706)
                    MascotMood.URGENT -> Color(0xFFEF4444)
                    MascotMood.OVERDUE -> Color(0xFFFFBE0B)
                },
                characterDetail = detailTint
            )

            AppTheme.SOFT_AESTHETIC -> MascotPalette(
                auraColor = when (mood) {
                    MascotMood.HAPPY -> Color(0xFFB7DFC5)
                    MascotMood.UPCOMING -> Color(0xFFD5C6F5)
                    MascotMood.CLOSING_IN -> Color(0xFFF5D0A9)
                    MascotMood.URGENT -> Color(0xFFF2B5B0)
                    MascotMood.OVERDUE -> Color(0xFFE0576A)
                },
                bodyFill = when (persona) {
                    Persona.ANGRY_COACH -> if (isOverdue) Color(0xFFECA090) else if (isUrgent) Color(0xFFF4B3A4) else Color(0xFFF7C5B4)
                    Persona.GUILT_BESTIE -> if (isOverdue) Color(0xFFB7C0F2) else if (isUrgent) Color(0xFFC9D1F7) else Color(0xFFDCE2FA)
                    Persona.CHAOTIC_RIVAL -> if (isOverdue) Color(0xFFA6DBC7) else if (isUrgent) Color(0xFFBCE6D6) else Color(0xFFD2F1E4)
                    Persona.SOFT_AESTHETIC -> if (isOverdue) Color(0xFFF0B4C2) else if (isUrgent) Color(0xFFF4CBD4) else Color(0xFFF9E2E7)
                    Persona.FOCUS_BOT -> if (isOverdue) Color(0xFF93C5FD) else if (isUrgent) Color(0xFFBAE6FD) else Color(0xFFD5EFFF)
                    Persona.SAGE_OWL -> if (isOverdue) Color(0xFFE9C48A) else if (isUrgent) Color(0xFFF3D5A5) else Color(0xFFFAE7C4)
                },
                bodyHighlight = Color(0x88FFFFFF),
                bellyFill = when (persona) {
                    Persona.ANGRY_COACH -> Color(0xFFFFF8F2)
                    Persona.GUILT_BESTIE -> Color(0xFFF5F7FF)
                    Persona.CHAOTIC_RIVAL -> Color(0xFFF2FBF7)
                    Persona.SOFT_AESTHETIC -> Color(0xFFFFFBF8)
                    Persona.FOCUS_BOT -> Color(0xFFF4FAFF)
                    Persona.SAGE_OWL -> Color(0xFFFFFBEB)
                },
                outlineColor = Color(0xFF5D4B57),
                outlineStrokeFactor = 0.78f,
                cheekColor = Color(0xFFF29CA8),
                eyeWhite = Color(0xFFFFFFFF),
                pupilColor = Color(0xFF3A2E39),
                accentEffect = when (mood) {
                    MascotMood.HAPPY -> Color(0xFFF4B860)
                    MascotMood.UPCOMING -> Color(0xFFA78BFA)
                    MascotMood.CLOSING_IN -> Color(0xFFD97706)
                    MascotMood.URGENT -> Color(0xFFEA580C)
                    MascotMood.OVERDUE -> Color(0xFFB5173B)
                },
                characterDetail = detailTint
            )

            AppTheme.CYBER_CHAOS -> MascotPalette(
                auraColor = when (mood) {
                    MascotMood.HAPPY -> Color(0xFF00F5D4)
                    MascotMood.UPCOMING -> Color(0xFF38BDF8)
                    MascotMood.CLOSING_IN -> Color(0xFFC8FF00)
                    MascotMood.URGENT -> Color(0xFFFF7B00)
                    MascotMood.OVERDUE -> Color(0xFFFF1E56)
                },
                bodyFill = when (persona) {
                    Persona.ANGRY_COACH -> if (isOverdue) Color(0xFF581122) else if (isUrgent) Color(0xFF42141E) else Color(0xFF2D1822)
                    Persona.GUILT_BESTIE -> if (isOverdue) Color(0xFF272252) else if (isUrgent) Color(0xFF202247) else Color(0xFF1A223D)
                    Persona.CHAOTIC_RIVAL -> if (isOverdue) Color(0xFF123B38) else if (isUrgent) Color(0xFF113130) else Color(0xFF11292B)
                    Persona.SOFT_AESTHETIC -> if (isOverdue) Color(0xFF3C173E) else if (isUrgent) Color(0xFF30183A) else Color(0xFF241B35)
                    Persona.FOCUS_BOT -> if (isOverdue) Color(0xFF0C2D48) else if (isUrgent) Color(0xFF0E3A5C) else Color(0xFF11324D)
                    Persona.SAGE_OWL -> if (isOverdue) Color(0xFF4A2511) else if (isUrgent) Color(0xFF422814) else Color(0xFF302318)
                },
                bodyHighlight = Color(0x2800F5D4),
                bellyFill = when (persona) {
                    Persona.ANGRY_COACH -> Color(0xFF180C12)
                    Persona.GUILT_BESTIE -> Color(0xFF0F1429)
                    Persona.CHAOTIC_RIVAL -> Color(0xFF081B1D)
                    Persona.SOFT_AESTHETIC -> Color(0xFF161024)
                    Persona.FOCUS_BOT -> Color(0xFF071B2C)
                    Persona.SAGE_OWL -> Color(0xFF1F160E)
                },
                outlineColor = when (mood) {
                    MascotMood.HAPPY -> Color(0xFF00F5D4)
                    MascotMood.UPCOMING -> Color(0xFF38BDF8)
                    MascotMood.CLOSING_IN -> Color(0xFFC8FF00)
                    MascotMood.URGENT -> Color(0xFFFF7B00)
                    MascotMood.OVERDUE -> Color(0xFFFF1E56)
                },
                outlineStrokeFactor = 1.0f,
                cheekColor = Color(0xFFFF2A85),
                eyeWhite = if (isOverdue) Color(0xFFFFD6DF) else Color(0xFFE2F8F5),
                pupilColor = if (isOverdue) Color(0xFFFF1E56) else Color(0xFF090D16),
                accentEffect = when (mood) {
                    MascotMood.HAPPY -> Color(0xFF00F5D4)
                    MascotMood.UPCOMING -> Color(0xFF38BDF8)
                    MascotMood.CLOSING_IN -> Color(0xFFC8FF00)
                    MascotMood.URGENT -> Color(0xFFFF7B00)
                    MascotMood.OVERDUE -> Color(0xFFFF1E56)
                },
                characterDetail = when (persona) {
                    Persona.ANGRY_COACH -> Color(0xFFFF4D6D)
                    Persona.GUILT_BESTIE -> Color(0xFF38BDF8)
                    Persona.CHAOTIC_RIVAL -> Color(0xFFC8FF00)
                    Persona.SOFT_AESTHETIC -> Color(0xFF00F5D4)
                    Persona.FOCUS_BOT -> Color(0xFF38BDF8)
                    Persona.SAGE_OWL -> Color(0xFFFACC15)
                }
            )

            AppTheme.MINIMAL_INK -> {
                val singleAccent = when (mood) {
                    MascotMood.HAPPY -> Color(0xFF0F766E)
                    MascotMood.UPCOMING -> Color(0xFF2563EB)
                    MascotMood.CLOSING_IN -> Color(0xFFD97706)
                    MascotMood.URGENT -> Color(0xFFEA580C)
                    MascotMood.OVERDUE -> Color(0xFFDC2626)
                }
                val paperBody = when (persona) {
                    Persona.ANGRY_COACH -> if (isOverdue) Color(0xFFFEE2E2) else Color(0xFFFFF3EE)
                    Persona.GUILT_BESTIE -> if (isOverdue) Color(0xFFE0E7FF) else Color(0xFFEEF2FF)
                    Persona.CHAOTIC_RIVAL -> if (isOverdue) Color(0xFFCCFBF1) else Color(0xFFECFEFF)
                    Persona.SOFT_AESTHETIC -> if (isOverdue) Color(0xFFFCE7F3) else Color(0xFFFDF2F8)
                    Persona.FOCUS_BOT -> if (isOverdue) Color(0xFFE0F2FE) else Color(0xFFF0F9FF)
                    Persona.SAGE_OWL -> if (isOverdue) Color(0xFFFEF3C7) else Color(0xFFFFFBEB)
                }
                val inkDetail = when (persona) {
                    Persona.ANGRY_COACH -> Color(0xFFDC2626)
                    Persona.GUILT_BESTIE -> Color(0xFF4F46E5)
                    Persona.CHAOTIC_RIVAL -> Color(0xFF0D9488)
                    Persona.SOFT_AESTHETIC -> Color(0xFFDB2777)
                    Persona.FOCUS_BOT -> Color(0xFF0284C7)
                    Persona.SAGE_OWL -> Color(0xFFB45309)
                }
                val belly = when (persona) {
                    Persona.ANGRY_COACH -> Color(0xFFFEF2F2)
                    Persona.GUILT_BESTIE -> Color(0xFFF5F7FF)
                    Persona.CHAOTIC_RIVAL -> Color(0xFFF0FDFA)
                    Persona.SOFT_AESTHETIC -> Color(0xFFFFF8FB)
                    Persona.FOCUS_BOT -> Color(0xFFF8FAFC)
                    Persona.SAGE_OWL -> Color(0xFFFFFDF0)
                }
                MascotPalette(
                    auraColor = singleAccent,
                    bodyFill = paperBody,
                    bodyHighlight = Color(0x66FFFFFF),
                    bellyFill = belly,
                    outlineColor = Color(0xFF111111),
                    outlineStrokeFactor = 0.92f,
                    cheekColor = inkDetail.copy(alpha = 0.45f),
                    eyeWhite = Color(0xFFFFFFFF),
                    pupilColor = Color(0xFF111111),
                    accentEffect = singleAccent,
                    characterDetail = inkDetail
                )
            }

            AppTheme.AURORA_DARK -> MascotPalette(
                auraColor = when (mood) {
                    MascotMood.HAPPY -> Color(0xFF34D399)
                    MascotMood.UPCOMING -> Color(0xFF60A5FA)
                    MascotMood.CLOSING_IN -> Color(0xFFFBBF24)
                    MascotMood.URGENT -> Color(0xFFFB923C)
                    MascotMood.OVERDUE -> Color(0xFFFB7185)
                },
                bodyFill = when (persona) {
                    Persona.ANGRY_COACH -> if (isOverdue) Color(0xFF5D1C2B) else Color(0xFF362248)
                    Persona.GUILT_BESTIE -> if (isOverdue) Color(0xFF312E81) else Color(0xFF282E63)
                    Persona.CHAOTIC_RIVAL -> if (isOverdue) Color(0xFF134E4A) else Color(0xFF183D47)
                    Persona.SOFT_AESTHETIC -> if (isOverdue) Color(0xFF502247) else Color(0xFF38234E)
                    Persona.FOCUS_BOT -> if (isOverdue) Color(0xFF164E63) else Color(0xFF1A3A5C)
                    Persona.SAGE_OWL -> if (isOverdue) Color(0xFF5C3A1B) else Color(0xFF422F1B)
                },
                bodyHighlight = Color(0x30A78BFA),
                bellyFill = when (persona) {
                    Persona.ANGRY_COACH -> Color(0xFF211430)
                    Persona.GUILT_BESTIE -> Color(0xFF191F45)
                    Persona.CHAOTIC_RIVAL -> Color(0xFF102832)
                    Persona.SOFT_AESTHETIC -> Color(0xFF241636)
                    Persona.FOCUS_BOT -> Color(0xFF11263C)
                    Persona.SAGE_OWL -> Color(0xFF291D12)
                },
                outlineColor = if (isOverdue) Color(0xFFFB7185) else Color(0xFFA78BFA),
                outlineStrokeFactor = 0.95f,
                cheekColor = Color(0xFFF472B6),
                eyeWhite = Color(0xFFF8FAFC),
                pupilColor = Color(0xFF0F172A),
                accentEffect = when (mood) {
                    MascotMood.HAPPY -> Color(0xFF34D399)
                    MascotMood.UPCOMING -> Color(0xFF60A5FA)
                    MascotMood.CLOSING_IN -> Color(0xFFFBBF24)
                    MascotMood.URGENT -> Color(0xFFFB923C)
                    MascotMood.OVERDUE -> Color(0xFFFB7185)
                },
                characterDetail = when (persona) {
                    Persona.ANGRY_COACH -> Color(0xFFFB7185)
                    Persona.GUILT_BESTIE -> Color(0xFF60A5FA)
                    Persona.CHAOTIC_RIVAL -> Color(0xFF34D399)
                    Persona.SOFT_AESTHETIC -> Color(0xFFC084FC)
                    Persona.FOCUS_BOT -> Color(0xFF38BDF8)
                    Persona.SAGE_OWL -> Color(0xFFFBBF24)
                }
            )

            AppTheme.MATCHA_GROVE -> MascotPalette(
                auraColor = when (mood) {
                    MascotMood.HAPPY -> Color(0xFF52B788)
                    MascotMood.UPCOMING -> Color(0xFF60A5FA)
                    MascotMood.CLOSING_IN -> Color(0xFFF59E0B)
                    MascotMood.URGENT -> Color(0xFFD97757)
                    MascotMood.OVERDUE -> Color(0xFFC81E3A)
                },
                bodyFill = when (persona) {
                    Persona.ANGRY_COACH -> if (isOverdue) Color(0xFFE9967A) else Color(0xFFF3BA9A)
                    Persona.GUILT_BESTIE -> if (isOverdue) Color(0xFFB3C7E6) else Color(0xFFD2E2F5)
                    Persona.CHAOTIC_RIVAL -> if (isOverdue) Color(0xFF74C69D) else Color(0xFFA7DFC0)
                    Persona.SOFT_AESTHETIC -> if (isOverdue) Color(0xFFF2B5C4) else Color(0xFFFBE0E6)
                    Persona.FOCUS_BOT -> if (isOverdue) Color(0xFF7DD3FC) else Color(0xFFBAE6FD)
                    Persona.SAGE_OWL -> if (isOverdue) Color(0xFFF59E0B) else Color(0xFFFDE68A)
                },
                bodyHighlight = Color(0x70FFFFFF),
                bellyFill = when (persona) {
                    Persona.ANGRY_COACH -> Color(0xFFFFF8F2)
                    Persona.GUILT_BESTIE -> Color(0xFFF4F8FC)
                    Persona.CHAOTIC_RIVAL -> Color(0xFFF1FAF4)
                    Persona.SOFT_AESTHETIC -> Color(0xFFFFF9FA)
                    Persona.FOCUS_BOT -> Color(0xFFF0F9FF)
                    Persona.SAGE_OWL -> Color(0xFFFFFBEB)
                },
                outlineColor = Color(0xFF1B4332),
                outlineStrokeFactor = 0.90f,
                cheekColor = Color(0xFFE07A5F),
                eyeWhite = Color(0xFFFFFFFF),
                pupilColor = Color(0xFF1B2B22),
                accentEffect = when (mood) {
                    MascotMood.HAPPY -> Color(0xFF2D6A4F)
                    MascotMood.UPCOMING -> Color(0xFF3B82F6)
                    MascotMood.CLOSING_IN -> Color(0xFFD97706)
                    MascotMood.URGENT -> Color(0xFFD97757)
                    MascotMood.OVERDUE -> Color(0xFFC81E3A)
                },
                characterDetail = when (persona) {
                    Persona.ANGRY_COACH -> Color(0xFFD97757)
                    Persona.GUILT_BESTIE -> Color(0xFF3B82F6)
                    Persona.CHAOTIC_RIVAL -> Color(0xFF2D6A4F)
                    Persona.SOFT_AESTHETIC -> Color(0xFFE07A5F)
                    Persona.FOCUS_BOT -> Color(0xFF0284C7)
                    Persona.SAGE_OWL -> Color(0xFFD97706)
                }
            )
        }
    }
}
