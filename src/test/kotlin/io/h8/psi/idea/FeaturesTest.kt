package io.h8.psi.idea

import com.intellij.lang.annotation.HighlightSeverity
import com.intellij.openapi.editor.colors.EditorColorsManager
import com.intellij.openapi.editor.colors.TextAttributesKey
import com.intellij.psi.PsiPolyVariantReference
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import io.h8.psi.idea.check.PsiCfgExternalAnnotator
import io.h8.psi.idea.editor.PsiCfgFoldingBuilder
import io.h8.psi.idea.highlight.PsiCfgColors
import io.h8.psi.idea.highlight.PsiCfgSyntaxHighlighter
import io.h8.psi.idea.psi.PsiCfgFile
import io.h8.psi.idea.psi.PsiCfgKey
import io.h8.psi.idea.structure.PsiCfgStructureElement

class FeaturesTest : BasePlatformTestCase() {
    private val dollar = "$"

    fun testFileTypeByExtension() {
        for (name in listOf("a.psi", "a.ψ", "a.Ψ")) {
            assertEquals(name, PsiCfgFileType, myFixture.configureByText(name, "a: 1").fileType)
        }
    }

    private fun resolvesAt(text: String): List<String> {
        myFixture.configureByText("t.psi", text)
        val reference = myFixture.file.findReferenceAt(myFixture.caretOffset) as PsiPolyVariantReference
        return reference.multiResolve(false).map { r ->
            val key = r.element as PsiCfgKey
            key.name + "@" + myFixture.editor.document.getLineNumber(key.textOffset)
        }
    }

    fun testSubstitutionResolvesToTheKeysThatDefineIt() {
        assertEquals(listOf("port@2"), resolvesAt("server {\n  host: h\n  port: 1\n}\nurl: ${dollar}{server.p<caret>ort}"))
        assertEquals(listOf("server@0"), resolvesAt("server.port: 1\nurl: \"x ${dollar}{ser<caret>ver.port}\""))
        // every field that defines a key, as merging joins them
        assertEquals(
            listOf("port@0", "port@1"),
            resolvesAt("a.port: 1\na { port: 2 }\nb: ${dollar}a.po<caret>rt"),
        )
        assertEquals(listOf("y@3"), resolvesAt("s:\n  - x: 1\n  - z: 2\n    y: 3\nr: ${dollar}{s[-1].<caret>y}"))
        assertEquals(emptyList<String>(), resolvesAt("a: 1\nb: ${dollar}{nowh<caret>ere}"))
    }

    fun testCompletesKeysInSubstitutions() {
        myFixture.configureByText("t.psi", "server {\n  host: h\n  port: 1\n}\nurl: ${dollar}{server.<caret>}")
        myFixture.completeBasic()
        assertSameElements(myFixture.lookupElementStrings!!, "host", "port")
    }

    fun testCompletesDirectiveNames() {
        myFixture.configureByText("t.psi", "a: #in<caret>")
        myFixture.completeBasic()
        myFixture.checkResult("a: #include<caret>")
    }

    fun testCheckPlacesTheLoadersErrors() {
        val problems = PsiCfgExternalAnnotator.check("t.psi", "a: 1\nb:c\n")
        assertEquals(1, problems.size)
        assertEquals(6, problems[0].offset)
        assertEquals(HighlightSeverity.ERROR, problems[0].severity)
        assertTrue(problems[0].message, problems[0].message.isNotEmpty())
    }

    fun testCheckCountsColumnsInCodePoints() {
        val text = "a: \"\uD835\uDF13\" x\n"
        val problems = PsiCfgExternalAnnotator.check("t.psi", text)
        assertFalse(problems.isEmpty())
        assertEquals(text.indexOf('x'), problems[0].offset)
    }

    fun testCustomMarkersAreWarnings() {
        val problems = PsiCfgExternalAnnotator.check("t.psi", "b: \"\"\"bang\n  x\n  \"\"\"\n")
        assertEquals(listOf(HighlightSeverity.WARNING), problems.map { it.severity })
    }

    fun testEditorShowsTheErrors() {
        myFixture.configureByText("t.psi", "a: 1\nb:c\nc: \"\"\"bang\n  x\n  \"\"\"\n")
        val highlights = myFixture.doHighlighting()
        assertTrue(highlights.any { it.severity == HighlightSeverity.ERROR && it.startOffset == 6 })
        assertTrue(highlights.any { it.severity == HighlightSeverity.WARNING })
    }

    fun testFolding() {
        myFixture.configureByText("t.psi", "a {\n  b: 1\n}\nc:\n  - 1\n  - 2\nd: \"\"\"\n  x\n  \"\"\"\n/* x\n */\ne: 1")
        val builder = PsiCfgFoldingBuilder()
        val document = myFixture.editor.document
        val regions = builder.buildFoldRegions(myFixture.file, document, false)
            .map { builder.getPlaceholderText(it.element) to document.getText(it.range) }
        assertSameElements(
            regions,
            "{…}" to "{\n  b: 1\n}",
            " …" to "\n  - 1\n  - 2",
            "\"\"\"…\"\"\"" to "\"\"\"\n  x\n  \"\"\"",
            "/*…*/" to "/* x\n */",
        )
    }

    fun testStructure() {
        val file = myFixture.configureByText("t.psi", "server:\n  host: h\n  ports: [80, 443]\n\$base*\nlist:\n  - a\n  - k: v") as PsiCfgFile
        fun render(element: PsiCfgStructureElement, depth: Int): List<String> =
            listOf("  ".repeat(depth) + element.presentation.presentableText + (element.presentation.locationString?.let { " ($it)" } ?: "")) +
                element.children.flatMap { render(it as PsiCfgStructureElement, depth + 1) }
        assertEquals(
            listOf(
                "t.psi",
                "  server",
                "    host (h)",
                "    ports ([2])",
                "  ${dollar}base*",
                "  list ([2])",
                "    - (a)",
                "    -",
                "      k (v)",
            ),
            render(PsiCfgStructureElement(file), 0),
        )
    }

    fun testPaintsWhatTokensHold() {
        val text = "a: \"x\\t${dollar}{b.c} y\"\nb: \"\"\"< +\n  z\n  \"\"\"\n"
        val painted = painted(text)
        assertTrue(painted.toString(), PsiCfgColors.SUBSTITUTION to "${dollar}{" in painted)
        assertTrue(painted.toString(), PsiCfgColors.SUBSTITUTION_PATH to "b" in painted)
        assertTrue(painted.toString(), PsiCfgColors.DOT to "." in painted)
        assertTrue(painted.toString(), PsiCfgColors.SUBSTITUTION_PATH to "c" in painted)
        assertTrue(painted.toString(), PsiCfgColors.SUBSTITUTION to "}" in painted)
        assertTrue(painted.toString(), PsiCfgColors.ESCAPE to "\\t" in painted)
        assertTrue(painted.toString(), PsiCfgColors.MARKER to "< +" in painted)
    }

    fun testPaintsTheFormatterAndItsStrings() {
        val text = "a: ${dollar}{?h[0]; join(\", \")}\nb: \"x${dollar}{h; join(\"|\")}\"\n"
        val painted = painted(text)
        assertEquals(
            listOf(
                PsiCfgColors.SUBSTITUTION to "${dollar}{?",
                PsiCfgColors.SUBSTITUTION_PATH to "h",
                PsiCfgColors.SUBSTITUTION_PATH to "[0]",
                PsiCfgColors.SUBSTITUTION to "; ",
                PsiCfgColors.FORMATTER to "join",
                PsiCfgColors.SUBSTITUTION to "(",
                PsiCfgColors.STRING to "\", \"",
                PsiCfgColors.SUBSTITUTION to ")}",
            ),
            painted.take(8),
        )
        assertTrue(painted.toString(), PsiCfgColors.FORMATTER to "join" in painted.drop(8))
        assertTrue(painted.toString(), PsiCfgColors.STRING to "\"|\"" in painted.drop(8))
    }

    fun testSpreadsAndDirectivesHaveTheirColours() {
        val text = "a:\n  ${dollar}defaults*\n  #include(file: \"x\")*\n"
        assertTrue(painted(text).toString(), PsiCfgColors.SUBSTITUTION_PATH to "defaults" in painted(text))
        val highlighter = PsiCfgSyntaxHighlighter()
        val lexer = highlighter.highlightingLexer
        lexer.start(text)
        val tokens = mutableListOf<Pair<String, List<TextAttributesKey>>>()
        while (lexer.tokenType != null) {
            tokens += lexer.tokenText to highlighter.getTokenHighlights(lexer.tokenType!!).toList()
            lexer.advance()
        }
        assertTrue(tokens.toString(), "#include" to listOf(PsiCfgColors.DIRECTIVE) in tokens)
        assertEquals(tokens.toString(), 2, tokens.count { it == "*" to listOf(PsiCfgColors.SPREAD) })
    }

    // TEMPLATE_LANGUAGE_COLOR and PREDEFINED_SYMBOL, which they fell back to, left the text plain in these schemes.
    // The classic Default gives no function a colour, the formatter's either; IntelliJ Light, built on it, does, but
    // the test framework loads Default and Darcula only.
    fun testSubstitutionsDirectivesAndSpreadsHaveAForeground() {
        val keys = listOf(PsiCfgColors.SUBSTITUTION, PsiCfgColors.SUBSTITUTION_PATH, PsiCfgColors.DIRECTIVE, PsiCfgColors.SPREAD)
        val schemes = mapOf("Default" to keys, "Darcula" to keys + PsiCfgColors.FORMATTER)
        for ((name, expected) in schemes) {
            val scheme = EditorColorsManager.getInstance().getScheme(name)
            assertNotNull(name, scheme)
            for (key in expected) assertNotNull("$name: ${key.externalName}", scheme!!.getAttributes(key)?.foregroundColor)
        }
    }

    // KEYWORD is a directive's colour, CONSTANT the key's in italics
    fun testNullHasAColourOfItsOwn() {
        for (name in listOf("Default", "Darcula")) {
            val scheme = EditorColorsManager.getInstance().getScheme(name)!!
            val colour = scheme.getAttributes(PsiCfgColors.NULL)?.foregroundColor
            assertNotNull(name, colour)
            for (other in listOf(PsiCfgColors.KEY, PsiCfgColors.DIRECTIVE, PsiCfgColors.SUBSTITUTION, PsiCfgColors.SCALAR)) {
                assertFalse("$name: ${other.externalName}", colour == scheme.getAttributes(other)?.foregroundColor)
            }
        }
    }

    private fun painted(text: String): List<Pair<TextAttributesKey?, String>> {
        myFixture.configureByText("t.psi", text)
        return myFixture.doHighlighting()
            .filter { it.forcedTextAttributesKey != null }
            .sortedBy { it.startOffset }
            .map { it.forcedTextAttributesKey to text.substring(it.startOffset, it.endOffset) }
    }

    fun testCommenterAndBraces() {
        myFixture.configureByText("t.psi", "a: 1<caret>")
        myFixture.performEditorAction("CommentByLineComment")
        myFixture.checkResult("//a: 1")
    }
}
