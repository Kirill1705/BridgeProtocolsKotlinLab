package thor.bridgeclient

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.withStyle

private const val TEXT_PRESENTATION = '\uFE0E'

private val SuitColors: Map<Char, Color> =
    mapOf(
        Strain.C.label.single() to Color(0xFF79502A),
        Strain.D.label.single() to Color(0xFFB65300),
        Strain.S.label.single() to Color.Black,
        Strain.H.label.single() to Color(0xFFC52D3C),
    )

public fun coloredSuits(text: String): AnnotatedString =
    buildAnnotatedString {
        for (character in text) {
            val color: Color? = SuitColors[character]
            if (color == null) {
                append(character)
            } else {
                withStyle(SpanStyle(color = color)) {
                    append(character)
                    append(TEXT_PRESENTATION)
                }
            }
        }
    }

public val LeadNotation: VisualTransformation =
    VisualTransformation { original ->
        val suitIndex: Int = original.indexOfFirst { !it.isWhitespace() }
        val suit: Strain =
            original.getOrNull(suitIndex)?.let { Strain.fromSuitCode(it) }
                ?: return@VisualTransformation TransformedText(original, OffsetMapping.Identity)
        val symbol: AnnotatedString = coloredSuits(suit.label)
        val displayed: AnnotatedString =
            buildAnnotatedString {
                append(original.subSequence(0, suitIndex))
                append(symbol)
                append(original.subSequence(suitIndex + 1, original.length))
            }
        val extraLength: Int = symbol.length - 1
        val offsets: OffsetMapping =
            object : OffsetMapping {
                public override fun originalToTransformed(offset: Int): Int = if (offset > suitIndex) offset + extraLength else offset

                public override fun transformedToOriginal(offset: Int): Int = if (offset > suitIndex) offset - extraLength else offset
            }
        TransformedText(displayed, offsets)
    }
