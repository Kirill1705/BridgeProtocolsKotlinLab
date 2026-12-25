package thor.bridgeclient

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.withStyle

private const val TEXT_PRESENTATION = '\uFE0E'

private val LightSuitStyles: Map<Char, SpanStyle> =
    mapOf(
        Strain.C.label.single() to SpanStyle(color = Color(0xFF79502A)),
        Strain.D.label.single() to SpanStyle(color = Color(0xFFB65300)),
        Strain.S.label.single() to SpanStyle(color = Color.Black),
        Strain.H.label.single() to SpanStyle(color = Color(0xFFC52D3C)),
    )
private val DarkSuitStyles: Map<Char, SpanStyle> =
    mapOf(
        Strain.C.label.single() to SpanStyle(color = Color(0xFFD3A06D)),
        Strain.D.label.single() to SpanStyle(color = Color(0xFFFFAA5B)),
        Strain.S.label.single() to SpanStyle(color = Color.Black, shadow = Shadow(color = Color(0xFFBCC7DA), blurRadius = 3f)),
        Strain.H.label.single() to SpanStyle(color = Color(0xFFFF8791)),
    )

@Composable
fun coloredSuits(text: String): AnnotatedString = coloredSuits(text, if (onDarkSurface()) DarkSuitStyles else LightSuitStyles)

@Composable
internal fun themedLeadNotation(): VisualTransformation = if (onDarkSurface()) DarkLeadNotation else LeadNotation

@Composable
private fun onDarkSurface(): Boolean = MaterialTheme.colorScheme.surface.luminance() < 0.5f

private fun coloredSuits(
    text: String,
    styles: Map<Char, SpanStyle>,
): AnnotatedString =
    buildAnnotatedString {
        for (character in text) {
            val style: SpanStyle? = styles[character]
            if (style == null) {
                append(character)
            } else {
                withStyle(style) {
                    append(character)
                    append(TEXT_PRESENTATION)
                }
            }
        }
    }

val LeadNotation: VisualTransformation = leadNotation(LightSuitStyles)
private val DarkLeadNotation: VisualTransformation = leadNotation(DarkSuitStyles)

private fun leadNotation(styles: Map<Char, SpanStyle>): VisualTransformation =
    VisualTransformation { original ->
        val suitIndex: Int = original.indexOfFirst { !it.isWhitespace() }
        val suit: Strain =
            original.getOrNull(suitIndex)?.let { Strain.fromSuitCode(it) }
                ?: return@VisualTransformation TransformedText(original, OffsetMapping.Identity)
        val symbol: AnnotatedString = coloredSuits(suit.label, styles)
        val displayed: AnnotatedString =
            buildAnnotatedString {
                append(original.subSequence(0, suitIndex))
                append(symbol)
                append(original.subSequence(suitIndex + 1, original.length))
            }
        val extraLength: Int = symbol.length - 1
        val offsets: OffsetMapping =
            object : OffsetMapping {
                override fun originalToTransformed(offset: Int): Int = if (offset > suitIndex) offset + extraLength else offset

                override fun transformedToOriginal(offset: Int): Int = if (offset > suitIndex) offset - extraLength else offset
            }
        TransformedText(displayed, offsets)
    }
