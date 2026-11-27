package io.h8.psi.idea

import io.h8.psi.idea.lexer.PsiCfgLexer
import junit.framework.TestCase
import java.io.File

class LexerTest : TestCase() {
    private fun tokens(text: String): List<String> {
        val lexer = PsiCfgLexer()
        lexer.start(text)
        val out = mutableListOf<String>()
        while (lexer.tokenType != null) {
            val type = lexer.tokenType.toString().removePrefix("PsiCfgTokenType.")
            if (type != "WHITE_SPACE") out += type + "(" + text.substring(lexer.tokenStart, lexer.tokenEnd) + ")"
            lexer.advance()
        }
        return out
    }

    fun testFieldsAndValues() {
        assertEquals(
            listOf("KEY(a)", "COLON(:)", "SCALAR(1)", "KEY(b)", "REPLACE(:=)", "NULL(null)"),
            tokens("a: 1\nb := null"),
        )
    }

    fun testDottedKeyAndDottedValue() {
        assertEquals(
            listOf("KEY(a)", "DOT(.)", "QUOTED_KEY(`b.c`)", "DOT(.)", "KEY(d)", "COLON(:)", "SCALAR(x.y)"),
            tokens("a.`b.c`.d: x.y"),
        )
    }

    fun testColonInsideValue() {
        assertEquals(listOf("KEY(url)", "COLON(:)", "SCALAR(http://host:8080/a)"), tokens("url: http://host:8080/a"))
        assertEquals(listOf("SCALAR(a:b)"), tokens("a:b"))
    }

    fun testBlockForm() {
        assertEquals(
            listOf("KEY(tls)", "LBRACE({)", "KEY(on)", "COLON(:)", "SCALAR(true)", "RBRACE(})"),
            tokens("tls { on: true }"),
        )
    }

    fun testSubstitutions() {
        assertEquals(listOf("KEY(a)", "COLON(:)", "SUBSTITUTION(\${b.c[0]})"), tokens("a: \${b.c[0]}"))
        assertEquals(listOf("KEY(a)", "COLON(:)", "SUBSTITUTION(\$b)", "STAR(*)"), tokens("a: \$b*"))
        assertEquals(listOf("KEY(u)", "COLON(:)", "SCALAR(jdbc:\$host/db)"), tokens("u: jdbc:\$host/db"))
        assertEquals(
            listOf("KEY(x)", "COLON(:)", "SUBSTITUTION(\${h; join(\", \")})"),
            tokens("x: \${h; join(\", \")}"),
        )
    }

    fun testStrings() {
        assertEquals(
            listOf("KEY(a)", "COLON(:)", "STRING(\"x \\\" \${y}\")", "KEY(b)", "COLON(:)", "RAW_STRING('it\\'s')"),
            tokens("a: \"x \\\" \${y}\"\nb: 'it\\'s'"),
        )
    }

    fun testTextBlockIsOneToken() {
        val text = "a: \"\"\"< +\n  x: 1\n  \"q\" \"\"\"\"\nb: 2"
        assertEquals(
            listOf("KEY(a)", "COLON(:)", "TEXT_BLOCK(\"\"\"< +\n  x: 1\n  \"q\" \"\"\"\")", "KEY(b)", "COLON(:)", "SCALAR(2)"),
            tokens(text),
        )
    }

    fun testCommentsNestAndStayInScalars() {
        assertEquals(
            listOf("BLOCK_COMMENT(/* a /* b */ c */)", "KEY(u)", "COLON(:)", "SCALAR(http://h)", "LINE_COMMENT(// x)"),
            tokens("/* a /* b */ c */ u: http://h // x"),
        )
        assertEquals(listOf("DOC_COMMENT(/** d */)", "BLOCK_COMMENT(/**/)"), tokens("/** d */ /**/"))
    }

    fun testTagsDirectivesAndElements() {
        assertEquals(
            listOf(
                "KEY(t)", "COLON(:)", "TAG(@duration)", "SCALAR(5s)",
                "DIRECTIVE(#include)", "LPAREN(()", "KEY(file)", "COLON(:)", "STRING(\"x\")", "RPAREN())", "STAR(*)",
                "DASH(-)", "SCALAR(-5)",
            ),
            tokens("t: @duration 5s\n#include(file: \"x\")*\n- -5"),
        )
    }

    /** Lexing again from the start of any token in the initial state gives the same tokens from there on. */
    fun testRestartsFromAnyTokenInTheInitialState() {
        for (file in corpus()) {
            val text = file.readText()
            val all = lex(text, 0, 0)
            for ((index, token) in all.withIndex()) {
                if (token.state != 0) continue
                assertEquals("restart in ${file.name} at ${token.start}", all.drop(index), lex(text, token.start, 0))
            }
        }
    }

    fun testCoversEveryCharacterOfTheCorpus() {
        for (file in corpus()) {
            val text = file.readText()
            val all = lex(text, 0, 0)
            var at = 0
            for (token in all) {
                assertEquals("gap in ${file.name}", at, token.start)
                assertTrue("empty token in ${file.name} at $at", token.end > token.start)
                at = token.end
            }
            assertEquals(text.length, at)
        }
    }

    private data class Token(val type: String, val start: Int, val end: Int, val state: Int)

    private fun lex(text: String, start: Int, state: Int): List<Token> {
        val lexer = PsiCfgLexer()
        lexer.start(text, start, text.length, state)
        val out = mutableListOf<Token>()
        while (lexer.tokenType != null) {
            out += Token(lexer.tokenType.toString(), lexer.tokenStart, lexer.tokenEnd, lexer.state)
            lexer.advance()
        }
        return out
    }

    companion object {
        fun corpus(): List<File> =
            File(LexerTest::class.java.classLoader.getResource("corpus")!!.toURI()).listFiles()!!
                .filter { it.name.endsWith(".psi") }.sortedBy { it.name }
    }
}
